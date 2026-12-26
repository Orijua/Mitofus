package com.orijua.mitofus.gametest;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.OfferBalance;
import com.orijua.mitofus.core.config.TradeBalance;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.economy.OfferBought;
import com.orijua.mitofus.feature.economy.OfferBuyPayload;
import com.orijua.mitofus.feature.economy.OfferEntry;
import com.orijua.mitofus.feature.economy.OfferService;
import com.orijua.mitofus.feature.economy.OfferShop;
import com.orijua.mitofus.feature.economy.TradeFeedback;
import com.orijua.mitofus.feature.economy.TradeGoods;
import com.orijua.mitofus.feature.economy.TradeRules;
import com.orijua.mitofus.feature.economy.TradeSellPayload;
import com.orijua.mitofus.feature.economy.TradeService;
import com.orijua.mitofus.feature.economy.Wallet;
import com.orijua.mitofus.feature.economy.WalletLimits;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.equipment.option.CleanseOptionEffect;
import com.orijua.mitofus.feature.equipment.option.HealAlliesOptionEffect;
import com.orijua.mitofus.feature.equipment.option.OptionEffect;
import com.orijua.mitofus.feature.npc.BlacksmithNpc;
import com.orijua.mitofus.feature.npc.SmithShop;
import com.orijua.mitofus.feature.vfx.VfxCue;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import com.orijua.mitofus.feature.vfx.VfxPayload;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** The private cue of an order (sale, daily offer, Smith's shop) and of two item options: once, and only for what really happened. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class ActionFeedbackTests {
    private static final List<ResourceLocation> DONE = List.of(TradeFeedback.DONE);
    private static final List<ResourceLocation> REFUSED = List.of(TradeFeedback.REFUSED);
    private static final List<ResourceLocation> SILENT = List.of();

    private ActionFeedbackTests() {
    }

    private static List<ResourceLocation> cues(Runnable body) {
        List<ResourceLocation> sent = new ArrayList<>();
        VfxEvents.recording(payload -> sent.add(payload.cue()), body);
        return sent;
    }

    /** Swaps the connection of a fake player for one that keeps the cues it is sent. */
    private static List<ResourceLocation> received(ServerPlayer player) {
        List<ResourceLocation> sent = new ArrayList<>();
        new ServerGamePacketListenerImpl(player.server, new Connection(PacketFlow.CLIENTBOUND), player,
                CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override
            public void send(Packet<?> packet) {
                if (packet instanceof ClientboundCustomPayloadPacket custom && custom.payload() instanceof VfxPayload payload) {
                    sent.add(payload.cue());
                }
            }
        };
        return sent;
    }

    // ---- Orders ----

    /** What the tab would send for these slots, at today's prices. */
    private static List<TradeSellPayload.Entry> entries(ServerPlayer player, int... slots) {
        List<ItemStack> stacks = new ArrayList<>();
        for (int slot : slots) {
            stacks.add(player.getInventory().getItem(slot).copy());
        }
        long[] prices = TradeGoods.salePrices(stacks, TradeService.saturation(player),
                TradeRules.day(player.serverLevel().getGameTime()), TradeBalance.current());
        List<TradeSellPayload.Entry> entries = new ArrayList<>();
        for (int i = 0; i < slots.length; i++) {
            entries.add(new TradeSellPayload.Entry(slots[i], stacks.get(i), prices[i]));
        }
        return entries;
    }

    private static ServerPlayer seller(GameTestHelper helper, int swords) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        for (int slot = 0; slot < swords; slot++) {
            ItemStack sword = new ItemStack(Items.IRON_SWORD);
            sword.set(ModDataComponents.ITEM_RATING, ItemRating.EPIC);
            player.getInventory().setItem(slot, sword);
        }
        return player;
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aBatchSaleSoundsOnceAndAReplayedOrderIsSilent(GameTestHelper helper) {
        TestSupport.withAllDefaults(() -> {
            ServerPlayer player = seller(helper, 3);
            List<TradeSellPayload.Entry> entries = entries(player, 0, 1, 2);
            long total = entries.stream().mapToLong(TradeSellPayload.Entry::expectedPrice).sum();
            TradeSellPayload order = new TradeSellPayload(entries);
            long before = Wallet.balance(player);
            helper.assertValueEqual(cues(() -> helper.assertValueEqual(TradeService.sell(player, order).sold(), 3, "pieces sold")), DONE, "three pieces");
            helper.assertValueEqual(Wallet.balance(player), before + total, "paid the price seen");
            helper.assertValueEqual(cues(() -> helper.assertTrue(TradeService.sell(player, order).first() == TradeService.Result.DUPLICATE, "replayed")),
                    SILENT, "a replayed order");
            helper.assertValueEqual(Wallet.balance(player), before + total, "paid once");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aSaleIsRefusedOnlyWhenNothingSold(GameTestHelper helper) {
        TestSupport.withAllDefaults(() -> {
            ServerPlayer player = seller(helper, 2);
            List<TradeSellPayload.Entry> seen = entries(player, 0, 1);
            player.getInventory().setItem(1, new ItemStack(Items.DIRT));
            helper.assertValueEqual(cues(() -> {
                TradeService.Batch batch = TradeService.sell(player, new TradeSellPayload(seen));
                helper.assertTrue(batch.sold() == 1 && batch.skipped() == 1, "one sold and one stale: " + batch);
            }), DONE, "a partial batch");
            long before = Wallet.balance(player);
            helper.assertValueEqual(cues(() -> TradeService.sell(player, new TradeSellPayload(seen))), REFUSED, "nothing left to sell");
            helper.assertValueEqual(cues(() -> TradeService.sell(player, new TradeSellPayload(List.of(seen.get(0), seen.get(0))))), REFUSED,
                    "an invalid batch");
            helper.assertValueEqual(Wallet.balance(player), before, "no payment");
            helper.assertTrue(player.getInventory().getItem(1).is(Items.DIRT), "the other item stays");
        });
        helper.succeed();
    }

    /** The money does not fit the purse nor the inventory: refused, and the piece stays. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aSaleThatDoesNotFitAFullPurseIsRefused(GameTestHelper helper) {
        TestSupport.withAllDefaults(() -> {
            ServerPlayer player = seller(helper, 1);
            for (int slot = 1; slot < 36; slot++) {
                player.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
            }
            player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.STONE, 64));
            long limit = WalletLimits.current().iron();
            TestSupport.setIron(player, limit);
            TradeSellPayload order = new TradeSellPayload(entries(player, 0));
            helper.assertValueEqual(cues(() -> helper.assertTrue(TradeService.sell(player, order).first() == TradeService.Result.FAILED, "no room")),
                    REFUSED, "a full purse");
            helper.assertTrue(player.getInventory().getItem(0).is(Items.IRON_SWORD) && Wallet.balance(player) == limit, "nothing moved");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theDailyOfferSoundsForAPurchaseAndForEachRefusal(GameTestHelper helper) {
        TestSupport.withAllDefaults(() -> {
            ServerPlayer player = TestSupport.fakePlayer(helper);
            player.getInventory().clearContent();
            player.setData(ModAttachments.OFFER_BOUGHT.get(), OfferBought.EMPTY);
            OfferEntry entry = OfferShop.offerEntry(helper.getLevel(), OfferService.today(player), 0,
                    OfferBalance.current(), TradeBalance.current()).orElseThrow();
            OfferBuyPayload order = new OfferBuyPayload(0, entry.stack(), entry.price());
            TestSupport.setIron(player, 0L);
            offer(helper, player, order, OfferShop.Result.NOT_ENOUGH, REFUSED);
            TestSupport.setIron(player, 1_000_000L);
            offer(helper, player, new OfferBuyPayload(0, entry.stack(), entry.price() + 1), OfferShop.Result.STALE, REFUSED);
            for (int slot = 0; slot < 36; slot++) {
                player.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
            }
            offer(helper, player, order, OfferShop.Result.NO_ROOM, REFUSED);
            helper.assertValueEqual(Wallet.balance(player), 1_000_000L, "refusals charge nothing");
            player.getInventory().setItem(0, ItemStack.EMPTY);
            offer(helper, player, order, OfferShop.Result.OK, DONE);
            helper.assertValueEqual(Wallet.balance(player), 1_000_000L - entry.price(), "charged once");
            player.getInventory().setItem(1, ItemStack.EMPTY);
            offer(helper, player, order, OfferShop.Result.SOLD_OUT, REFUSED);
        });
        helper.succeed();
    }

    private static void offer(GameTestHelper helper, ServerPlayer player, OfferBuyPayload order, OfferShop.Result result, List<ResourceLocation> cues) {
        helper.assertValueEqual(cues(() -> helper.assertValueEqual(OfferShop.buyOffer(player, order).result(), result, "the offer")), cues, "cues of " + result);
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void smithSoundsForADealAndARefusalButNotToAStranger(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.getInventory().clearContent();
        BlacksmithNpc smith = helper.spawn(ModEntities.BLACKSMITH.get(), 1, 1, 1);
        smith.startTrading(player);
        smith.getOffers().add(new MerchantOffer(new ItemCost(Items.DIAMOND, 2), new ItemStack(Items.APPLE), 1, 0, 0.05f));
        int deal = smith.getOffers().size() - 1;
        smith(helper, player, smith, deal, 2, SmithShop.Result.NOT_ENOUGH, REFUSED);
        player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 5));
        smith(helper, player, smith, deal, 1, SmithShop.Result.STALE, REFUSED);
        smith(helper, TestSupport.fakePlayer(helper), smith, deal, 2, SmithShop.Result.NOT_TRADING, SILENT);
        helper.assertValueEqual(player.getInventory().countItem(Items.DIAMOND), 5, "refusals take nothing");
        smith(helper, player, smith, deal, 2, SmithShop.Result.OK, DONE);
        helper.assertTrue(player.getInventory().countItem(Items.DIAMOND) == 3 && player.getInventory().countItem(Items.APPLE) == 1, "one deal");
        smith(helper, player, smith, deal, 2, SmithShop.Result.SOLD_OUT, REFUSED);
        helper.succeed();
    }

    private static void smith(GameTestHelper helper, ServerPlayer player, BlacksmithNpc smith, int deal, int seenCost, SmithShop.Result result,
                              List<ResourceLocation> cues) {
        helper.assertValueEqual(cues(() -> helper.assertValueEqual(SmithShop.buy(player, smith, deal, new ItemStack(Items.APPLE), seenCost, 0), result,
                "the deal")), cues, "cues of " + result);
    }

    // ---- Item options ----

    private static OptionEffect option(GameTestHelper helper, String id) {
        return Definitions.get(helper.getLevel(), ModDatapackRegistries.ITEM_OPTION, Mitofus.id(id)).orElseThrow().effect();
    }

    private static ServerPlayer wielder(GameTestHelper helper, ItemStack weapon) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.setItemInHand(InteractionHand.MAIN_HAND, weapon);
        return player;
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theHealingStarSoundsOnlyWhenHealthGoesUp(GameTestHelper helper) {
        OptionEffect heal = option(helper, "heal_allies");
        Zombie target = helper.spawn(EntityType.ZOMBIE, 2, 1, 2);
        ServerPlayer full = wielder(helper, new ItemStack(ModItems.HERMITAGE_MORNING_STAR.get()));
        helper.assertValueEqual(cues(() -> heal.onHit(full, target, 1, 1f)), SILENT, "at full health");
        ServerPlayer hurt = wielder(helper, new ItemStack(ModItems.HERMITAGE_MORNING_STAR.get()));
        hurt.setHealth(10);
        helper.assertValueEqual(cues(() -> heal.onHit(hurt, target, 1, 1f)), List.of(HealAlliesOptionEffect.CUE), "healed");
        helper.assertValueEqual(cues(() -> heal.onHit(hurt, target, 1, 1f)), SILENT, "resting");
        ServerPlayer refused = wielder(helper, new ItemStack(ModItems.HERMITAGE_MORNING_STAR.get()));
        refused.setHealth(10);
        Consumer<LivingHealEvent> refuse = event -> event.setCanceled(event.isCanceled() || event.getEntity() == refused);
        NeoForge.EVENT_BUS.addListener(LivingHealEvent.class, refuse);
        try {
            helper.assertValueEqual(cues(() -> heal.onHit(refused, target, 1, 1f)), SILENT, "healing refused");
        } finally {
            NeoForge.EVENT_BUS.unregister(refuse);
        }
        helper.succeed();
    }

    /** Two hurt allies and a wielder at full health: one cue, and only the wielder gets it. */
    @GameTest(template = TestSupport.EMPTY)
    public static void healingOthersSoundsOnceForTheWielderAlone(GameTestHelper helper) {
        ServerPlayer wielder = wielder(helper, new ItemStack(ModItems.HERMITAGE_MORNING_STAR.get()));
        List<ServerPlayer> allies = List.of(TestSupport.fakePlayer(helper), TestSupport.fakePlayer(helper));
        List<ResourceLocation> own = received(wielder);
        List<ResourceLocation> others = new ArrayList<>();
        List<List<ResourceLocation>> heard = allies.stream().map(ActionFeedbackTests::received).toList();
        try {
            for (ServerPlayer ally : allies) {
                helper.getLevel().addNewPlayer(ally);
                ally.setHealth(10);
            }
            option(helper, "heal_allies").onHit(wielder, helper.spawn(EntityType.ZOMBIE, 2, 1, 2), 1, 1f);
            for (ServerPlayer ally : allies) {
                helper.assertValueEqual(ally.getHealth(), 11f, "the ally is healed");
            }
        } finally {
            allies.forEach(ally -> helper.getLevel().removePlayerImmediately(ally, Entity.RemovalReason.DISCARDED));
        }
        heard.forEach(others::addAll);
        helper.assertValueEqual(own, List.of(HealAlliesOptionEffect.CUE), "one cue for two allies");
        helper.assertValueEqual(others, SILENT, "the allies get none");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theCleansingWandSoundsOnlyWhenAStatusGoes(GameTestHelper helper) {
        OptionEffect cleanse = option(helper, "cleanse");
        ServerPlayer player = wielder(helper, new ItemStack(ModItems.JET_WAND.get()));
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200));
        helper.assertValueEqual(cues(() -> cleanse.tickWorn(player, 30f)), SILENT, "nothing harmful");
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
        helper.assertValueEqual(cues(() -> cleanse.tickWorn(player, 30f)), List.of(CleanseOptionEffect.CUE), "poison removed");
        player.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
        helper.assertValueEqual(cues(() -> cleanse.tickWorn(player, 30f)), SILENT, "resting");

        ServerPlayer kept = wielder(helper, new ItemStack(ModItems.JET_WAND.get()));
        kept.addEffect(new MobEffectInstance(MobEffects.POISON, 200));
        Consumer<MobEffectEvent.Remove> refuse = event -> event.setCanceled(event.isCanceled() || event.getEntity() == kept);
        NeoForge.EVENT_BUS.addListener(MobEffectEvent.Remove.class, refuse);
        try {
            helper.assertValueEqual(cues(() -> cleanse.tickWorn(kept, 30f)), SILENT, "a removal another mod refused");
        } finally {
            NeoForge.EVENT_BUS.unregister(refuse);
        }
        helper.succeed();
    }

    // ---- The cues ----

    /** The shipped cues decode and name one sound the game has; the order cues draw nothing. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theFeedbackCuesDecodeAndTheirSoundsExist(GameTestHelper helper) {
        for (ResourceLocation id : List.of(TradeFeedback.DONE, TradeFeedback.REFUSED, HealAlliesOptionEffect.CUE, CleanseOptionEffect.CUE)) {
            VfxCue cue = cue(id);
            helper.assertValueEqual(cue.sounds().size(), 1, id + " sounds");
            ResourceLocation event = cue.sounds().get(0).event();
            helper.assertTrue(BuiltInRegistries.SOUND_EVENT.containsKey(event), id + ": unknown sound " + event);
            helper.assertTrue(!id.getPath().startsWith("trade/") || cue.layers().isEmpty(), id + " draws nothing");
        }
        helper.succeed();
    }

    private static VfxCue cue(ResourceLocation id) {
        try (InputStreamReader reader = new InputStreamReader(ActionFeedbackTests.class.getResourceAsStream(
                "/assets/" + id.getNamespace() + "/vfx/" + id.getPath() + ".json"), StandardCharsets.UTF_8)) {
            return VfxCue.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow(IllegalStateException::new);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
