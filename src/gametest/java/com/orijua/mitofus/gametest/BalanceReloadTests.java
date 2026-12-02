package com.orijua.mitofus.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.BalanceData;
import com.orijua.mitofus.core.config.CoachBalance;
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

    private static Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> shipped(GameTestHelper helper) {
        Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = new HashMap<>();
        ReloadableDefinitions.read(helper.getLevel().getServer().getResourceManager()).forEach((key, map) -> files.put(key, new HashMap<>(map)));
        return files;
    }

    /** Edits the one file of a registry, as a datapack on top of the mod would. */
    private static void edit(Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files, ResourceKey<?> registry, Consumer<JsonObject> change) {
        JsonObject json = files.get(registry).get(BalanceData.ID).deepCopy().getAsJsonObject();
        change.accept(json);
        files.get(registry).put(BalanceData.ID, json);
    }

    private static void reload(GameTestHelper helper, Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files) {
        ReloadableDefinitions.apply(files, helper.getLevel().registryAccess());
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theShippedFilesAreInForceBeforeAnyReload(GameTestHelper helper) {
        helper.assertTrue(TradeBalance.current().equals(TradeBalance.DEFAULT), "trade");
        helper.assertTrue(OfferBalance.current().equals(OfferBalance.DEFAULT), "offer");
        helper.assertTrue(StorageBalance.current().equals(StorageBalance.DEFAULT), "storage");
        helper.assertTrue(SmithShopBalance.current().equals(SmithShopBalance.DEFAULT), "smith shop");
        helper.assertTrue(CoachBalance.current().equals(CoachBalance.DEFAULT), "coach");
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
    private static Object serverEntry(ResourceKey<?> registry) {
        return DefinitionOverlay.of(false, (ResourceKey<net.minecraft.core.Registry<Object>>) registry).orElseThrow().get(BalanceData.ID);
    }

    @SuppressWarnings("unchecked")
    private static Object clientEntry(ResourceKey<?> registry) {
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
}
