package com.orijua.mitofus.feature.quest.goal;

import com.orijua.mitofus.core.config.JobXpBalance;
import com.orijua.mitofus.feature.farming.CropQuality;
import com.orijua.mitofus.feature.progression.ProfessionService;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.AnvilRepairEvent;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Counts what a job does besides forging, as story milestones, so a quest can ask for it ({@link MilestoneGoal}): fish caught,
 * ripe crops harvested, logs chopped, items cooked, bread baked, and time spent by the water or in a forest (one count
 * per {@link #TIME_STEP} ticks). The class grade quests use them for fishers, farmers and woodcutters. Items repaired count too,
 * on a vanilla anvil or in the crafting grid, for Ferrán's blacksmith trial (see {@link #repaired}). A harvested crop also gives job XP
 * ({@link #onHarvested}); that is apart from the counts, and past counts never become XP.
 */
public final class JobActivity {
    public static final ResourceLocation FISH_CAUGHT = ResourceLocation.fromNamespaceAndPath("mitofus", "fish_caught");
    public static final ResourceLocation CROPS_HARVESTED = ResourceLocation.fromNamespaceAndPath("mitofus", "crops_harvested");
    public static final ResourceLocation LOGS_CHOPPED = ResourceLocation.fromNamespaceAndPath("mitofus", "logs_chopped");

    public static final ResourceLocation ITEMS_COOKED = ResourceLocation.fromNamespaceAndPath("mitofus", "items_cooked");
    public static final ResourceLocation BREAD_BAKED = ResourceLocation.fromNamespaceAndPath("mitofus", "bread_baked");
    public static final ResourceLocation WATERSIDE_TIME = ResourceLocation.fromNamespaceAndPath("mitofus", "waterside_time");
    public static final ResourceLocation FOREST_TIME = ResourceLocation.fromNamespaceAndPath("mitofus", "forest_time");
    public static final ResourceLocation ITEM_REPAIRED = ResourceLocation.fromNamespaceAndPath("mitofus", "item_repaired");

    /** Ticks between two counts of "time in a place" (10 seconds). */
    public static final int TIME_STEP = 200;

    private JobActivity() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(JobActivity::onFished);
        gameBus.addListener(JobActivity::onBroken);
        gameBus.addListener(EventPriority.LOWEST, true, JobActivity::onHarvested);
        gameBus.addListener(JobActivity::onSmelted);
        gameBus.addListener(JobActivity::onCrafted);
        gameBus.addListener(JobActivity::onTick);
        gameBus.addListener(JobActivity::onAnvilRepair);
    }

    /**
     * The player took the result of a vanilla anvil (the event fires only when the output is taken and paid for, with the inputs
     * still in place; the mod's smithing anvil is another menu and never fires it). It counts when the result wears less than the
     * left item: renaming or enchanting alone leaves the wear as it was.
     */
    private static void onAnvilRepair(AnvilRepairEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && repaired(event.getLeft(), event.getOutput())) {
            GoalTracker.milestone(player, ITEM_REPAIRED);
        }
    }

    /** Whether {@code after} is {@code before} with less wear: the same damageable item, which was worn and is now less so. */
    public static boolean repaired(ItemStack before, ItemStack after) {
        return !before.isEmpty() && before.isDamaged() && after.is(before.getItem()) && after.isDamageableItem()
                && after.getDamageValue() < before.getDamageValue();
    }

    /**
     * The vanilla crafting-grid repair: the grid holds exactly two stacks, both the result's item, and the result wears less than
     * the more worn of them.
     */
    public static boolean repairedInGrid(Container grid, ItemStack result) {
        List<ItemStack> inputs = new ArrayList<>();
        for (int slot = 0; slot < grid.getContainerSize(); slot++) {
            if (!grid.getItem(slot).isEmpty()) {
                inputs.add(grid.getItem(slot));
            }
        }
        if (inputs.size() != 2 || !inputs.stream().allMatch(input -> input.is(result.getItem()))) {
            return false;
        }
        return repaired(inputs.stream().max(Comparator.comparingInt(ItemStack::getDamageValue)).orElseThrow(), result);
    }

    private static void onSmelted(PlayerEvent.ItemSmeltedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            for (int i = 0; i < Math.max(1, event.getSmelting().getCount()); i++) {
                GoalTracker.milestone(player, ITEMS_COOKED);
            }
        }
    }

    /** Fired as the result is taken, with the grid still full: bread baked, or an item repaired in the grid. */
    private static void onCrafted(PlayerEvent.ItemCraftedEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        if (event.getCrafting().is(Items.BREAD)) {
            for (int i = 0; i < event.getCrafting().getCount(); i++) {
                GoalTracker.milestone(player, BREAD_BAKED);
            }
        } else if (repairedInGrid(event.getInventory(), event.getCrafting())) {
            GoalTracker.milestone(player, ITEM_REPAIRED);
        }
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || player.tickCount % TIME_STEP != 0) {
            return;
        }
        var biome = player.level().getBiome(player.blockPosition());
        if (biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_OCEAN)) {
            GoalTracker.milestone(player, WATERSIDE_TIME);
        } else if (biome.is(BiomeTags.IS_FOREST)) {
            GoalTracker.milestone(player, FOREST_TIME);
        }
    }

    private static void onFished(ItemFishedEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            GoalTracker.milestone(player, FISH_CAUGHT);
        }
    }

    /** Whether {@code state} is a crop that has finished growing. */
    private static boolean ripeCrop(BlockState state) {
        return state.getBlock() instanceof CropBlock crop && crop.isMaxAge(state);
    }

    /**
     * The game posts this once per block a player really harvested, after it is gone: a refused break, Creative, explosions and pistons
     * never get here as the player's. What it drops does not matter, so a mod that takes the drops over (cancelling the event) or
     * changes them neither removes nor multiplies the XP. Their grade comes first, so it goes by the level before this harvest.
     */
    private static void onHarvested(BlockDropsEvent event) {
        if (event.getBreaker() instanceof ServerPlayer player && ripeCrop(event.getState())) {
            CropQuality.gradeHarvest(player, event);
            ProfessionService.worked(player, JobXpBalance.Activity.MATURE_CROP, reward -> reward.counts(event.getState()));
        }
    }

    private static void onBroken(BlockEvent.BreakEvent event) {
        if (!(event.getPlayer() instanceof ServerPlayer player)) {
            return;
        }
        if (ripeCrop(event.getState())) {
            GoalTracker.milestone(player, CROPS_HARVESTED);
        } else if (event.getState().is(BlockTags.LOGS)) {
            GoalTracker.milestone(player, LOGS_CHOPPED);
        }
    }
}
