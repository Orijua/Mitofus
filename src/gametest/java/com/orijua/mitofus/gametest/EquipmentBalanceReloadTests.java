package com.orijua.mitofus.gametest;

import com.google.gson.JsonElement;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.AppraisalBalance;
import com.orijua.mitofus.core.config.BalanceData;
import com.orijua.mitofus.core.config.EnhanceBalance;
import com.orijua.mitofus.core.config.EquipLevelBalance;
import com.orijua.mitofus.core.config.BowRarityBalance;
import com.orijua.mitofus.core.config.SwordRarityBalance;
import com.orijua.mitofus.core.config.RarityBalance;
import com.orijua.mitofus.core.config.TradeBalance;
import com.orijua.mitofus.core.registry.DefinitionOverlay;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.core.registry.ReloadableDefinitions;
import com.orijua.mitofus.feature.economy.TradeGoods;
import com.orijua.mitofus.feature.economy.TradeRules;
import com.orijua.mitofus.feature.economy.TradeService;
import com.orijua.mitofus.feature.economy.Wallet;
import com.orijua.mitofus.feature.equipment.EquipLevels;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.equipment.RarityPity;
import com.orijua.mitofus.feature.smelting.SmelterRules;
import com.orijua.mitofus.feature.smithing.ForgingRules;
import com.orijua.mitofus.feature.smithing.SmithingAnvilMenu;
import net.minecraft.core.RegistryAccess;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;

import static com.orijua.mitofus.gametest.BalanceReloadTests.clientEntry;
import static com.orijua.mitofus.gametest.BalanceReloadTests.edit;
import static com.orijua.mitofus.gametest.BalanceReloadTests.reload;
import static com.orijua.mitofus.gametest.BalanceReloadTests.serverEntry;
import static com.orijua.mitofus.gametest.BalanceReloadTests.shipped;

