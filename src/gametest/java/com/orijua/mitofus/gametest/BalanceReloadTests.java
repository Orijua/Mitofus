package com.orijua.mitofus.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.BalanceData;
import com.orijua.mitofus.core.config.AppraisalBalance;
import com.orijua.mitofus.core.config.CoachBalance;
import com.orijua.mitofus.core.config.EnhanceBalance;
import com.orijua.mitofus.core.config.EquipLevelBalance;
import com.orijua.mitofus.core.config.BowRarityBalance;
import com.orijua.mitofus.core.config.SwordRarityBalance;
import com.orijua.mitofus.core.config.RarityBalance;
import com.orijua.mitofus.core.config.OfferBalance;
import com.orijua.mitofus.core.config.SmithShopBalance;
import com.orijua.mitofus.core.config.StorageBalance;
import com.orijua.mitofus.core.config.TradeBalance;
import com.orijua.mitofus.core.registry.DefinitionOverlay;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ReloadableDefinitions;
import com.orijua.mitofus.feature.economy.OfferBought;
import com.orijua.mitofus.feature.economy.OfferEntry;
import com.orijua.mitofus.feature.economy.OfferShop;
import com.orijua.mitofus.feature.economy.Wallet;
import net.minecraft.core.RegistryAccess;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.economy.TradeGoods;
import com.orijua.mitofus.feature.economy.TradeService;
import com.orijua.mitofus.feature.npc.BlacksmithNpc;
import com.orijua.mitofus.feature.npc.SmithShop;
import com.orijua.mitofus.feature.storage.Storage;
import com.orijua.mitofus.feature.storage.StorageRules;
import com.orijua.mitofus.feature.storage.StorageService;
import com.orijua.mitofus.feature.storage.StorekeeperNpc;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.neoforged.fml.util.thread.SidedThreadGroups;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The economy numbers live in data and follow {@code /reload}: the server uses the new ones at once, the clients receive them,
 * a broken file changes nothing, and a price a player saw before the reload is refused without charging. Each test swaps the
 * server's definitions as a reload would and puts the shipped ones back before it ends.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class BalanceReloadTests {
    private BalanceReloadTests() {
    }

    static Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> shipped(GameTestHelper helper) {
        Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = new HashMap<>();
        ReloadableDefinitions.read(helper.getLevel().getServer().getResourceManager()).forEach((key, map) -> files.put(key, new HashMap<>(map)));
        return files;
    }

    /** Edits the one file of a registry, as a datapack on top of the mod would. */
    static void edit(Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files, ResourceKey<?> registry, Consumer<JsonObject> change) {
        JsonObject json = files.get(registry).get(BalanceData.ID).deepCopy().getAsJsonObject();
        change.accept(json);
        files.get(registry).put(BalanceData.ID, json);
    }

    static void reload(GameTestHelper helper, Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files) {
        ReloadableDefinitions.apply(files, helper.getLevel().registryAccess());
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theShippedFilesAreInForceBeforeAnyReload(GameTestHelper helper) {
        helper.assertTrue(TradeBalance.current().equals(TradeBalance.DEFAULT), "trade");
        helper.assertTrue(OfferBalance.current().equals(OfferBalance.DEFAULT), "offer");
        helper.assertTrue(StorageBalance.current().equals(StorageBalance.DEFAULT), "storage");
        helper.assertTrue(SmithShopBalance.current().equals(SmithShopBalance.DEFAULT), "smith shop");
        helper.assertTrue(CoachBalance.current().equals(CoachBalance.DEFAULT), "coach");
        helper.assertTrue(EnhanceBalance.current().equals(EnhanceBalance.DEFAULT), "enhancement");
        helper.assertTrue(RarityBalance.current().equals(RarityBalance.DEFAULT), "rarity");
        helper.assertTrue(BowRarityBalance.current().equals(BowRarityBalance.DEFAULT), "bow rarity");
        helper.assertTrue(SwordRarityBalance.current().equals(SwordRarityBalance.DEFAULT), "sword rarity");
        helper.assertTrue(EquipLevelBalance.current().equals(EquipLevelBalance.DEFAULT), "equip level");
        helper.assertTrue(AppraisalBalance.current().equals(AppraisalBalance.DEFAULT), "appraisal");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aReloadChangesTheNumbersAndTheClientReceivesThem(GameTestHelper helper) {
        try {
            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = shipped(helper);
            edit(files, ModDatapackRegistries.TRADE, json -> json.addProperty("sell_share", 0.2));
            edit(files, ModDatapackRegistries.OFFER, json -> json.addProperty("buy_multiplier", 5.0));
            edit(files, ModDatapackRegistries.STORAGE, json -> json.addProperty("row3_iron", 77));
            edit(files, ModDatapackRegistries.SMITH_SHOP, json -> json.addProperty("eye_price", 11));
            edit(files, ModDatapackRegistries.COACH, json -> json.addProperty("base_iron", 600));
            reload(helper, files);

            helper.assertTrue(TradeBalance.current().sellShare() == 0.2, "trade changed");
            helper.assertTrue(OfferBalance.current().buyMultiplier() == 5.0, "offer changed");
            helper.assertTrue(StorageBalance.current().row3Iron() == 77, "storage changed");
            helper.assertTrue(SmithShopBalance.current().eyePrice() == 11, "smith shop changed");
            helper.assertTrue(CoachBalance.current().baseIron() == 600, "coach changed");
            helper.assertTrue(TradeBalance.current().basePrice().equals(TradeBalance.DEFAULT.basePrice()), "what was not edited stays");

            RegistryAccess access = helper.getLevel().registryAccess();
            CompoundTag sent = ReloadableDefinitions.encode(RegistryOps.create(NbtOps.INSTANCE, access));
            ReloadableDefinitions.receive(sent, access);
            for (ResourceKey<?> registry : List.of(ModDatapackRegistries.TRADE, ModDatapackRegistries.OFFER, ModDatapackRegistries.STORAGE,
                    ModDatapackRegistries.SMITH_SHOP, ModDatapackRegistries.COACH)) {
                helper.assertTrue(clientEntry(registry).equals(serverEntry(registry)), registry.location().getPath() + ": the client holds what the server uses");
            }

            DefinitionOverlay.clearServer();
            DefinitionOverlay.clearClient();
            helper.assertTrue(TradeBalance.current().equals(TradeBalance.DEFAULT) && CoachBalance.current().equals(CoachBalance.DEFAULT),
                    "without a reload the shipped numbers apply again");
            helper.succeed();
        } finally {
            DefinitionOverlay.clearServer();
            DefinitionOverlay.clearClient();
        }
    }

    @SuppressWarnings("unchecked")
    static Object serverEntry(ResourceKey<?> registry) {
        return DefinitionOverlay.of(false, (ResourceKey<net.minecraft.core.Registry<Object>>) registry).orElseThrow().get(BalanceData.ID);
    }

    @SuppressWarnings("unchecked")
    static Object clientEntry(ResourceKey<?> registry) {
        return DefinitionOverlay.of(true, (ResourceKey<net.minecraft.core.Registry<Object>>) registry).orElseThrow().get(BalanceData.ID);
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aBrokenFileKeepsTheNumbersInForce(GameTestHelper helper) {
        try {
            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> bad = shipped(helper);
            edit(bad, ModDatapackRegistries.TRADE, json -> json.addProperty("sell_share", 1.5));
            edit(bad, ModDatapackRegistries.STORAGE, json -> json.addProperty("row3_iron", -5));
            reload(helper, bad);
            helper.assertTrue(TradeBalance.current().equals(TradeBalance.DEFAULT), "a share above 1 changes nothing");
            helper.assertTrue(StorageBalance.current().equals(StorageBalance.DEFAULT), "a negative cost changes nothing");

            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> good = shipped(helper);
            edit(good, ModDatapackRegistries.TRADE, json -> json.addProperty("sell_share", 0.2));
            reload(helper, good);
            helper.assertTrue(TradeBalance.current().sellShare() == 0.2, "a good reload applies");
            reload(helper, bad);
            helper.assertTrue(TradeBalance.current().sellShare() == 0.2, "and a later broken one keeps the last good numbers");
            helper.succeed();
        } finally {
            DefinitionOverlay.clearServer();
            DefinitionOverlay.clearClient();
        }
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aPriceSeenBeforeAReloadIsStaleAndChangesNothing(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.getInventory().clearContent();
        TestSupport.setIron(player, 1_000_000L);
        player.setData(ModAttachments.OFFER_BOUGHT.get(), OfferBought.EMPTY);
        try {
            OfferEntry seen = OfferShop.offer(helper.getLevel(), 7L, OfferBalance.current(), TradeBalance.current()).get(0);

            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = shipped(helper);
            edit(files, ModDatapackRegistries.OFFER, json -> json.addProperty("buy_multiplier", 8.0));
            reload(helper, files);

            OfferBought marks = player.getData(ModAttachments.OFFER_BOUGHT.get());
            OfferShop.Outcome stale = OfferShop.buyOffer(player, 0, seen.stack(), seen.price(), 7L, OfferBalance.current(), TradeBalance.current());
            helper.assertTrue(stale.result() == OfferShop.Result.STALE, "the old price is refused: " + stale.result());
            helper.assertTrue(Wallet.purse(player).iron() == 1_000_000L, "nothing was charged");
            helper.assertTrue(OfferShop.freeSlots(player.getInventory()) == 36 && player.getData(ModAttachments.OFFER_BOUGHT.get()).equals(marks),
                    "nothing was delivered or marked");

            OfferEntry fresh = OfferShop.offer(helper.getLevel(), 7L, OfferBalance.current(), TradeBalance.current()).get(0);
            helper.assertTrue(fresh.price() > seen.price(), "the new multiplier raised the price");
            OfferShop.Outcome bought = OfferShop.buyOffer(player, 0, fresh.stack(), fresh.price(), 7L, OfferBalance.current(), TradeBalance.current());
            helper.assertTrue(bought.result() == OfferShop.Result.OK, "the new price is accepted: " + bought.result());
            helper.assertTrue(Wallet.purse(player).iron() == 1_000_000L - fresh.price(), "and charged exactly once at the new price");
            helper.succeed();
        } finally {
            DefinitionOverlay.clearServer();
            DefinitionOverlay.clearClient();
        }
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theLogicalSideOfTheThreadDecidesWhichSetIsRead(GameTestHelper helper) {
        TradeBalance serverSide = withSellShare(0.2);
        TradeBalance clientSide = withSellShare(0.3);
        try {
            DefinitionOverlay.setServer(Map.of(ModDatapackRegistries.TRADE, Map.of(BalanceData.ID, serverSide)));
            DefinitionOverlay.setClient(Map.of(ModDatapackRegistries.TRADE, Map.of(BalanceData.ID, clientSide)));
            helper.assertTrue(TradeBalance.current() == serverSide, "the server thread reads the server's numbers");
            TradeBalance[] fromClientThread = new TradeBalance[1];
            // What an integrated server has: the render thread beside the server thread, both in one game.
            Thread render = new Thread(SidedThreadGroups.CLIENT, () -> fromClientThread[0] = TradeBalance.current(), "test render thread");
            render.start();
            try {
                render.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            helper.assertTrue(fromClientThread[0] == clientSide, "a client thread reads what the client received");
            helper.succeed();
        } finally {
            DefinitionOverlay.clearServer();
            DefinitionOverlay.clearClient();
        }
    }

    private static TradeBalance withSellShare(double share) {
        TradeBalance d = TradeBalance.DEFAULT;
        return new TradeBalance(d.basePrice(), d.materialMultiplier(), d.otherMaterial(), d.enhancementBonus(), d.levelBonus(), d.optionBonus(),
                d.impossibleMargin(), d.impossibleFactor(), share, d.saturationStep(), d.saturationFloor(), d.recoveryPerDay(), d.pressureCap(),
                d.maxSellGold(), d.minDurabilityFactor(), d.itemMultiplier());
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aMissingBalanceFileKeepsTheLastGoodNumbersButContentCanStillBeRemoved(GameTestHelper helper) {
        try {
            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> good = shipped(helper);
            edit(good, ModDatapackRegistries.TRADE, json -> json.addProperty("sell_share", 0.2));
            reload(helper, good);

            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> missing = shipped(helper);
            missing.get(ModDatapackRegistries.TRADE).remove(BalanceData.ID);
            missing.get(ModDatapackRegistries.STORAGE).remove(BalanceData.ID);
            ResourceLocation warCry = Mitofus.id("war_cry");
            helper.assertTrue(missing.get(ModDatapackRegistries.SKILL).remove(warCry) != null, "the shipped skill is there to remove");
            reload(helper, missing);
            helper.assertTrue(TradeBalance.current().sellShare() == 0.2, "a reload without the trade file keeps the last good numbers");
            helper.assertTrue(StorageBalance.current().equals(StorageBalance.DEFAULT), "and one that never had a good reload keeps the shipped ones");
            helper.assertTrue(!DefinitionOverlay.of(false, ModDatapackRegistries.SKILL).orElseThrow().containsKey(warCry),
                    "a skill that was removed is really gone");
            helper.succeed();
        } finally {
            DefinitionOverlay.clearServer();
            DefinitionOverlay.clearClient();
        }
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aSalePriceSeenBeforeAReloadIsStaleAndChangesNothing(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.getInventory().clearContent();
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.set(ModDataComponents.ITEM_RATING, ItemRating.RARE);
        player.getInventory().setItem(0, sword.copy());
        TestSupport.setIron(player, 0L);
        try {
            long seen = TradeGoods.salePrices(List.of(sword), TradeService.saturation(player), 7L, TradeBalance.current())[0];
            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = shipped(helper);
            edit(files, ModDatapackRegistries.TRADE, json -> json.addProperty("sell_share", 0.2));
            reload(helper, files);

            TradeService.Outcome stale = TradeService.sell(player, 0, 7L, new TradeService.Expected(sword.copy(), seen));
            helper.assertTrue(stale.result() == TradeService.Result.STALE, "the price of before the reload is refused: " + stale.result());
            helper.assertTrue(ItemStack.matches(player.getInventory().getItem(0), sword) && Wallet.purse(player).iron() == 0L, "the piece stays and nothing is paid");
            long now = TradeGoods.salePrices(List.of(sword), TradeService.saturation(player), 7L, TradeBalance.current())[0];
            helper.assertTrue(now < seen, "the new share lowered the price");
            helper.assertTrue(TradeService.sell(player, 0, 7L, new TradeService.Expected(sword.copy(), now)).result() == TradeService.Result.SOLD,
                    "the price of now is accepted");
            helper.succeed();
        } finally {
            DefinitionOverlay.clearServer();
            DefinitionOverlay.clearClient();
        }
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aStoragePriceSeenBeforeAReloadIsRefusedWithoutCharging(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        StorekeeperNpc keeper = helper.spawn(ModEntities.STOREKEEPER.get(), 1, 1, 1);
        player.moveTo(keeper.getX(), keeper.getY(), keeper.getZ());
        player.setData(ModAttachments.STORAGE.get(), new Storage(2, 123456, new CompoundTag()));
        TestSupport.setIron(player, 1_000L);
        try {
            long seen = StorageRules.nextRowCost(2);
            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = shipped(helper);
            edit(files, ModDatapackRegistries.STORAGE, json -> json.addProperty("row3_iron", 77));
            reload(helper, files);

            helper.assertFalse(StorageService.expand(player, keeper, 2, seen), "the row at the price of before the reload is refused");
            helper.assertTrue(StorageService.of(player).rows() == 2 && Wallet.purse(player).iron() == 1_000L, "no row and no charge");
            helper.assertTrue(StorageService.expand(player, keeper, 2, 77L) && Wallet.purse(player).iron() == 1_000L - 77L, "the new price is charged once");

            player.setData(ModAttachments.STORAGE.get(), Storage.NONE);
            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> dearer = shipped(helper);
            edit(dearer, ModDatapackRegistries.STORAGE, json -> json.addProperty("open_iron", 99));
            reload(helper, dearer);
            long before = Wallet.purse(player).iron();
            helper.assertFalse(StorageService.open(player, keeper, StorageBalance.DEFAULT.openIron()), "opening at the old price is refused");
            helper.assertTrue(!StorageService.of(player).opened() && Wallet.purse(player).iron() == before, "nothing opened, nothing charged");
            helper.succeed();
        } finally {
            DefinitionOverlay.clearServer();
            DefinitionOverlay.clearClient();
        }
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aSmithPriceSeenBeforeAReloadIsStaleAndTheSpentStockStaysSpent(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        BlacksmithNpc smith = helper.spawn(ModEntities.BLACKSMITH.get(), 1, 1, 1);
        player.getInventory().clearContent();
        int oldPrice = SmithShopBalance.DEFAULT.stonePrice();
        TestSupport.setIron(player, 100_000L);
        smith.startTrading(player);
        try {
            MerchantOffer stone = smith.getOffers().stream().filter(o -> o.getResult().is(ModItems.ENHANCEMENT_STONE.get())).findFirst().orElseThrow();
            int index = smith.getOffers().indexOf(stone);
            helper.assertTrue(SmithShop.buy(player, smith, index, stone.getResult().copy(), oldPrice, 0) == SmithShop.Result.OK, "one stone bought before the reload");
            long iron = Wallet.purse(player).iron();

            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = shipped(helper);
            edit(files, ModDatapackRegistries.SMITH_SHOP, json -> json.addProperty("stone_price", oldPrice + 10));
            reload(helper, files);

            helper.assertTrue(SmithShop.buy(player, smith, index, stone.getResult().copy(), oldPrice, 0) == SmithShop.Result.STALE,
                    "the old price is stale although the smith still holds the old offer");
            helper.assertTrue(Wallet.purse(player).iron() == iron && player.getInventory().countItem(ModItems.ENHANCEMENT_STONE.get()) == 1, "nothing was charged or given");
            MerchantOffer now = smith.getOffers().get(index);
            helper.assertTrue(now.getItemCostA().count() == oldPrice + 10 && now.getUses() == 1, "the offer follows the catalogue and keeps the stone already bought");
            helper.assertTrue(SmithShop.buy(player, smith, index, now.getResult().copy(), oldPrice + 10, 0) == SmithShop.Result.OK, "the new price is accepted");
            helper.succeed();
        } finally {
            DefinitionOverlay.clearServer();
            DefinitionOverlay.clearClient();
        }
    }
}
