package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.core.registry.ModRecipes;
import com.orijua.mitofus.feature.progression.ProgressionRules;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.smelting.MeltingRecipe;
import com.orijua.mitofus.feature.smelting.SmelterBlock;
import com.orijua.mitofus.feature.quest.goal.GoalTracker;
import com.orijua.mitofus.feature.smelting.SmelterBlockEntity;
import com.orijua.mitofus.feature.smelting.SmelterMenu;
import com.orijua.mitofus.feature.smelting.SmelterRules;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;

/** The smelter, through its real block entity and menu. Its ticks are run by hand so heating takes no real time. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class SmelterTests {
    private static final BlockPos SMELTER = new BlockPos(1, 1, 1);

    private SmelterTests() {
    }

    private static SmelterBlockEntity placeSmelter(GameTestHelper helper) {
        helper.setBlock(SMELTER, ModBlocks.SMELTER.get());
        return helper.getBlockEntity(SMELTER);
    }

    private static SmelterMenu menu(GameTestHelper helper, ServerPlayer smith, SmelterBlockEntity smelter) {
        return new SmelterMenu(1, smith.getInventory(), smelter, ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(SMELTER)));
    }

    /** Runs the smelter's server tick {@code ticks} times right away, as the level would over that many ticks. */
    private static void tick(GameTestHelper helper, SmelterBlockEntity smelter, int ticks) {
        BlockPos pos = helper.absolutePos(SMELTER);
        for (int i = 0; i < ticks; i++) {
            SmelterBlockEntity.serverTick(helper.getLevel(), pos, helper.getLevel().getBlockState(pos), smelter);
        }
    }

    private static Optional<MeltingRecipe> melting(GameTestHelper helper, Item item) {
        return helper.getLevel().getRecipeManager().getRecipeFor(ModRecipes.MELTING.get(), new SingleRecipeInput(new ItemStack(item)),
                helper.getLevel()).map(holder -> holder.value());
    }

    private static boolean furnaceTakes(GameTestHelper helper, Item item) {
        return helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.SMELTING, new SingleRecipeInput(new ItemStack(item)),
                helper.getLevel()).isPresent();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void advancedMetalsOnlyMeltInTheSmelter(GameTestHelper helper) {
        helper.assertTrue(furnaceTakes(helper, Items.RAW_IRON) && furnaceTakes(helper, ModItems.RAW_WOLFRAM.get()), "iron and wolfram: furnace too");
        helper.assertFalse(furnaceTakes(helper, ModItems.RAW_MITHRIL.get()), "mithril: not in the furnace");
        helper.assertFalse(furnaceTakes(helper, ModItems.RAW_AZURITE.get()), "blue azurite: not in the furnace");
        int[] heats = {1150, 950, 1200, 1450};
        int[] levels = {0, 0, 3, 8};
        Item[] metals = {Items.RAW_IRON, ModItems.RAW_WOLFRAM.get(), ModItems.RAW_MITHRIL.get(), ModItems.RAW_AZURITE.get()};
        for (int i = 0; i < metals.length; i++) {
            MeltingRecipe recipe = melting(helper, metals[i]).orElse(null);
            helper.assertTrue(recipe != null, metals[i] + " melts in the smelter");
            helper.assertTrue(recipe.minTemperature() == heats[i] && recipe.smithingLevel() == levels[i],
                    metals[i] + " at " + recipe.minTemperature() + "° and smithing " + recipe.smithingLevel());
        }
        helper.assertTrue(melting(helper, ModItems.AZURITE_ORE.get()).isPresent(), "and the ore block itself");
        helper.succeed();
    }

    /** BUG-034: iron melts at 1150-1250 and wolfram at 950-1000; the other metals keep the default zone width. */
    @GameTest(template = TestSupport.EMPTY)
    public static void ironAndWolframMeltInTheirRanges(GameTestHelper helper) {
        MeltingRecipe iron = melting(helper, Items.RAW_IRON).orElseThrow();
        MeltingRecipe wolfram = melting(helper, ModItems.RAW_WOLFRAM.get()).orElseThrow();
        helper.assertTrue(iron.minTemperature() == 1150 && iron.maxTemperature() == 1250,
                "iron " + iron.minTemperature() + "-" + iron.maxTemperature());
        helper.assertTrue(wolfram.minTemperature() == 950 && wolfram.maxTemperature() == 1000,
                "wolfram " + wolfram.minTemperature() + "-" + wolfram.maxTemperature());
        for (Item item : new Item[]{ModItems.RAW_MITHRIL.get(), ModItems.RAW_AZURITE.get()}) {
            MeltingRecipe other = melting(helper, item).orElseThrow();
            helper.assertTrue(other.maxTemperature() == other.minTemperature() + SmelterRules.ZONE_WIDTH, item + " keeps the default zone");
        }
        helper.succeed();
    }

    /** BUG-034: coal reaches the iron's melting heat (progression intact), but mithril needs a coal block or better. */
    @GameTest(template = TestSupport.EMPTY)
    public static void coalMeltsIronButMithrilNeedsCoalBlocks(GameTestHelper helper) {
        int coal = SmelterBlockEntity.fuelHeat(new ItemStack(Items.COAL));
        int block = SmelterBlockEntity.fuelHeat(new ItemStack(Items.COAL_BLOCK));
        int iron = melting(helper, Items.RAW_IRON).orElseThrow().minTemperature();
        int mithril = melting(helper, ModItems.RAW_MITHRIL.get()).orElseThrow().minTemperature();
        helper.assertTrue(coal >= iron, "coal " + coal + " melts iron " + iron);
        helper.assertTrue(coal < mithril && block >= mithril, "coal " + coal + " < mithril " + mithril + " <= coal block " + block);
        helper.succeed();
    }

    /**
     * Melt lights the fire. Heating up burns fuel twice as fast; once hot, each piece burns out holding its heat and the
     * next goes in, but only with metal to melt: without metal the rest waits and the heat drops. Put out douses it.
     * Sticks: 100 ticks of fuel, 700° (too cold for iron, so the metal stays).
     */
    @GameTest(template = TestSupport.EMPTY)
    public static void fireBurnsPieceByPieceAndHeatingCostsDouble(GameTestHelper helper) {
        ServerPlayer smith = TestSupport.fakePlayer(helper);
        SmelterBlockEntity smelter = placeSmelter(helper);
        SmelterMenu menu = menu(helper, smith, smelter);
        smelter.items().setItem(SmelterBlockEntity.INPUT, new ItemStack(Items.RAW_IRON));
        smelter.items().setItem(SmelterBlockEntity.FUEL, new ItemStack(Items.STICK, 5));
        tick(helper, smelter, 50);
        helper.assertTrue(smelter.temperature() == SmelterRules.AMBIENT && fuel(smelter) == 5, "not lit: nothing burns");

        helper.assertTrue(menu.clickMenuButton(smith, SmelterMenu.AUTO_BUTTON) && smelter.fireOn(), "Melt lights the fire");
        tick(helper, smelter, 20);
        helper.assertTrue(helper.getBlockState(SMELTER).getValue(SmelterBlock.LIT) && fuel(smelter) == 4, "the first stick burns");
        tick(helper, smelter, 40);
        helper.assertTrue(fuel(smelter) == 3, "heating up: a 100-tick stick lasted only 50 ticks");
        tick(helper, smelter, 90);
        helper.assertTrue(smelter.temperature() == 700, "hot: the heat holds at the sticks' 700°: " + smelter.temperature());

        smelter.items().setItem(SmelterBlockEntity.INPUT, ItemStack.EMPTY);
        int waiting = fuel(smelter);
        tick(helper, smelter, 150);
        helper.assertTrue(fuel(smelter) == waiting, "no metal: the burning stick finished, the rest waits");
        helper.assertTrue(smelter.temperature() < 700, "and with nothing burning it cools: " + smelter.temperature());

        smelter.items().setItem(SmelterBlockEntity.INPUT, new ItemStack(Items.RAW_IRON));
        tick(helper, smelter, 1);
        helper.assertTrue(fuel(smelter) == waiting - 1, "metal again, still lit: it takes the next stick");
        helper.assertTrue(menu.clickMenuButton(smith, SmelterMenu.PUT_OUT_BUTTON), "put out");
        tick(helper, smelter, 1);
        helper.assertFalse(smelter.fireOn() || helper.getBlockState(SMELTER).getValue(SmelterBlock.LIT), "at once");
        helper.succeed();
    }

    private static int fuel(SmelterBlockEntity smelter) {
        return smelter.items().getItem(SmelterBlockEntity.FUEL).getCount();
    }

    /** Started by a smith, it waits for the heat, then melts piece after piece. */
    @GameTest(template = TestSupport.EMPTY)
    public static void automaticMeltingWaitsForHeatThenGivesIngots(GameTestHelper helper) {
        ServerPlayer smith = TestSupport.fakePlayer(helper);
        SmelterBlockEntity smelter = placeSmelter(helper);
        smelter.items().setItem(SmelterBlockEntity.INPUT, new ItemStack(Items.RAW_IRON, 2));
        smelter.items().setItem(SmelterBlockEntity.FUEL, new ItemStack(Items.COAL, 2));
        SmelterMenu menu = menu(helper, smith, smelter);
        helper.assertTrue(menu.clickMenuButton(smith, SmelterMenu.AUTO_BUTTON), "a novice can melt iron");
        tick(helper, smelter, 100);
        helper.assertTrue(smelter.items().getItem(SmelterBlockEntity.OUTPUT).isEmpty(), "still heating up: " + smelter.temperature() + "°");
        tick(helper, smelter, 600);
        ItemStack ingots = smelter.items().getItem(SmelterBlockEntity.OUTPUT);
        helper.assertTrue(ingots.is(Items.IRON_INGOT) && ingots.getCount() == 2, "both pieces melted, no extra for a novice: " + ingots);
        helper.assertFalse(smelter.melting(), "it stops when the metal runs out");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void blueAzuriteNeedsAdvancedSmithing(GameTestHelper helper) {
        ServerPlayer smith = TestSupport.fakePlayer(helper);
        SmelterBlockEntity smelter = placeSmelter(helper);
        smelter.items().setItem(SmelterBlockEntity.INPUT, new ItemStack(ModItems.RAW_AZURITE.get()));
        smelter.items().setItem(SmelterBlockEntity.FUEL, new ItemStack(Items.BLAZE_ROD));
        SmelterMenu menu = menu(helper, smith, smelter);
        helper.assertFalse(menu.clickMenuButton(smith, SmelterMenu.AUTO_BUTTON) || smelter.melting(), "a novice can't");
        ProgressionService.addSmithingXp(smith, ProgressionRules.smithingXpFor(7));
        helper.assertTrue(ProgressionService.effectiveSmithingLevel(smith) == 7, "level 7: " + ProgressionService.effectiveSmithingLevel(smith));
        helper.assertFalse(menu.clickMenuButton(smith, SmelterMenu.AUTO_BUTTON) || smelter.melting(), "level 7 is not enough");
        ProgressionService.addSmithingXp(smith, ProgressionRules.smithingXpFor(8) - ProgressionRules.smithingXpFor(7));
        helper.assertTrue(ProgressionService.effectiveSmithingLevel(smith) == 8, "level 8: " + ProgressionService.effectiveSmithingLevel(smith));
        helper.assertTrue(menu.clickMenuButton(smith, SmelterMenu.AUTO_BUTTON) && smelter.melting(), "a smith of level 8 can");
        helper.succeed();
    }

    /** The bellows need the melting heat exactly: 1149 degrees is not enough for iron, 1150 is. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theBellowsNeedTheExactMeltingHeat(GameTestHelper helper) {
        ServerPlayer smith = TestSupport.fakePlayer(helper);
        SmelterBlockEntity smelter = placeSmelter(helper);
        SmelterMenu menu = menu(helper, smith, smelter);
        smelter.items().setItem(SmelterBlockEntity.INPUT, new ItemStack(Items.RAW_IRON));
        smelter.items().setItem(SmelterBlockEntity.FUEL, new ItemStack(Items.COAL));
        setTemperature(helper, smelter, 1149);
        helper.assertTrue(smelter.temperature() == 1149, "set to 1149: " + smelter.temperature());
        helper.assertFalse(menu.clickMenuButton(smith, SmelterMenu.MANUAL_BUTTON), "1149: one degree short");
        setTemperature(helper, smelter, 1150);
        helper.assertTrue(smelter.temperature() == 1150, "set to 1150: " + smelter.temperature());
        helper.assertTrue(menu.clickMenuButton(smith, SmelterMenu.MANUAL_BUTTON), "1150: the bellows start");
        helper.succeed();
    }

    /** Heats a smelter with one raw iron until its melt is under way, and returns its saved data. */
    private static CompoundTag halfMelted(GameTestHelper helper, SmelterBlockEntity smelter) {
        ServerPlayer smith = TestSupport.fakePlayer(helper);
        smelter.items().setItem(SmelterBlockEntity.INPUT, new ItemStack(Items.RAW_IRON));
        smelter.items().setItem(SmelterBlockEntity.FUEL, new ItemStack(Items.COAL, 2));
        helper.assertTrue(menu(helper, smith, smelter).clickMenuButton(smith, SmelterMenu.AUTO_BUTTON), "melting starts");
        var registries = helper.getLevel().registryAccess();
        for (int i = 0; i < 2000 && smelter.saveWithoutMetadata(registries).getInt("progress") < 20; i++) {
            tick(helper, smelter, 1);
        }
        CompoundTag tag = smelter.saveWithoutMetadata(registries);
        helper.assertTrue(tag.getInt("progress") >= 20 && smelter.items().getItem(SmelterBlockEntity.OUTPUT).isEmpty(), "half melted: " + tag.getInt("progress"));
        return tag;
    }

    /** What a server restart does: the saved data goes into a brand new block entity placed in the same spot. */
    private static SmelterBlockEntity reload(GameTestHelper helper, CompoundTag tag) {
        BlockPos pos = helper.absolutePos(SMELTER);
        SmelterBlockEntity fresh = new SmelterBlockEntity(pos, helper.getLevel().getBlockState(pos));
        fresh.loadWithComponents(tag, helper.getLevel().registryAccess());
        helper.getLevel().setBlockEntity(fresh);
        return fresh;
    }

    /** F1: a reload mid-melt keeps the progress, and the melt then finishes with the same input, fuel and output as without it. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 3000)
    public static void aReloadKeepsTheHalfMeltedPiece(GameTestHelper helper) {
        CompoundTag tag = halfMelted(helper, placeSmelter(helper));
        int saved = tag.getInt("progress");
        helper.assertTrue(tag.contains("melting_recipe"), "the recipe is saved with the progress");
        SmelterBlockEntity smelter = reload(helper, tag);
        tick(helper, smelter, 1);
        int after = smelter.saveWithoutMetadata(helper.getLevel().registryAccess()).getInt("progress");
        helper.assertTrue(after == saved + 1, "the progress carries on: " + saved + " then " + after);
        tick(helper, smelter, 700);
        ItemStack ingot = smelter.items().getItem(SmelterBlockEntity.OUTPUT);
        helper.assertTrue(ingot.is(Items.IRON_INGOT) && ingot.getCount() == 1, "one ingot: " + ingot);
        helper.assertTrue(smelter.items().getItem(SmelterBlockEntity.INPUT).isEmpty(), "the metal was spent once");
        helper.assertTrue(smelter.items().getItem(SmelterBlockEntity.FUEL).getCount() == 1, "one coal burned, not two");
        helper.succeed();
    }

    /** F1: an old save has no recipe, and a changed or removed recipe no longer matches: the cycle restarts and nothing is lost. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 3000)
    public static void anUnknownRecipeRestartsTheCycleKeepingTheMaterials(GameTestHelper helper) {
        CompoundTag tag = halfMelted(helper, placeSmelter(helper));
        CompoundTag old = tag.copy();
        old.remove("melting_recipe");
        CompoundTag changed = tag.copy();
        changed.putString("melting_recipe", "mitofus:no_such_recipe");
        for (CompoundTag saved : List.of(old, changed)) {
            SmelterBlockEntity smelter = reload(helper, saved);
            tick(helper, smelter, 1);
            helper.assertTrue(smelter.saveWithoutMetadata(helper.getLevel().registryAccess()).getInt("progress") == 1, "restarted");
            helper.assertTrue(smelter.items().getItem(SmelterBlockEntity.INPUT).is(Items.RAW_IRON), "the metal is still there");
            helper.assertTrue(smelter.items().getItem(SmelterBlockEntity.OUTPUT).isEmpty(), "and nothing was given");
        }
        helper.succeed();
    }

    /** Loads a temperature (burning, so it would not go out) through the block entity's saved data. */
    private static void setTemperature(GameTestHelper helper, SmelterBlockEntity smelter, int temperature) {
        var registries = helper.getLevel().registryAccess();
        CompoundTag tag = smelter.saveWithoutMetadata(registries);
        tag.putInt("temperature", temperature);
        tag.putBoolean("fire_on", true);
        tag.putInt("burn_time", 1000);
        tag.putInt("burn_total", 1000);
        tag.putInt("fuel_heat", SmelterBlockEntity.fuelHeat(new ItemStack(Items.COAL)));
        smelter.loadWithComponents(tag, registries);
    }

    /** Bad hands lose the metal as slag: that melt gives no ingot and no XP; the rest give their ingot and double XP. */
    @GameTest(template = TestSupport.EMPTY)
    public static void slagGivesNoIngotAndNoXp(GameTestHelper helper) {
        ServerPlayer smith = TestSupport.fakePlayer(helper);
        SmelterBlockEntity smelter = placeSmelter(helper);
        smelter.items().setItem(SmelterBlockEntity.INPUT, new ItemStack(Items.RAW_IRON, 40));
        smelter.items().setItem(SmelterBlockEntity.FUEL, new ItemStack(Items.COAL));
        setTemperature(helper, smelter, 1200);
        ResourceLocation recipeId = null;
        int expectedXp = melting(helper, Items.RAW_IRON).orElseThrow().smithingXp() * SmelterRules.MANUAL_XP_MULTIPLIER;
        int slag = 0;
        int melted = 0;
        for (int i = 0; i < 40; i++) {
            if (recipeId == null) {
                menu(helper, smith, smelter).clickMenuButton(smith, SmelterMenu.MANUAL_BUTTON);
                recipeId = smelter.currentRecipeId();
                helper.assertTrue(recipeId != null, "the iron has a recipe");
            }
            int outBefore = smelter.items().getItem(SmelterBlockEntity.OUTPUT).getCount();
            int inBefore = smelter.items().getItem(SmelterBlockEntity.INPUT).getCount();
            int xpBefore = ProgressionService.get(smith).smithingXp();
            helper.assertTrue(smelter.finishManual(smith, 0.0, recipeId), "a botched melt still spends the metal");
            int ingots = smelter.items().getItem(SmelterBlockEntity.OUTPUT).getCount() - outBefore;
            int gained = ProgressionService.get(smith).smithingXp() - xpBefore;
            helper.assertTrue(smelter.items().getItem(SmelterBlockEntity.INPUT).getCount() == inBefore - 1, "one piece spent");
            helper.assertTrue(ingots == 0 || ingots == 1, "never an extra ingot with a botched hand: " + ingots);
            if (ingots == 0) {
                slag++;
                helper.assertTrue(gained == 0, "slag gives no XP: " + gained);
            } else {
                melted++;
                helper.assertTrue(gained == expectedXp, "a good melt gives double XP: expected " + expectedXp + ", got " + gained);
            }
        }
        helper.assertTrue(slag > 0 && melted > 0, "with 60 % slag over 40 melts both outcomes show: slag " + slag + ", melted " + melted);
        helper.succeed();
    }

    /** Changing the metal while the automatic melt is under way restarts the progress. */
    @GameTest(template = TestSupport.EMPTY)
    public static void changingTheMetalRestartsTheMelt(GameTestHelper helper) {
        ServerPlayer smith = TestSupport.fakePlayer(helper);
        SmelterBlockEntity smelter = placeSmelter(helper);
        SmelterMenu menu = menu(helper, smith, smelter);
        smelter.items().setItem(SmelterBlockEntity.INPUT, new ItemStack(Items.RAW_IRON, 4));
        smelter.items().setItem(SmelterBlockEntity.FUEL, new ItemStack(Items.COAL, 2));
        helper.assertTrue(menu.clickMenuButton(smith, SmelterMenu.AUTO_BUTTON), "melting starts");
        int guard = 0;
        while (menu.meltProgress() <= 0 && guard++ < 2000) {
            tick(helper, smelter, 1);
        }
        helper.assertTrue(menu.meltProgress() > 0, "the melt got going");
        tick(helper, smelter, 20);
        int time = melting(helper, Items.RAW_IRON).orElseThrow().time();
        helper.assertTrue(menu.meltProgress() >= 20f / time, "well under way: " + menu.meltProgress());

        smelter.items().setItem(SmelterBlockEntity.INPUT, new ItemStack(ModItems.RAW_WOLFRAM.get(), 4));
        tick(helper, smelter, 1);
        helper.assertTrue(menu.meltProgress() <= 1f / melting(helper, ModItems.RAW_WOLFRAM.get()).orElseThrow().time() + 1e-6f,
                "another metal starts from the beginning: " + menu.meltProgress());
        helper.succeed();
    }

    /** The bellows light a cold smelter first and need it hot to start; their result is only believed after a real game. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = SmelterRules.MIN_MANUAL_TICKS + 40)
    public static void manualMeltNeedsHeatAndARealGame(GameTestHelper helper) {
        ServerPlayer smith = TestSupport.fakePlayer(helper);
        SmelterBlockEntity smelter = placeSmelter(helper);
        SmelterMenu menu = menu(helper, smith, smelter);
        smelter.items().setItem(SmelterBlockEntity.INPUT, new ItemStack(Items.RAW_IRON, 3));
        helper.assertFalse(menu.clickMenuButton(smith, SmelterMenu.MANUAL_BUTTON) || smelter.fireOn(), "cold and no fuel: nothing");

        smelter.items().setItem(SmelterBlockEntity.FUEL, new ItemStack(Items.COAL, 2));
        helper.assertFalse(menu.clickMenuButton(smith, SmelterMenu.MANUAL_BUTTON), "cold: the bellows don't start yet");
        helper.assertTrue(smelter.fireOn(), "but they light the fire to heat it up");
        tick(helper, smelter, 200);
        helper.assertTrue(menu.clickMenuButton(smith, SmelterMenu.MANUAL_BUTTON), "hot now: the bellows start");
        helper.assertFalse(menu.finishManual(smith, 1.0), "a result in the same tick is too fast to be a real game");
        helper.assertTrue(smelter.items().getItem(SmelterBlockEntity.INPUT).getCount() == 3, "refused results spend nothing");

        // A refused result clears the running game (finishManual resets its start), so the bellows must be started again.
        menu.clickMenuButton(smith, SmelterMenu.MANUAL_BUTTON);
        int xpBefore = ProgressionService.get(smith).smithingXp();
        helper.runAtTickTime(SmelterRules.MIN_MANUAL_TICKS + 2, () -> {
            helper.assertTrue(menu.finishManual(smith, 1.0), "a plausible result is accepted");
            ItemStack ingots = smelter.items().getItem(SmelterBlockEntity.OUTPUT);
            helper.assertTrue(ingots.is(Items.IRON_INGOT) && ingots.getCount() >= 1, "a perfect hand never makes slag: " + ingots);
            int extras = GoalTracker.milestones(smith, SmelterBlockEntity.BELLOWS_EXTRA);
            helper.assertTrue(extras == (ingots.getCount() == 2 ? 1 : 0), "an extra ingot is a bellows milestone: " + extras);
            helper.assertTrue(smelter.items().getItem(SmelterBlockEntity.INPUT).getCount() == 2, "one piece melted");
            int gained = ProgressionService.get(smith).smithingXp() - xpBefore;
            int expected = melting(helper, Items.RAW_IRON).orElseThrow().smithingXp() * SmelterRules.MANUAL_XP_MULTIPLIER;
            helper.assertTrue(gained == expected, "double smithing XP: expected " + expected + ", got " + gained);
            helper.succeed();
        });
    }

    /** Hot smelter with iron and the bellows started; the caller then changes things before the result arrives. */
    private static SmelterMenu startedManualMelt(GameTestHelper helper, ServerPlayer smith, SmelterBlockEntity smelter) {
        return startedManualMelt(helper, smith, smelter, Items.COAL, 200);
    }

    private static SmelterMenu startedManualMelt(GameTestHelper helper, ServerPlayer smith, SmelterBlockEntity smelter, Item fuel,
                                                 int heatingTicks) {
        SmelterMenu menu = menu(helper, smith, smelter);
        smelter.items().setItem(SmelterBlockEntity.INPUT, new ItemStack(Items.RAW_IRON));
        smelter.items().setItem(SmelterBlockEntity.FUEL, new ItemStack(fuel, 2));
        menu.clickMenuButton(smith, SmelterMenu.MANUAL_BUTTON); // cold: lights the fire
        tick(helper, smelter, heatingTicks);
        helper.assertTrue(menu.clickMenuButton(smith, SmelterMenu.MANUAL_BUTTON), "hot now: the bellows start");
        return menu;
    }

    /** Changing the metal during the minigame loses the melt: the result is for the metal that was there at the start. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = SmelterRules.MIN_MANUAL_TICKS + 40)
    public static void manualMeltRefusedIfTheMetalChanges(GameTestHelper helper) {
        ServerPlayer smith = TestSupport.fakePlayer(helper);
        SmelterBlockEntity smelter = placeSmelter(helper);
        SmelterMenu menu = startedManualMelt(helper, smith, smelter);
        smelter.items().setItem(SmelterBlockEntity.INPUT, new ItemStack(ModItems.RAW_AZURITE.get()));
        helper.runAtTickTime(SmelterRules.MIN_MANUAL_TICKS + 2, () -> {
            helper.assertFalse(menu.finishManual(smith, 1.0), "another metal: the result is refused");
            helper.assertTrue(smelter.items().getItem(SmelterBlockEntity.INPUT).getCount() == 1, "the azurite is still there");
            helper.assertTrue(smelter.items().getItem(SmelterBlockEntity.OUTPUT).isEmpty(), "nothing came out");
            helper.succeed();
        });
    }

    /** A smelter that cooled below the melting temperature during the minigame gives nothing. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = SmelterRules.MIN_MANUAL_TICKS + 40)
    public static void manualMeltRefusedIfTheSmelterCooled(GameTestHelper helper) {
        ServerPlayer smith = TestSupport.fakePlayer(helper);
        SmelterBlockEntity smelter = placeSmelter(helper);
        SmelterMenu menu = startedManualMelt(helper, smith, smelter);
        menu.clickMenuButton(smith, SmelterMenu.PUT_OUT_BUTTON);
        tick(helper, smelter, 200);
        helper.assertTrue(smelter.temperature() < 1150, "cooled below the melting point of iron: " + smelter.temperature());
        helper.runAtTickTime(SmelterRules.MIN_MANUAL_TICKS + 2, () -> {
            helper.assertFalse(menu.finishManual(smith, 1.0), "cold: the result is refused");
            helper.assertTrue(smelter.items().getItem(SmelterBlockEntity.INPUT).getCount() == 1, "nothing consumed");
            helper.assertTrue(smelter.items().getItem(SmelterBlockEntity.OUTPUT).isEmpty(), "nothing came out");
            helper.succeed();
        });
    }

    /** The criterion is the heat, not the fire: a doused smelter that is still hot melts. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = SmelterRules.MIN_MANUAL_TICKS + 40)
    public static void manualMeltSurvivesThePutOutWhileHot(GameTestHelper helper) {
        ServerPlayer smith = TestSupport.fakePlayer(helper);
        SmelterBlockEntity smelter = placeSmelter(helper);
        // Coal block (1300°): coal alone tops out 30° over iron's melting heat, too little to survive the 60-tick game cooling.
        SmelterMenu menu = startedManualMelt(helper, smith, smelter, Items.COAL_BLOCK, 250);
        menu.clickMenuButton(smith, SmelterMenu.PUT_OUT_BUTTON);
        tick(helper, smelter, 10);
        helper.assertTrue(smelter.temperature() >= 1150, "still hot: " + smelter.temperature());
        helper.runAtTickTime(SmelterRules.MIN_MANUAL_TICKS + 2, () -> {
            helper.assertTrue(menu.finishManual(smith, 1.0), "hot enough: accepted");
            helper.assertTrue(smelter.items().getItem(SmelterBlockEntity.INPUT).isEmpty(), "the piece melted");
            helper.succeed();
        });
    }
}
