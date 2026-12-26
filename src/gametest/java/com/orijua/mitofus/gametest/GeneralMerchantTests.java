package com.orijua.mitofus.gametest;

import com.google.gson.JsonElement;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.CommodityBalance;
import com.orijua.mitofus.core.config.TradeBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.board.BoardVillages;
import com.orijua.mitofus.feature.economy.ApprenticeSales;
import com.orijua.mitofus.feature.economy.CommodityQuote;
import com.orijua.mitofus.feature.economy.CommoditySales;
import com.orijua.mitofus.feature.economy.CommodityService;
import com.orijua.mitofus.feature.economy.CommodityService.Result;
import com.orijua.mitofus.feature.economy.OfferBought;
import com.orijua.mitofus.feature.economy.Purse;
import com.orijua.mitofus.feature.economy.SaleRequests;
import com.orijua.mitofus.feature.economy.TradeFeedback;
import com.orijua.mitofus.feature.economy.TradeGoods;
import com.orijua.mitofus.feature.economy.TradeRules;
import com.orijua.mitofus.feature.economy.TradeSellPayload;
import com.orijua.mitofus.feature.economy.TradeService;
import com.orijua.mitofus.feature.economy.Wallet;
import com.orijua.mitofus.feature.economy.WalletLimit;
import com.orijua.mitofus.feature.economy.WalletLimits;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.npc.GeneralMerchant;
import com.orijua.mitofus.feature.npc.GeneralMerchantMenu;
import com.orijua.mitofus.feature.npc.GeneralMerchantNpc;
import com.orijua.mitofus.feature.npc.MerchantCommodityPayload;
import com.orijua.mitofus.feature.npc.MerchantGearPayload;
import com.orijua.mitofus.feature.npc.MerchantStatePayload;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.neoforged.neoforge.attachment.AttachmentHolder;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** The general merchant's pilot: who may sell and where, equipment exactly as in the Trade tab, and one fish for exact copper. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class GeneralMerchantTests {
    private GeneralMerchantTests() {
    }

    // ---- Support ----

    private static Item trout() {
        return ModItems.SPOTTED_TROUT.get();
    }

    private static GeneralMerchantNpc merchant(GameTestHelper helper) {
        return helper.spawn(ModEntities.GENERAL_MERCHANT.get(), 1, 1, 1);
    }

    /** A player at the merchant's open window, with nothing carried and nothing in the purse. */
    private static ServerPlayer customer(GameTestHelper helper, GeneralMerchantNpc merchant) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.getInventory().clearContent();
        player.setData(ModAttachments.PURSE.get(), Purse.EMPTY);
        open(player, merchant, 7);
        return player;
    }

    private static void open(ServerPlayer player, GeneralMerchantNpc merchant, int containerId) {
        player.containerMenu = new GeneralMerchantMenu(containerId, player.getInventory(), merchant, CommodityService.quote(player));
    }

    private static MerchantCommodityPayload order(ServerPlayer player, int units) {
        return new MerchantCommodityPayload(player.containerMenu.containerId, SaleRequests.nextClientId(), units, CommodityService.quote(player));
    }

    private static Result sell(ServerPlayer player, int units) {
        return send(player, order(player, units));
    }

    private static Result send(ServerPlayer player, MerchantCommodityPayload order) {
        return GeneralMerchant.sellCommodity(player, order).map(CommodityService.Outcome::result).orElse(null);
    }

    private static void give(ServerPlayer player, int slot, int count) {
        player.getInventory().setItem(slot, new ItemStack(trout(), count));
    }

    private static int soldToday(ServerPlayer player) {
        return CommodityService.quote(player).soldToday();
    }

    /** Everything a sale could change. */
    private record State(List<ItemStack> bag, Purse purse, CommoditySales sales) {
        static State of(ServerPlayer player) {
            List<ItemStack> bag = new ArrayList<>();
            player.getInventory().items.forEach(stack -> bag.add(stack.copy()));
            player.getInventory().offhand.forEach(stack -> bag.add(stack.copy()));
            return new State(bag, Wallet.purse(player), player.getData(ModAttachments.COMMODITY_SALES.get()));
        }

        void assertSame(GameTestHelper helper, ServerPlayer player, String what) {
            State now = of(player);
            for (int i = 0; i < bag.size(); i++) {
                helper.assertTrue(ItemStack.matches(bag.get(i), now.bag.get(i)), what + ": slot " + i + " was " + bag.get(i) + ", is " + now.bag.get(i));
            }
            helper.assertValueEqual(now.purse, purse, what + ": the purse");
            helper.assertValueEqual(now.sales, sales, what + ": the daily count");
            helper.assertTrue(player.serverLevel().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(4)).isEmpty(),
                    what + ": nothing on the ground");
        }
    }

    private static void refused(GameTestHelper helper, ServerPlayer player, MerchantCommodityPayload order, Result expected, String what) {
        State before = State.of(player);
        Result result = send(player, order);
        helper.assertTrue(result == expected, what + ": expected " + expected + ", got " + result);
        before.assertSame(helper, player, what);
    }

    private static List<ResourceLocation> cues(Runnable body) {
        List<ResourceLocation> sent = new ArrayList<>();
        VfxEvents.recording(payload -> sent.add(payload.cue()), body);
        return sent;
    }

    // ---- The counter: who may deal ----

    @GameTest(template = TestSupport.EMPTY)
    public static void onlyTheOpenWindowOfALiveMerchantWithinReachSells(GameTestHelper helper) {
        GeneralMerchantNpc merchant = merchant(helper);
        ServerPlayer player = customer(helper, merchant);
        give(player, 0, 5);
        MerchantCommodityPayload good = order(player, 1);
        refused(helper, player, new MerchantCommodityPayload(8, good.saleId(), 1, good.seen()), null, "another window's number");
        var window = player.containerMenu;
        player.containerMenu = player.inventoryMenu;
        refused(helper, player, new MerchantCommodityPayload(0, good.saleId(), 1, good.seen()), null, "no merchant window open");
        player.containerMenu = window;
        double x = player.getX();
        player.setPos(x + 9.0, player.getY(), player.getZ());
        refused(helper, player, good, null, "out of reach");
        player.setPos(x, player.getY(), player.getZ());
        MitofusOnlyTests.realWorld(helper, () -> {
            refused(helper, player, good, null, "outside Mitofus");
            helper.assertFalse(window.stillValid(player), "and the window closes");
        });
        helper.assertValueEqual(send(player, good), Result.SOLD, "none of the refusals used up the order");
        MerchantCommodityPayload late = order(player, 1);
        merchant.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
        refused(helper, player, late, null, "an unloaded merchant");
        helper.assertFalse(window.stillValid(player), "its window closes");
        GeneralMerchantNpc other = merchant(helper);
        open(player, other, 9);
        MerchantCommodityPayload last = order(player, 1);
        other.kill();
        refused(helper, player, last, null, "a dead merchant");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aPlayerInAnotherDimensionCannotDeal(GameTestHelper helper) {
        GeneralMerchantNpc merchant = merchant(helper);
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        ServerPlayer player = TestSupport.fakePlayerIn(nether);
        player.setPos(merchant.position());
        helper.assertFalse(GeneralMerchant.canDeal(merchant, player), "the same spot of another dimension");
        open(player, merchant, 7);
        give(player, 0, 3);
        refused(helper, player, order(player, 1), null, "an order from there");
        ServerPlayer here = customer(helper, merchant);
        give(here, 0, 4);
        helper.assertValueEqual(sell(here, 4), Result.SOLD, "four sold here");
        here.setServerLevel(nether);
        helper.assertValueEqual(soldToday(here), 4, "they count in every dimension");
        helper.assertValueEqual(CommodityService.quote(player).day(), TradeRules.day(helper.getLevel().getGameTime()), "every dimension shares the day");
        helper.succeed();
    }

    // ---- Equipment ----

    private static ItemStack sword(ItemRating rating) {
        ItemStack stack = new ItemStack(Items.IRON_SWORD);
        stack.set(ModDataComponents.ITEM_RATING, rating);
        return stack;
    }

    private static TradeSellPayload gear(ServerPlayer player, int... slots) {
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
        return new TradeSellPayload(entries);
    }

    /** From the same starting state, the journal and the merchant pay the same and leave the same pressure and apprentice count. */
    @GameTest(template = TestSupport.EMPTY)
    public static void equipmentSellsExactlyAsInTheTradeTab(GameTestHelper helper) {
        GeneralMerchantNpc merchant = merchant(helper);
        ServerPlayer journal = customer(helper, merchant);
        ServerPlayer counter = customer(helper, merchant);
        for (ServerPlayer player : List.of(journal, counter)) {
            player.getInventory().setItem(0, sword(ItemRating.EPIC));
            player.getInventory().setItem(1, sword(ItemRating.EPIC));
            ItemStack made = sword(ItemRating.RARE);
            made.set(ModDataComponents.APPRENTICE_MADE, net.minecraft.util.Unit.INSTANCE);
            player.getInventory().setItem(2, made);
        }
        TradeSellPayload one = gear(journal, 0, 1, 2);
        TradeSellPayload two = gear(counter, 0, 1, 2);
        for (int i = 0; i < 3; i++) {
            helper.assertValueEqual(two.entries().get(i).expectedPrice(), one.entries().get(i).expectedPrice(), "the same quote for piece " + i);
        }
        TradeService.Batch a = TradeService.sell(journal, one);
        TradeService.Batch b = GeneralMerchant.sellGear(counter, new MerchantGearPayload(7, two)).orElseThrow();
        helper.assertTrue(a.sold() == 3 && a.equals(b), "the same result: " + a + " and " + b);
        helper.assertValueEqual(Wallet.purse(counter), Wallet.purse(journal), "the same payout");
        helper.assertValueEqual(TradeService.saturation(counter), TradeService.saturation(journal), "the same pressure");
        ApprenticeSales earned = counter.getData(ModAttachments.APPRENTICE_SALES.get());
        helper.assertTrue(earned.iron() > 0L && earned.equals(journal.getData(ModAttachments.APPRENTICE_SALES.get())), "the same apprentice count: " + earned);
        helper.assertValueEqual(soldToday(counter), 0, "equipment does not count as fish");
        helper.succeed();
    }

    /** One pressure and one replay guard for both ways in. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theTwoWaysInShareThePressureAndTheReplayGuard(GameTestHelper helper) {
        ServerPlayer player = customer(helper, merchant(helper));
        player.getInventory().setItem(0, sword(ItemRating.EPIC));
        player.getInventory().setItem(1, sword(ItemRating.EPIC));
        TradeSellPayload first = gear(player, 0);
        TradeSellPayload stale = gear(player, 1);
        helper.assertValueEqual(TradeService.sell(player, first).sold(), 1, "sold in the journal");
        long paid = Wallet.balance(player);
        player.getInventory().setItem(0, sword(ItemRating.EPIC));
        helper.assertValueEqual(GeneralMerchant.sellGear(player, new MerchantGearPayload(7, first)).orElseThrow().first(),
                TradeService.Result.DUPLICATE, "the same order at the merchant is a replay");
        helper.assertValueEqual(GeneralMerchant.sellGear(player, new MerchantGearPayload(7, stale)).orElseThrow().first(),
                TradeService.Result.STALE, "the journal's sale lowered the price here too");
        helper.assertValueEqual(Wallet.balance(player), paid, "paid once");
        helper.assertTrue(GeneralMerchant.sellGear(player, new MerchantGearPayload(8, gear(player, 1))).isEmpty()
                && !player.getInventory().getItem(1).isEmpty(), "a forged window number sells nothing");
        helper.assertValueEqual(player.getData(ModAttachments.OFFER_BOUGHT.get()), OfferBought.EMPTY, "the daily offer is apart");
        helper.succeed();
    }

    // ---- The fish: payout and limit ----

    @GameTest(template = TestSupport.EMPTY)
    public static void theShippedPriceIsTwelveCopperForTenADay(GameTestHelper helper) {
        ServerPlayer player = customer(helper, merchant(helper));
        CommodityQuote quote = CommodityService.quote(player);
        helper.assertTrue(quote.item() == trout() && quote.unitCopper() == 12 && quote.dailyUnits() == 10 && quote.remaining() == 10, "" + quote);
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void fishPayExactCopperAcrossPartialStacks(GameTestHelper helper) {
        ServerPlayer player = customer(helper, merchant(helper));
        player.setData(ModAttachments.PURSE.get(), new Purse(0L, 99));
        var stats = player.getData(ModAttachments.PLAYER_STATS.get());
        var professions = player.getData(ModAttachments.PLAYER_PROFESSIONS.get());
        var catches = player.getData(ModAttachments.CATCH_LOG.get());
        give(player, 3, 2);
        give(player, 20, 6);
        helper.assertValueEqual(sell(player, 1), Result.SOLD, "one fish");
        helper.assertValueEqual(Wallet.purse(player), new Purse(1L, 11), "99 + 12 = 111 copper");
        helper.assertValueEqual(sell(player, 4), Result.SOLD, "four fish from two stacks");
        helper.assertValueEqual(Wallet.totalCopper(player), 159L, "and 48 more");
        helper.assertValueEqual(CommodityService.carried(player, trout()), 3, "five fish are gone");
        helper.assertValueEqual(soldToday(player), 5, "five counted");
        helper.assertTrue(stats.equals(player.getData(ModAttachments.PLAYER_STATS.get()))
                && professions.equals(player.getData(ModAttachments.PLAYER_PROFESSIONS.get()))
                && catches.equals(player.getData(ModAttachments.CATCH_LOG.get())), "no XP and no catch from a sale");
        helper.assertTrue(TradeService.saturation(player).entries().isEmpty(), "no pressure on the equipment");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theEleventhFishOfTheDayIsRefusedAtEveryMerchant(GameTestHelper helper) {
        GeneralMerchantNpc merchant = merchant(helper);
        ServerPlayer player = customer(helper, merchant);
        give(player, 0, 20);
        refused(helper, player, order(player, 11), Result.LIMIT, "eleven at once");
        helper.assertValueEqual(sell(player, 10), Result.SOLD, "ten");
        helper.assertValueEqual(Wallet.purse(player), new Purse(1L, 20), "120 copper");
        refused(helper, player, order(player, 1), Result.LIMIT, "the eleventh");
        open(player, helper.spawn(ModEntities.GENERAL_MERCHANT.get(), 2, 1, 1), 8);
        refused(helper, player, order(player, 1), Result.LIMIT, "another merchant is the same limit");
        ServerPlayer second = customer(helper, merchant);
        give(second, 0, 1);
        helper.assertValueEqual(sell(second, 1), Result.SOLD, "another player has their own");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void onlyThePlainRawTroutIsBought(GameTestHelper helper) {
        ServerPlayer player = customer(helper, merchant(helper));
        Inventory bag = player.getInventory();
        ItemStack named = new ItemStack(trout(), 3);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Lucky"));
        ItemStack loaned = new ItemStack(trout(), 3);
        loaned.set(ModDataComponents.LOANED_FOR, Mitofus.id("some_quest"));
        bag.setItem(0, named);
        bag.setItem(1, loaned);
        bag.setItem(2, new ItemStack(ModItems.COOKED_SPOTTED_TROUT.get(), 5));
        bag.setItem(3, new ItemStack(Items.SALMON, 5));
        refused(helper, player, order(player, 1), Result.NOT_ENOUGH, "nothing plain to sell");
        give(player, 4, 1);
        refused(helper, player, order(player, 2), Result.NOT_ENOUGH, "one plain and two asked");
        helper.assertValueEqual(sell(player, 1), Result.SOLD, "the plain one");
        helper.assertTrue(bag.getItem(0).getCount() == 3 && bag.getItem(1).getCount() == 3 && bag.getItem(4).isEmpty(), "the others stay");
        CommodityQuote quote = CommodityService.quote(player);
        CommodityQuote cooked = new CommodityQuote(ModItems.COOKED_SPOTTED_TROUT.get(), quote.unitCopper(), quote.dailyUnits(), quote.soldToday(), quote.day());
        refused(helper, player, new MerchantCommodityPayload(7, SaleRequests.nextClientId(), 1, cooked), Result.STALE, "an order for the cooked one");
        helper.succeed();
    }

    // ---- Stale, forged and repeated orders ----

    @GameTest(template = TestSupport.EMPTY)
    public static void aForgedOrRepeatedOrderChangesNothing(GameTestHelper helper) {
        ServerPlayer player = customer(helper, merchant(helper));
        give(player, 0, 20);
        CommodityQuote real = CommodityService.quote(player);
        for (int units : new int[]{0, -1, Integer.MIN_VALUE}) {
            refused(helper, player, order(player, units), Result.INVALID, units + " units");
        }
        refused(helper, player, order(player, Integer.MAX_VALUE), Result.LIMIT, "a huge number of units");
        for (CommodityQuote forged : List.of(
                new CommodityQuote(trout(), 9_999, 10, 0, real.day()), new CommodityQuote(trout(), 12, 1_000, 0, real.day()),
                new CommodityQuote(trout(), 12, 10, -5, real.day()), new CommodityQuote(trout(), 12, 10, 0, real.day() + 1),
                new CommodityQuote(trout(), 12, 10, 0, real.day() - 1))) {
            refused(helper, player, new MerchantCommodityPayload(7, SaleRequests.nextClientId(), 1, forged), Result.STALE, "" + forged);
        }
        MerchantCommodityPayload order = order(player, 2);
        helper.assertValueEqual(cues(() -> helper.assertValueEqual(send(player, order), Result.SOLD, "the first")), List.of(TradeFeedback.DONE), "one sound");
        helper.assertValueEqual(cues(() -> refused(helper, player, order, Result.DUPLICATE, "the same order again")), List.of(), "a replay is silent");
        helper.assertTrue(CommodityService.message(new CommodityService.Outcome(Result.DUPLICATE, trout(), 0, 0L)).isEmpty(), "and says nothing");
        MerchantCommodityPayload second = new MerchantCommodityPayload(7, SaleRequests.nextClientId(), 2, order.seen());
        helper.assertValueEqual(cues(() -> refused(helper, player, second, Result.STALE, "a new order with the old quote")),
                List.of(TradeFeedback.REFUSED), "a refusal sounds as one");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aReloadOfThePriceOrTheLimitIsShownBeforeSelling(GameTestHelper helper) {
        ServerPlayer player = customer(helper, merchant(helper));
        give(player, 0, 20);
        helper.assertValueEqual(sell(player, 4), Result.SOLD, "four at the shipped price");
        MerchantCommodityPayload seen = order(player, 1);
        try {
            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = BalanceReloadTests.shipped(helper);
            BalanceReloadTests.edit(files, ModDatapackRegistries.COMMODITY, json -> {
                json.addProperty("unit_copper", 5);
                json.addProperty("daily_units", 3);
            });
            BalanceReloadTests.reload(helper, files);
            refused(helper, player, seen, Result.STALE, "the price seen before the reload");
            player.containerMenu.broadcastChanges();
            helper.assertTrue(((GeneralMerchantMenu) player.containerMenu).quote().unitCopper() == 5, "the open window gets the new one");
            refused(helper, player, order(player, 1), Result.LIMIT, "a limit now under what was sold");
            BalanceReloadTests.edit(files, ModDatapackRegistries.COMMODITY, json -> json.addProperty("unit_copper", -5));
            BalanceReloadTests.reload(helper, files);
            helper.assertValueEqual(CommodityBalance.current().unitCopper(), 5, "a broken file keeps the last good one");
        } finally {
            BalanceReloadTests.reload(helper, BalanceReloadTests.shipped(helper));
        }
        helper.assertValueEqual(CommodityBalance.current(), CommodityBalance.DEFAULT, "the shipped numbers are back");
        CommodityBalance.withOverride(new CommodityBalance(Mitofus.id("no_such_fish"), 12, 10),
                () -> refused(helper, player, order(player, 1), Result.LIMIT, "an item that does not exist"));
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theOrdersTravelWhole(GameTestHelper helper) {
        ServerPlayer player = customer(helper, merchant(helper));
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess());
        MerchantCommodityPayload sent = order(player, 3);
        MerchantCommodityPayload.STREAM_CODEC.encode(buffer, sent);
        helper.assertValueEqual(MerchantCommodityPayload.STREAM_CODEC.decode(buffer), sent, "the fish order");
        player.getInventory().setItem(1, sword(ItemRating.EPIC));
        MerchantGearPayload pieces = new MerchantGearPayload(7, gear(player, 1));
        MerchantGearPayload.STREAM_CODEC.encode(buffer, pieces);
        MerchantGearPayload read = MerchantGearPayload.STREAM_CODEC.decode(buffer);
        helper.assertTrue(read.containerId() == 7 && read.order().saleId() == pieces.order().saleId()
                && ItemStack.matches(read.order().entries().get(0).expected(), pieces.order().entries().get(0).expected()), "the equipment order");
        MerchantStatePayload state = new MerchantStatePayload(7, sent.seen(), Optional.of(Component.literal("Done")));
        MerchantStatePayload.STREAM_CODEC.encode(buffer, state);
        helper.assertValueEqual(MerchantStatePayload.STREAM_CODEC.decode(buffer), state, "the answer");
        helper.assertValueEqual(buffer.readableBytes(), 0, "read to the end");
        helper.succeed();
    }

    /**
     * With a real connection and the real window: a sale from the main bag sends the bag whole, because the client drops
     * single slots of it while another window is open.
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void clickingTheMerchantOpensTheWindowAndASaleSendsTheWholeBag(GameTestHelper helper) {
        GeneralMerchantNpc merchant = merchant(helper);
        ServerPlayer player = TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
        List<Packet<?>> sent = new ArrayList<>();
        new ServerGamePacketListenerImpl(player.server, new Connection(PacketFlow.CLIENTBOUND), player,
                CommonListenerCookie.createInitial(player.getGameProfile(), false)) {
            @Override
            public void send(Packet<?> packet) {
                sent.add(packet);
            }
        };
        player.initInventoryMenu();
        merchant.interact(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.containerMenu == player.inventoryMenu, "too far away: no window");
        player.setPos(merchant.position());
        merchant.interact(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(player.containerMenu instanceof GeneralMerchantMenu menu && menu.stillValid(player), "the window is open");
        give(player, 20, 3);
        sent.clear();
        helper.assertValueEqual(sell(player, 2), Result.SOLD, "sold from the main bag");
        boolean whole = sent.stream().anyMatch(packet -> packet instanceof ClientboundContainerSetContentPacket bag && bag.getContainerId() == 0
                && bag.getItems().get(20).is(trout()) && bag.getItems().get(20).getCount() == 1);
        helper.assertTrue(whole, "the client gets the bag with one fish left: " + sent);
        helper.succeed();
    }

    // ---- The money ----

    @GameTest(template = TestSupport.EMPTY)
    public static void aFullPurseGivesCoinsOrRefusesButNeverDropsThem(GameTestHelper helper) {
        WalletLimits.withOverride(new WalletLimit(1L), () -> {
            ServerPlayer player = customer(helper, merchant(helper));
            player.setData(ModAttachments.PURSE.get(), new Purse(99L, 95));
            give(player, 0, 5);
            helper.assertValueEqual(sell(player, 1), Result.SOLD, "the purse takes 5 copper and the bag 7");
            helper.assertTrue(Wallet.purse(player).equals(new Purse(100L)) && player.getInventory().countItem(ModItems.COPPER_COIN.get()) == 7,
                    "purse " + Wallet.purse(player));
            player.getInventory().clearContent();
            for (int slot = 0; slot < 36; slot++) {
                player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
            }
            give(player, 0, 1);
            refused(helper, player, order(player, 1), Result.NO_ROOM, "no room but the fish's own slot");
            player.getInventory().offhand.set(0, new ItemStack(ModItems.COPPER_COIN.get(), 1));
            helper.assertValueEqual(sell(player, 1), Result.SOLD, "a started stack in the other hand is room");
            helper.assertValueEqual(player.getInventory().offhand.get(0).getCount(), 13, "twelve more copper coins");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aFailureAtAnyStepUndoesTheWholeSale(GameTestHelper helper) {
        WalletLimits.withOverride(new WalletLimit(1L), () -> {
            for (CommodityService.Step failing : CommodityService.Step.values()) {
                ServerPlayer player = failurePlayer(helper);
                MerchantCommodityPayload order = order(player, 4);
                CommodityService.AFTER_STEP = step -> {
                    if (step == failing) {
                        throw new IllegalStateException("test: broke after " + step);
                    }
                };
                try {
                    helper.assertValueEqual(cues(() -> refused(helper, player, order, Result.FAILED, "after " + failing)),
                            List.of(TradeFeedback.REFUSED), "no false success after " + failing);
                } finally {
                    CommodityService.AFTER_STEP = step -> {
                    };
                }
                helper.assertValueEqual(sell(player, 4), Result.SOLD, "the next order works after " + failing);
            }
            ServerPlayer player = failurePlayer(helper);
            MerchantCommodityPayload order = order(player, 4);
            Wallet.BETWEEN_WRITES = () -> {
                throw new IllegalStateException("test: the credit broke halfway");
            };
            try {
                refused(helper, player, order, Result.FAILED, "a credit that breaks between the coins and the purse");
            } finally {
                Wallet.BETWEEN_WRITES = () -> {
                };
            }
        });
        helper.succeed();
    }

    /** Fish in two stacks and in the other hand, five already sold, and a purse that will spill coins into the bag. */
    private static ServerPlayer failurePlayer(GameTestHelper helper) {
        ServerPlayer player = customer(helper, merchant(helper));
        player.setData(ModAttachments.PURSE.get(), new Purse(99L, 90));
        player.setData(ModAttachments.COMMODITY_SALES.get(), new CommoditySales(CommodityService.quote(player).day(), 5));
        give(player, 2, 1);
        give(player, 9, 2);
        player.getInventory().offhand.set(0, new ItemStack(trout(), 1));
        return player;
    }

    // ---- What is saved ----

    private static void load(ServerPlayer player, CompoundTag attachments) {
        CompoundTag file = player.saveWithoutId(new CompoundTag());
        file.put(AttachmentHolder.ATTACHMENTS_NBT_KEY, attachments);
        player.load(file);
    }

    private static CompoundTag saved(ServerPlayer player) {
        return player.saveWithoutId(new CompoundTag()).getCompound(AttachmentHolder.ATTACHMENTS_NBT_KEY);
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theDailyCountSurvivesDeathAndRejoinAndEndsWithTheDay(GameTestHelper helper) {
        GeneralMerchantNpc merchant = merchant(helper);
        ServerPlayer player = customer(helper, merchant);
        give(player, 0, 10);
        helper.assertValueEqual(sell(player, 10), Result.SOLD, "the whole day");
        ServerPlayer reborn = customer(helper, merchant);
        reborn.restoreFrom(player, false);
        helper.assertValueEqual(soldToday(reborn), 10, "after dying");
        ServerPlayer back = customer(helper, merchant);
        load(back, saved(player));
        open(back, merchant, 7);
        give(back, 0, 10);
        helper.assertValueEqual(soldToday(back), 10, "after leaving and joining");
        ServerLevel level = helper.getLevel();
        long clock = level.getDayTime();
        level.setDayTime(clock + 48_000L);
        try {
            refused(helper, back, order(back, 1), Result.LIMIT, "changing the time of day is not a new day");
        } finally {
            level.setDayTime(clock);
        }
        long today = CommodityService.quote(back).day();
        back.setData(ModAttachments.COMMODITY_SALES.get(), new CommoditySales(today + 1, 10));
        helper.assertValueEqual(CommodityService.quote(back).remaining(), 10, "a full count of another day leaves this one whole");
        helper.assertValueEqual(sell(back, 10), Result.SOLD, "ten more");
        helper.assertValueEqual(back.getData(ModAttachments.COMMODITY_SALES.get()), new CommoditySales(today, 10), "counted on this day");
        ModAttachments.resetAll(back);
        helper.assertValueEqual(soldToday(back), 0, "the full reset clears it");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void anOldCharacterStartsAtZeroAndAnUnreadableRecordStopsTheSale(GameTestHelper helper) {
        GeneralMerchantNpc merchant = merchant(helper);
        ServerPlayer old = customer(helper, merchant);
        load(old, new CompoundTag());
        open(old, merchant, 7);
        give(old, 0, 1);
        helper.assertValueEqual(sell(old, 1), Result.SOLD, "a character without the record");

        ServerPlayer broken = customer(helper, merchant);
        CompoundTag bad = new CompoundTag();
        bad.putLong("day", 3L);
        bad.putInt("units", -4);
        CompoundTag file = new CompoundTag();
        file.put("mitofus:commodity_sales", bad);
        load(broken, file);
        open(broken, merchant, 7);
        give(broken, 0, 3);
        helper.assertValueEqual(CommodityService.quote(broken).remaining(), 0, "nothing is offered");
        refused(helper, broken, order(broken, 1), Result.BLOCKED, "an unreadable record");
        helper.assertValueEqual(saved(broken).getCompound("mitofus:unreadable_attachments").getCompound("commodity_sales").get("raw"), bad,
                "the original is kept");
        broken.getInventory().setItem(1, sword(ItemRating.EPIC));
        helper.assertValueEqual(GeneralMerchant.sellGear(broken, new MerchantGearPayload(7, gear(broken, 1))).orElseThrow().sold(), 1,
                "the equipment still sells");

        ServerPlayer frozen = customer(helper, merchant);
        PreservedAttachmentTests.freezePurse(frozen);
        open(frozen, merchant, 7);
        give(frozen, 0, 3);
        refused(helper, frozen, order(frozen, 1), Result.BLOCKED, "a purse that could not be read");
        helper.succeed();
    }

    // ---- Placing it ----

    @GameTest(template = TestSupport.EMPTY)
    public static void theCommandPlacesItOnlyInMitofusOutsideCovadonga(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        Runnable command = () -> helper.getLevel().getServer().getCommands()
                .performPrefixedCommand(player.createCommandSourceStack().withPermission(4), "mitofus spawn merchant");
        var found = (java.util.function.Supplier<List<GeneralMerchantNpc>>) () ->
                helper.getLevel().getEntitiesOfClass(GeneralMerchantNpc.class, player.getBoundingBox().inflate(5));
        MitofusOnlyTests.realWorld(helper, command);
        helper.assertTrue(found.get().isEmpty(), "not in the real world");
        BlockPos at = player.blockPosition();
        BoardVillages.testArea(new BoundingBox(at.getX() - 5, at.getY() - 5, at.getZ() - 5, at.getX() + 5, at.getY() + 5, at.getZ() + 5));
        try {
            command.run();
        } finally {
            BoardVillages.testArea(null);
        }
        helper.assertTrue(found.get().isEmpty(), "not in Covadonga");
        command.run();
        helper.assertValueEqual(found.get().size(), 1, "one merchant");
        GeneralMerchantNpc merchant = found.get().get(0);
        helper.assertTrue(merchant.requiresCustomPersistence() && merchant.isInvulnerableTo(player.damageSources().mobAttack(merchant)),
                "it stays and mobs cannot hurt it");
        merchant.discard();
        helper.succeed();
    }
}
