package com.orijua.mitofus.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.BalanceData;
import com.orijua.mitofus.core.registry.DefinitionOverlay;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.core.registry.ReloadableDefinitions;
import com.orijua.mitofus.feature.economy.Purse;
import com.orijua.mitofus.feature.progression.PlayerProfessions;
import com.orijua.mitofus.feature.progression.ProfessionService;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** The mountain thyme infusion: what makes it, what a drink gives and gives back, and when it is refused. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class HerbInfusionTests {
    private static final int DURATION = 600;

    private HerbInfusionTests() {
    }

    private static Item infusion() {
        return ModItems.MOUNTAIN_THYME_INFUSION.get();
    }

    private static ItemStack leaf() {
        return new ItemStack(ModItems.MOUNTAIN_THYME_LEAVES.get());
    }

    private static ItemStack water() {
        return PotionContents.createItemStack(Items.POTION, Potions.WATER);
    }

    private static ServerPlayer player(GameTestHelper helper, GameType mode) {
        ServerPlayer player = TestSupport.realPlayer(helper.getLevel(), mode);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(infusion()));
        return player;
    }

    private static CraftingMenu table(ServerPlayer player, ItemStack... parts) {
        CraftingMenu table = new CraftingMenu(1, player.getInventory(), ContainerLevelAccess.create(player.level(), player.blockPosition()));
        for (int i = 0; i < parts.length; i++) {
            table.getSlot(1 + i).set(parts[i]);
        }
        return table;
    }

    /** Right-clicks with the item in the main hand, as the game does. */
    private static boolean startDrinking(ServerPlayer player) {
        player.gameMode.useItem(player, player.level(), player.getMainHandItem(), InteractionHand.MAIN_HAND);
        return player.isUsingItem();
    }

    /** Holds the button for {@code ticks}. */
    private static void hold(ServerPlayer player, int ticks) {
        TestSupport.tickMany(player, ticks, ServerPlayer::doTick);
    }

    private static int count(ServerPlayer player, Item item) {
        return player.getInventory().countItem(item);
    }

    private static MobEffectInstance nightVision(ServerPlayer player) {
        return player.getEffect(MobEffects.NIGHT_VISION);
    }

    /** One drink up to its last moment, without the ticks around it, so that the duration is exact. */
    private static void drink(ServerPlayer player) {
        player.setItemInHand(InteractionHand.MAIN_HAND, player.getMainHandItem().finishUsingItem(player.level(), player));
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void oneLeafAndOneWaterBottleMakeOne(GameTestHelper helper) {
        for (boolean leafFirst : new boolean[]{true, false}) {
            ServerPlayer player = TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
            CraftingMenu table = leafFirst ? table(player, leaf(), water()) : table(player, water(), leaf());
            table.clicked(0, 0, ClickType.PICKUP, player);
            helper.assertTrue(table.getCarried().is(infusion()) && table.getCarried().getCount() == 1, "one infusion");
            helper.assertTrue(table.slots.subList(1, 10).stream().noneMatch(slot -> slot.hasItem()), "both are used up and no bottle is left");
            helper.assertValueEqual(count(player, Items.GLASS_BOTTLE), 0, "nor given");
            helper.assertTrue(ProfessionService.get(player).equals(PlayerProfessions.EMPTY), "making it gives no XP");
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void noOtherBottleWillDo(GameTestHelper helper) {
        ServerPlayer player = TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
        for (Holder<Potion> potion : BuiltInRegistries.POTION.holders().toList()) {
            if (!potion.is(Potions.WATER)) {
                assertRefused(helper, player, PotionContents.createItemStack(Items.POTION, potion));
            }
        }
        ItemStack doctored = new ItemStack(Items.POTION);
        doctored.set(DataComponents.POTION_CONTENTS, new PotionContents(Optional.of(Potions.WATER), Optional.empty(),
                List.of(new MobEffectInstance(MobEffects.REGENERATION, 100))));
        for (ItemStack bottle : List.of(doctored, new ItemStack(Items.POTION), new ItemStack(Items.GLASS_BOTTLE), new ItemStack(Items.HONEY_BOTTLE),
                PotionContents.createItemStack(Items.SPLASH_POTION, Potions.WATER), PotionContents.createItemStack(Items.LINGERING_POTION, Potions.WATER),
                new ItemStack(Items.WATER_BUCKET))) {
            assertRefused(helper, player, bottle);
        }
        helper.assertTrue(table(player, leaf(), leaf(), water()).getSlot(0).getItem().isEmpty(), "two leaves make nothing");
        helper.assertTrue(table(player, water()).getSlot(0).getItem().isEmpty(), "nor does water alone");
        helper.succeed();
    }

    private static void assertRefused(GameTestHelper helper, ServerPlayer player, ItemStack bottle) {
        CraftingMenu table = table(player, leaf(), bottle);
        table.clicked(0, 0, ClickType.PICKUP, player);
        helper.assertTrue(table.getCarried().isEmpty() && table.getSlot(1).hasItem() && table.getSlot(2).hasItem(), "makes nothing and uses up nothing: " + bottle);
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aDrinkAtFullHungerGivesNightVisionAndTheBottle(GameTestHelper helper) {
        ServerPlayer player = player(helper, GameType.SURVIVAL);
        player.setHealth(10);
        player.getFoodData().setSaturation(0);
        helper.assertFalse(player.getFoodData().needsFood(), "full hunger");
        float health = player.getHealth();
        Purse coins = player.getData(ModAttachments.PURSE);
        int xp = player.totalExperience;
        helper.assertTrue(startDrinking(player), "it can be drunk");
        helper.assertTrue(nightVision(player) == null && count(player, infusion()) == 1, "nothing happens before the end");

        drink(player);
        MobEffectInstance effect = nightVision(player);
        helper.assertTrue(effect != null && effect.getDuration() == DURATION && effect.getAmplifier() == 0, "Night Vision I for 600 ticks: " + effect);
        helper.assertValueEqual(player.getActiveEffects().size(), 1, "and no other effect");
        helper.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE) && count(player, Items.GLASS_BOTTLE) == 1 && count(player, infusion()) == 0,
                "one infusion becomes one bottle");
        helper.assertTrue(player.getHealth() == health && player.getFoodData().getFoodLevel() == 20 && player.getFoodData().getSaturationLevel() == 0,
                "no healing and no food");
        helper.assertTrue(player.totalExperience == xp && player.getData(ModAttachments.PURSE).equals(coins)
                && ProfessionService.get(player).equals(PlayerProfessions.EMPTY), "no XP and no coins");
        helper.assertTrue(new ItemStack(infusion()).get(DataComponents.FOOD) == null, "it is no food");
        helper.succeed();
    }

    /** The whole drink as the game runs it, and one that is let go before the end. */
    @GameTest(template = TestSupport.EMPTY)
    public static void onlyAFinishedDrinkCounts(GameTestHelper helper) {
        ServerPlayer player = player(helper, GameType.SURVIVAL);
        helper.assertTrue(startDrinking(player), "starts");
        hold(player, 20);
        player.releaseUsingItem();
        hold(player, 20);
        helper.assertTrue(nightVision(player) == null && count(player, infusion()) == 1 && count(player, Items.GLASS_BOTTLE) == 0, "let go: nothing happened");

        helper.assertTrue(startDrinking(player), "starts again");
        hold(player, 40);
        helper.assertTrue(nightVision(player) != null && nightVision(player).getDuration() > DURATION - 40, "finished: Night Vision");
        helper.assertTrue(count(player, infusion()) == 0 && count(player, Items.GLASS_BOTTLE) == 1, "for one infusion, with its bottle back");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aFullInventoryKeepsTheBottle(GameTestHelper helper) {
        ServerPlayer player = player(helper, GameType.SURVIVAL);
        for (int i = 0; i < player.getInventory().items.size(); i++) {
            if (player.getInventory().getItem(i).isEmpty()) {
                player.getInventory().setItem(i, new ItemStack(Items.DIRT, 64));
            }
        }
        drink(player);
        helper.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE), "the bottle takes the place of the drink");
        helper.assertValueEqual(count(player, Items.DIRT), 35 * 64, "and nothing else is lost");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void whoeverSeesInTheDarkCannotDrinkIt(GameTestHelper helper) {
        ServerPlayer player = player(helper, GameType.SURVIVAL);
        for (int duration : new int[]{40, DURATION, 9600, MobEffectInstance.INFINITE_DURATION}) {
            player.removeAllEffects();
            MobEffectInstance other = new MobEffectInstance(MobEffects.NIGHT_VISION, duration);
            player.addEffect(other);
            helper.assertFalse(startDrinking(player), "refused before drinking");
            assertUntouched(helper, player, duration);

            player.removeAllEffects();
            helper.assertTrue(startDrinking(player), "allowed without it");
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, duration));
            drink(player);
            player.stopUsingItem();
            assertUntouched(helper, player, duration);
        }

        player.removeAllEffects();
        drink(player);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(infusion()));
        helper.assertFalse(startDrinking(player), "a second one does not add up");
        player.removeEffect(MobEffects.NIGHT_VISION);
        helper.assertTrue(startDrinking(player), "but it can be drunk once the first is over");
        helper.succeed();
    }

    private static void assertUntouched(GameTestHelper helper, ServerPlayer player, int duration) {
        helper.assertValueEqual(nightVision(player).getDuration(), duration, "the effect they had");
        helper.assertTrue(count(player, infusion()) == 1 && count(player, Items.GLASS_BOTTLE) == 0, "nothing is used up or given back");
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void creativeMakesNoBottles(GameTestHelper helper) {
        ServerPlayer player = player(helper, GameType.CREATIVE);
        drink(player);
        helper.assertTrue(nightVision(player) != null, "it works in Creative");
        helper.assertTrue(player.getMainHandItem().is(infusion()) && count(player, infusion()) == 1 && count(player, Items.GLASS_BOTTLE) == 0,
                "and uses up and gives back nothing");
        helper.succeed();
    }

    /** The effect is the game's own, so it is saved with the player; a drink half finished is simply not drunk. */
    @GameTest(template = TestSupport.EMPTY)
    public static void itStaysAfterJoiningAgain(GameTestHelper helper) {
        ServerPlayer player = player(helper, GameType.SURVIVAL);
        drink(player);
        player.getInventory().add(new ItemStack(infusion()));
        ServerPlayer rejoined = TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
        rejoined.load(player.saveWithoutId(new CompoundTag()));
        helper.assertValueEqual(nightVision(rejoined).getDuration(), DURATION, "the time left");
        helper.assertTrue(count(rejoined, infusion()) == 1 && count(rejoined, Items.GLASS_BOTTLE) == 1, "and the items");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void vanillaPotionsStayAsTheyAre(GameTestHelper helper) {
        ServerPlayer player = player(helper, GameType.SURVIVAL);
        drink(player);
        player.setItemInHand(InteractionHand.MAIN_HAND, PotionContents.createItemStack(Items.POTION, Potions.NIGHT_VISION));
        helper.assertTrue(startDrinking(player), "a potion can still be drunk on top");
        drink(player);
        helper.assertValueEqual(nightVision(player).getDuration(), 3600, "and lasts its three minutes");
        helper.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE), "with its bottle back");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aDatapackChangesTheDuration(GameTestHelper helper) {
        try {
            Map<ResourceKey<?>, Map<ResourceLocation, JsonElement>> files = new HashMap<>();
            ReloadableDefinitions.read(helper.getLevel().getServer().getResourceManager()).forEach((key, map) -> files.put(key, new HashMap<>(map)));
            JsonObject farming = files.get(ModDatapackRegistries.FARMING).get(BalanceData.ID).getAsJsonObject();
            farming.getAsJsonObject("mountain_thyme_infusion").addProperty("night_vision_seconds", 45);
            ReloadableDefinitions.apply(files, helper.getLevel().registryAccess());
            ServerPlayer player = player(helper, GameType.SURVIVAL);
            drink(player);
            helper.assertValueEqual(nightVision(player).getDuration(), 900, "45 seconds");
        } finally {
            DefinitionOverlay.clearServer();
        }
        helper.succeed();
    }
}
