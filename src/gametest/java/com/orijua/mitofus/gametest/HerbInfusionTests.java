package com.orijua.mitofus.gametest;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.BalanceData;
import com.orijua.mitofus.core.registry.DefinitionOverlay;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.core.registry.ReloadableDefinitions;
import com.orijua.mitofus.feature.alchemy.InfusionCauldronBlock;
import com.orijua.mitofus.feature.economy.Purse;
import com.orijua.mitofus.feature.progression.PlayerProfessions;
import com.orijua.mitofus.feature.progression.ProfessionService;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LayeredCauldronBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** The mountain thyme infusion: how a cauldron makes it, what that pays, and what a drink gives and gives back. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class HerbInfusionTests {
    private static final int DURATION = 600;
    private static final int AT_ITS_POINT_XP = 20;
    private static final int BITTER_XP = 8;

    private HerbInfusionTests() {
    }

    private static Item infusion() {
        return ModItems.MOUNTAIN_THYME_INFUSION.get();
    }

    private static ItemStack leaves(int count) {
        return new ItemStack(ModItems.MOUNTAIN_THYME_LEAVES.get(), count);
    }

    private static ServerPlayer player(GameTestHelper helper, GameType mode) {
        ServerPlayer player = TestSupport.realPlayer(helper.getLevel(), mode);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(infusion()));
        return player;
    }

    private static BlockPos pot(GameTestHelper helper) {
        return helper.absolutePos(new BlockPos(1, 2, 1));
    }

    private static BlockState water(int level) {
        return Blocks.WATER_CAULDRON.defaultBlockState().setValue(LayeredCauldronBlock.LEVEL, level);
    }

    private static BlockState infusing(InfusionCauldronBlock.Stage stage, int level, boolean credited) {
        return ModBlocks.MOUNTAIN_THYME_CAULDRON.get().defaultBlockState().setValue(InfusionCauldronBlock.STAGE, stage)
                .setValue(InfusionCauldronBlock.LEVEL, level).setValue(InfusionCauldronBlock.CREDITED, credited);
    }

    private static void set(GameTestHelper helper, BlockState cauldron, BlockState below) {
        helper.getLevel().setBlockAndUpdate(pot(helper).below(), below);
        helper.getLevel().setBlockAndUpdate(pot(helper), Blocks.AIR.defaultBlockState());
        helper.getLevel().setBlockAndUpdate(pot(helper), cauldron);
    }

    private static BlockState now(GameTestHelper helper) {
        return helper.getLevel().getBlockState(pot(helper));
    }

    /** Right-clicks the cauldron with {@code held}, as a player does. */
    private static void click(GameTestHelper helper, ServerPlayer player, ItemStack held) {
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        player.gameMode.useItemOn(player, helper.getLevel(), held, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pot(helper)), Direction.NORTH, pot(helper), false));
    }

    private static int xp(ServerPlayer player) {
        return ProfessionService.get(player).xp(Mitofus.id("alchemist"));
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
    public static void aLeafNeedsWaterAndHeat(GameTestHelper helper) {
        BlockState campfire = Blocks.CAMPFIRE.defaultBlockState();
        List<BlockState> hot = List.of(campfire, Blocks.SOUL_CAMPFIRE.defaultBlockState(), Blocks.MAGMA_BLOCK.defaultBlockState(), Blocks.LAVA.defaultBlockState());
        for (BlockState below : hot) {
            for (int level = 1; level <= 3; level++) {
                set(helper, water(level), below);
                ServerPlayer player = TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
                click(helper, player, leaves(3));
                helper.assertTrue(now(helper) == infusing(InfusionCauldronBlock.Stage.STEEPING, level, false), "steeping over " + below + ": " + now(helper));
                helper.assertValueEqual(player.getMainHandItem().getCount(), 2, "one leaf for the whole cauldron");
                helper.assertValueEqual(xp(player), 0, "nothing is paid yet");
                click(helper, player, player.getMainHandItem());
                helper.assertValueEqual(player.getMainHandItem().getCount(), 2, "a second leaf is not used up");
            }
        }
        for (BlockState below : List.of(Blocks.STONE.defaultBlockState(), campfire.setValue(CampfireBlock.LIT, false))) {
            set(helper, water(3), below);
            ServerPlayer player = TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
            click(helper, player, leaves(3));
            helper.assertTrue(now(helper) == water(3) && player.getMainHandItem().getCount() == 3, "refused over " + below);
        }
        set(helper, Blocks.CAULDRON.defaultBlockState(), campfire);
        ServerPlayer player = TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
        click(helper, player, leaves(3));
        helper.assertTrue(now(helper).is(Blocks.CAULDRON) && player.getMainHandItem().getCount() == 3, "refused without water");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aBottleTakesNothingWhileItSteeps(GameTestHelper helper) {
        BlockState steeping = infusing(InfusionCauldronBlock.Stage.STEEPING, 2, false);
        set(helper, steeping, Blocks.CAMPFIRE.defaultBlockState());
        ServerPlayer player = TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
        click(helper, player, new ItemStack(Items.GLASS_BOTTLE, 2));
        helper.assertTrue(now(helper) == steeping && count(player, Items.GLASS_BOTTLE) == 2 && xp(player) == 0, "nothing happens");
        helper.succeed();
    }

    /** Three bottles out of one leaf, and one payment, whoever takes the rest. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theFirstBottleOfALeafIsPaidOnce(GameTestHelper helper) {
        for (InfusionCauldronBlock.Stage stage : List.of(InfusionCauldronBlock.Stage.READY, InfusionCauldronBlock.Stage.BITTER)) {
            boolean ready = stage == InfusionCauldronBlock.Stage.READY;
            Item made = ready ? infusion() : ModItems.BITTER_MOUNTAIN_THYME_INFUSION.get();
            set(helper, infusing(stage, 3, false), Blocks.CAMPFIRE.defaultBlockState());
            ServerPlayer player = TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
            click(helper, player, new ItemStack(Items.GLASS_BOTTLE, 2));
            helper.assertTrue(count(player, made) == 1 && count(player, Items.GLASS_BOTTLE) == 1, stage + ": one bottle, one infusion");
            helper.assertTrue(now(helper) == infusing(stage, 2, true), "a third less: " + now(helper));
            helper.assertValueEqual(xp(player), ready ? AT_ITS_POINT_XP : BITTER_XP, stage + ": XP");
            helper.assertValueEqual(ProfessionService.get(player).xp(Mitofus.id("farmer")), 0, "only for the alchemist");
            click(helper, player, new ItemStack(Items.GLASS_BOTTLE));
            helper.assertValueEqual(xp(player), ready ? AT_ITS_POINT_XP : BITTER_XP, "not again");

            ServerPlayer other = TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
            click(helper, other, new ItemStack(Items.GLASS_BOTTLE));
            helper.assertTrue(count(other, made) == 1 && xp(other) == 0, "nor to somebody else");
            helper.assertTrue(now(helper) == Blocks.CAULDRON.defaultBlockState(), "an empty cauldron is left");
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void creativeAndMachinesEarnNothing(GameTestHelper helper) {
        for (ServerPlayer player : List.of(TestSupport.realPlayer(helper.getLevel(), GameType.CREATIVE), TestSupport.fakePlayer(helper))) {
            set(helper, infusing(InfusionCauldronBlock.Stage.READY, 1, false), Blocks.CAMPFIRE.defaultBlockState());
            click(helper, player, new ItemStack(Items.GLASS_BOTTLE));
            helper.assertTrue(count(player, infusion()) == 1 && xp(player) == 0, "an infusion and no XP");
        }
        helper.succeed();
    }

    /** The real times: ten seconds to its point and ten more until it is bitter. Taking a bottle does not start them again. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 500)
    public static void itReachesItsPointAndThenTurnsBitter(GameTestHelper helper) {
        set(helper, water(3), Blocks.CAMPFIRE.defaultBlockState());
        ServerPlayer player = TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
        click(helper, player, leaves(1));
        helper.runAfterDelay(190, () -> assertStage(helper, InfusionCauldronBlock.Stage.STEEPING));
        helper.runAfterDelay(210, () -> assertStage(helper, InfusionCauldronBlock.Stage.READY));
        helper.runAfterDelay(300, () -> click(helper, player, new ItemStack(Items.GLASS_BOTTLE)));
        helper.runAfterDelay(390, () -> assertStage(helper, InfusionCauldronBlock.Stage.READY));
        helper.runAfterDelay(410, () -> {
            assertStage(helper, InfusionCauldronBlock.Stage.BITTER);
            helper.assertTrue(now(helper).getValue(InfusionCauldronBlock.CREDITED), "and stays paid");
            helper.succeed();
        });
    }

    private static void assertStage(GameTestHelper helper, InfusionCauldronBlock.Stage stage) {
        helper.assertTrue(now(helper).getOptionalValue(InfusionCauldronBlock.STAGE).filter(stage::equals).isPresent(), stage + " expected: " + now(helper));
    }

    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 500)
    public static void withoutHeatItWaits(GameTestHelper helper) {
        set(helper, infusing(InfusionCauldronBlock.Stage.STEEPING, 3, false), Blocks.STONE.defaultBlockState());
        helper.runAfterDelay(260, () -> {
            assertStage(helper, InfusionCauldronBlock.Stage.STEEPING);
            helper.getLevel().setBlockAndUpdate(pot(helper).below(), Blocks.CAMPFIRE.defaultBlockState());
        });
        helper.runAfterDelay(290, () -> {
            assertStage(helper, InfusionCauldronBlock.Stage.READY);
            helper.succeed();
        });
    }

    /** A cauldron emptied, or broken and placed again, gives the next leaf its whole time. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 500)
    public static void theNextLeafHasItsOwnTime(GameTestHelper helper) {
        set(helper, infusing(InfusionCauldronBlock.Stage.STEEPING, 3, false), Blocks.CAMPFIRE.defaultBlockState());
        helper.runAfterDelay(100, () -> set(helper, infusing(InfusionCauldronBlock.Stage.STEEPING, 3, false), Blocks.CAMPFIRE.defaultBlockState()));
        helper.runAfterDelay(280, () -> assertStage(helper, InfusionCauldronBlock.Stage.STEEPING));
        helper.runAfterDelay(310, () -> {
            assertStage(helper, InfusionCauldronBlock.Stage.READY);
            helper.succeed();
        });
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void itIsStillACauldron(GameTestHelper helper) {
        BlockState ready = infusing(InfusionCauldronBlock.Stage.READY, 2, false);
        set(helper, ready, Blocks.CAMPFIRE.defaultBlockState());
        helper.assertTrue(ready.is(BlockTags.CAULDRONS) && ready.getAnalogOutputSignal(helper.getLevel(), pot(helper)) == 2, "as a comparator sees it");
        List<ItemStack> drops = Block.getDrops(ready, helper.getLevel(), pot(helper), null, null, new ItemStack(Items.IRON_PICKAXE));
        helper.assertTrue(drops.size() == 1 && drops.getFirst().is(Items.CAULDRON), "it breaks as a cauldron: " + drops);
        ServerPlayer player = TestSupport.realPlayer(helper.getLevel(), GameType.SURVIVAL);
        click(helper, player, new ItemStack(Items.WATER_BUCKET));
        helper.assertTrue(now(helper) == water(3) && player.getMainHandItem().is(Items.BUCKET), "a bucket fills it with water");
        click(helper, player, new ItemStack(Items.GLASS_BOTTLE));
        helper.assertTrue(now(helper) == water(2) && player.getMainHandItem().is(Items.POTION), "and a bottle takes plain water, as always");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void noRecipeMakesIt(GameTestHelper helper) {
        HolderLookup.Provider registries = helper.getLevel().registryAccess();
        helper.assertTrue(helper.getLevel().getRecipeManager().getRecipes().stream().map(recipe -> recipe.value().getResultItem(registries))
                .noneMatch(made -> made.is(infusion()) || made.is(ModItems.BITTER_MOUNTAIN_THYME_INFUSION.get())), "only the cauldron does");
        helper.succeed();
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

    /** Like a potion: each one starts the time again and none is refused, but a longer effect is never cut short. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theyCanBeDrunkOneAfterAnother(GameTestHelper helper) {
        ServerPlayer player = player(helper, GameType.SURVIVAL);
        for (int before : new int[]{40, DURATION, 9600, MobEffectInstance.INFINITE_DURATION}) {
            player.removeAllEffects();
            player.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, before));
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(infusion()));
            helper.assertTrue(startDrinking(player), "not refused with " + before + " ticks left");
            drink(player);
            player.stopUsingItem();
            helper.assertValueEqual(nightVision(player).getDuration(), before == 40 ? DURATION : before, "the longer of the two");
            helper.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE), "and it is used up");
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aBitterOneLastsHalf(GameTestHelper helper) {
        ServerPlayer player = player(helper, GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.BITTER_MOUNTAIN_THYME_INFUSION.get()));
        helper.assertTrue(startDrinking(player), "it can be drunk");
        drink(player);
        helper.assertValueEqual(nightVision(player).getDuration(), DURATION / 2, "15 seconds");
        helper.assertTrue(player.getActiveEffects().size() == 1 && player.getMainHandItem().is(Items.GLASS_BOTTLE), "nothing bad, and the bottle back");
        helper.succeed();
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