/**
 * The equipment numbers (enhancement, rarity, equipment level, appraisal, forging, smelting) after a {@code /reload}: both sides read the new ones,
 * a broken or missing file keeps the last good ones, and what a player already has (an anvil open, pity, worn or appraised
 * pieces) is never changed behind their back.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class EquipmentBalanceReloadTests {
    private static final List<ResourceKey<?>> EQUIPMENT = List.of(ModDatapackRegistries.ENHANCEMENT, ModDatapackRegistries.RARITY,
            ModDatapackRegistries.EQUIP_LEVEL, ModDatapackRegistries.APPRAISAL, ModDatapackRegistries.BOW_RARITY,
            ModDatapackRegistries.SWORD_RARITY, ModDatapackRegistries.FORGING, ModDatapackRegistries.SMELTING);

    private EquipmentBalanceReloadTests() {
    }

    private static Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> changed(GameTestHelper helper) {
        Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = shipped(helper);
        edit(files, ModDatapackRegistries.ENHANCEMENT, json -> json.addProperty("base_chance", 0.8));
        edit(files, ModDatapackRegistries.RARITY, json -> {
            json.addProperty("pity_start", 10);
            json.getAsJsonObject("attack_bonus").addProperty("mythic", 9.0);
            json.getAsJsonObject("option_count").addProperty("exceptional", 1);
            json.getAsJsonObject("hammer_bonus").addProperty("mythic", 30.0);
        });
        edit(files, ModDatapackRegistries.EQUIP_LEVEL, json -> json.getAsJsonObject("material_level").addProperty("iron", 7));
        edit(files, ModDatapackRegistries.APPRAISAL, json -> json.addProperty("min_data", 4));
        edit(files, ModDatapackRegistries.BOW_RARITY, json -> json.getAsJsonObject("arrow_damage").addProperty("rare", 1.5));
        edit(files, ModDatapackRegistries.SWORD_RARITY, json -> json.getAsJsonObject("attack_bonus").addProperty("rare", 1.25));
        edit(files, ModDatapackRegistries.FORGING, json -> {
            json.getAsJsonObject("manual").addProperty("skill_swing", 60.0);
            json.getAsJsonObject("great_success").addProperty("base", 0.05);
        });
        edit(files, ModDatapackRegistries.SMELTING, json -> {
            json.getAsJsonObject("heat").addProperty("heat_per_tick", 9);
            json.getAsJsonObject("manual").addProperty("max_slag_chance", 0.2);
        });
        return files;
    }

    private static void assertChanged(GameTestHelper helper, String when) {
        helper.assertTrue(EnhanceBalance.current().baseChance() == 0.8, "enhancement " + when);
        helper.assertTrue(RarityBalance.current().pityStart() == 10, "rarity " + when);
        helper.assertTrue(com.orijua.mitofus.feature.equipment.ItemRating.MYTHIC.attackDamageBonus() == 9.0, "the attack bonus is data " + when);
        helper.assertTrue(com.orijua.mitofus.feature.equipment.EquipmentRules.optionCount(com.orijua.mitofus.feature.equipment.ItemRating.EXCEPTIONAL) == 1,
                "the option count is data " + when);
        helper.assertTrue(com.orijua.mitofus.feature.smithing.HammerRules.ratingBonus(com.orijua.mitofus.feature.equipment.ItemRating.MYTHIC) == 30.0,
                "the hammer bonus is data " + when);
        helper.assertTrue(EquipLevelBalance.current().materialLevel().get("iron") == 7, "equip level " + when);
        helper.assertTrue(AppraisalBalance.current().minData() == 4, "appraisal " + when);
        helper.assertTrue(BowRarityBalance.current().arrowDamage().get(com.orijua.mitofus.feature.equipment.ItemRating.RARE) == 1.5, "bow rarity " + when);
        helper.assertTrue(SwordRarityBalance.current().attackBonus().get(com.orijua.mitofus.feature.equipment.ItemRating.RARE) == 1.25, "sword rarity " + when);
        helper.assertTrue(ForgingRules.manualSkillBonus(1) == 60.0 && ForgingRules.greatSuccessChance(0, 0, -1) == 0.05, "forging " + when);
        helper.assertTrue(SmelterRules.nextTemperature(20, 1000, true) == 29 && SmelterRules.slagChance(0) == 0.2, "smelting " + when);
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aReloadChangesTheEquipmentNumbersAndTheClientReceivesThem(GameTestHelper helper) {
        try {
            reload(helper, changed(helper));
            assertChanged(helper, "changed");
            helper.assertTrue(EnhanceBalance.current().chanceFactors().equals(EnhanceBalance.DEFAULT.chanceFactors()), "what was not edited stays");

            RegistryAccess access = helper.getLevel().registryAccess();
            CompoundTag sent = ReloadableDefinitions.encode(RegistryOps.create(NbtOps.INSTANCE, access));
            ReloadableDefinitions.receive(sent, access);
            for (ResourceKey<?> registry : EQUIPMENT) {
                helper.assertTrue(clientEntry(registry).equals(serverEntry(registry)), registry.location().getPath() + ": the client holds what the server uses");
            }
            helper.succeed();
        } finally {
            DefinitionOverlay.clearServer();
            DefinitionOverlay.clearClient();
        }
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aBrokenOrMissingEquipmentFileKeepsTheLastGoodNumbers(GameTestHelper helper) {
        try {
            reload(helper, changed(helper));

            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> bad = shipped(helper);
            edit(bad, ModDatapackRegistries.ENHANCEMENT, json -> json.getAsJsonObject("chance_factors").remove("rare"));
            edit(bad, ModDatapackRegistries.RARITY, json -> json.addProperty("pity_start", 2.5));
            edit(bad, ModDatapackRegistries.BOW_RARITY, json -> json.getAsJsonObject("option_count").remove("mythic"));
            edit(bad, ModDatapackRegistries.SWORD_RARITY, json -> json.getAsJsonObject("option_count").remove("mythic"));
            edit(bad, ModDatapackRegistries.FORGING, json -> json.getAsJsonObject("manual").addProperty("extra_option_from", 1.0));
            edit(bad, ModDatapackRegistries.SMELTING, json -> json.getAsJsonObject("heat").addProperty("cool_per_tick", 0));
            edit(bad, ModDatapackRegistries.EQUIP_LEVEL, json -> json.getAsJsonObject("item_level").addProperty("Not An Id", 3));
            edit(bad, ModDatapackRegistries.APPRAISAL, json -> {
                json.addProperty("min_data", 9);
                json.addProperty("max_data", 3);
            });
            reload(helper, bad);
            assertChanged(helper, "kept after a broken file");

            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> missing = shipped(helper);
            EQUIPMENT.forEach(registry -> missing.get(registry).remove(BalanceData.ID));
            reload(helper, missing);
            assertChanged(helper, "kept after a missing file");
            helper.succeed();
        } finally {
            DefinitionOverlay.clearServer();
            DefinitionOverlay.clearClient();
        }
    }

    /** The anvil showed the old chance and losses: the first click after the reload uses nothing up; the next one plays by the new numbers. */
    @GameTest(template = TestSupport.EMPTY)
    public static void anAnvilOpenAcrossAReloadRefusesOnceAndSpendsNothing(GameTestHelper helper) {
        try {
            ServerPlayer player = TestSupport.fakePlayer(helper);
            ItemStack sword = new ItemStack(Items.IRON_SWORD);
            sword.set(ModDataComponents.ENHANCEMENT, 5);
            SmithingAnvilMenu menu = EnhanceFailureTests.anvil(helper, player, sword, new ItemStack(ModItems.ENHANCEMENT_STONE.get(), 1));

            // A tiny chance (not 0: that would be "no chance") so the attempt after the refusal always fails.
            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = shipped(helper);
            edit(files, ModDatapackRegistries.ENHANCEMENT, json -> {
                json.addProperty("base_chance", 1e-12);
                json.addProperty("min_chance", 1e-12);
                json.addProperty("normal_stone_fail_loss", 1);
            });
            reload(helper, files);

            helper.assertFalse(menu.clickMenuButton(player, SmithingAnvilMenu.ENHANCE_BUTTON), "the click with the old numbers is refused");
            helper.assertTrue(menu.getSlot(SmithingAnvilMenu.BOTTOM_SLOT).getItem().getCount() == 1, "the stone is kept");
            helper.assertTrue(menu.getSlot(SmithingAnvilMenu.TOP_SLOT).getItem().getOrDefault(ModDataComponents.ENHANCEMENT, 0) == 5, "the level is kept");

            helper.assertTrue(menu.clickMenuButton(player, SmithingAnvilMenu.ENHANCE_BUTTON), "the next click enhances (and fails)");
            helper.assertTrue(menu.getSlot(SmithingAnvilMenu.TOP_SLOT).getItem().getOrDefault(ModDataComponents.ENHANCEMENT, 0) == 4,
                    "with the new loss of one level");
            helper.assertTrue(menu.getSlot(SmithingAnvilMenu.BOTTOM_SLOT).getItem().isEmpty(), "and the stone is spent");
            helper.succeed();
        } finally {
            DefinitionOverlay.clearServer();
            DefinitionOverlay.clearClient();
        }
    }

    /** Pity counts, appraised data and enhancement levels live on the player and the item: a reload only changes how they are read. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aReloadKeepsPityAndPiecesAndRequirementsFollowTheNewNumbers(GameTestHelper helper) {
        try {
            ServerPlayer player = TestSupport.fakePlayer(helper);
            RarityPity pity = new RarityPity(12, 3);
            player.setData(ModAttachments.RARITY_PITY.get(), pity);
            ItemStack worn = new ItemStack(Items.IRON_CHESTPLATE);
            worn.set(ModDataComponents.ITEM_RATING, ItemRating.RARE);
            worn.set(ModDataComponents.ENHANCEMENT, 3);
            ItemStack before = worn.copy();
            int requiredBefore = EquipLevels.requirements(worn).orElseThrow().level();

            reload(helper, changed(helper));

            helper.assertTrue(player.getData(ModAttachments.RARITY_PITY.get()).equals(pity), "the pity counts are kept");
            helper.assertTrue(RarityPity.bonus(RarityBalance.current(), pity.forge()) > 0, "and read with the new start (10)");
            helper.assertTrue(ItemStack.isSameItemSameComponents(before, worn), "the piece itself is not touched");
            int requiredAfter = EquipLevels.requirements(worn).orElseThrow().level();
            helper.assertTrue(requiredBefore == 5 + 2 && requiredAfter == 7 + 2,
                    "the level needed follows the new iron level: " + requiredBefore + " -> " + requiredAfter);
            helper.succeed();
        } finally {
            DefinitionOverlay.clearServer();
            DefinitionOverlay.clearClient();
        }
    }

    /**
     * The sale price of a piece also depends on its equipment level. A reload of equip_level alone changes it under an open trade
     * tab: the button's price no longer matches, so nothing is sent; the piece and the purse stay, and the new price is the one shown next.
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void aSalePriceShownBeforeAnEquipLevelReloadIsNotSent(GameTestHelper helper) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.getInventory().clearContent();
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.set(ModDataComponents.ITEM_RATING, ItemRating.RARE);
        player.getInventory().setItem(0, sword.copy());
        TestSupport.setIron(player, 0L);
        try {
            long shown = TradeGoods.salePrices(List.of(sword), TradeService.saturation(player), 7L, TradeBalance.current())[0];
            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = shipped(helper);
            edit(files, ModDatapackRegistries.EQUIP_LEVEL, json -> json.getAsJsonObject("material_level").addProperty("iron", 60));
            reload(helper, files);
            helper.assertTrue(TradeBalance.current().equals(TradeBalance.DEFAULT), "only the equipment levels changed");

            long now = TradeGoods.salePrices(List.of(sword), TradeService.saturation(player), 7L, TradeBalance.current())[0];
            helper.assertTrue(now != shown, "the new iron level changes the price: " + shown + " -> " + now);
            helper.assertFalse(TradeRules.sameAsShown(Map.of(0, shown), List.of(0), new long[]{now}), "the first click sends nothing");
            helper.assertTrue(ItemStack.matches(player.getInventory().getItem(0), sword) && Wallet.purse(player).iron() == 0L,
                    "the piece stays and nothing is paid");

            helper.assertTrue(TradeRules.sameAsShown(Map.of(0, now), List.of(0), new long[]{now}), "the refreshed tab shows the new price");
            helper.assertTrue(TradeService.sell(player, 0, 7L, new TradeService.Expected(sword.copy(), now)).result() == TradeService.Result.SOLD,
                    "and a click at that price sells");
            helper.assertTrue(Wallet.purse(player).iron() == now, "for exactly the price shown");
            helper.succeed();
        } finally {
            DefinitionOverlay.clearServer();
            DefinitionOverlay.clearClient();
        }
    }
}
