package com.orijua.mitofus.feature.smithing;

import com.orijua.mitofus.core.config.EnhanceBalance;
import com.orijua.mitofus.feature.progression.ProfessionService;
import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModMenus;
import com.orijua.mitofus.feature.equipment.EnhanceMaterial;
import com.orijua.mitofus.feature.equipment.EnhanceMaterialItem;
import com.orijua.mitofus.feature.equipment.EquipmentRules;
import com.orijua.mitofus.feature.equipment.EquipmentService;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.eibar.VelascoContest;
import com.orijua.mitofus.feature.woodcutting.RankedPlankItem;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.NeoForge;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

/**
 * Smithing anvil, two jobs in one menu:
 * <ul>
 *     <li>Forging: material (top) + handle (bottom). The result slot only previews the item; it is forged with
 *     one of two buttons and goes straight to the inventory. <b>Automatic:</b> takes 1-4 s by smithing level
 *     and DEX (progress synced to the screen); changing the inputs or closing the anvil cancels it, spending
 *     nothing. <b>Manual:</b> the client plays the minigame and sends its precision ({@link #finishManual});
 *     the server clamps it and refuses results that came back implausibly fast or late.
 *     <b>Batch:</b> from smithing 10 the ×1 button picks ×5, ×10 or All (see {@link ForgingRules#BATCH_SIZES});
 *     Auto then forges them one after another, each with its own roll, and stops early when the materials run
 *     out, the inputs change, the player presses Stop or closes the anvil (what was forged stays forged).</li>
 *     <li>Enhancing: equipment (top) + enhancement stone or scroll (bottom) → "Enhance" button (+1, may fail and lose levels;
 *     an ancient scroll never fails). The material is used up only when the attempt happens.</li>
 * </ul>
 * Slot positions follow vanilla's furnace layout; the screen draws its own Mitofus-styled slots around them.
 */
public class SmithingAnvilMenu extends AbstractContainerMenu {
    public static final int TOP_SLOT = 0;
    public static final int BOTTOM_SLOT = 1;
    public static final int RESULT_SLOT = 2;
    public static final int ENHANCE_BUTTON = 0;
    public static final int AUTO_FORGE_BUTTON = 1;
    public static final int MANUAL_FORGE_BUTTON = 2;
    public static final int BATCH_BUTTON = 3;
    public static final int STOP_BUTTON = 4;
    public static final int RECIPE_BUTTON = 5;
    /** The 36 slots of the inventory and the hotbar. */
    public static final int INVENTORY_START = 3;
    public static final int INVENTORY_END = INVENTORY_START + 36;
    /** Synced to the client: automatic forging progress and total, in ticks (total 0 = not forging). */
    private static final int DATA_PROGRESS = 0;
    private static final int DATA_TOTAL = 1;
    /** Synced too: the chosen batch size (index into BATCH_SIZES), and the running batch's items done and count. */
    private static final int DATA_BATCH_CHOICE = 2;
    private static final int DATA_BATCH_DONE = 3;
    private static final int DATA_BATCH_COUNT = 4;
    /** Synced too: which of the recipes that fit the inputs is chosen (pickaxe or axe), see {@link ForgingRecipe#candidates}. */
    private static final int DATA_RECIPE_CHOICE = 5;

    private final ContainerLevelAccess access;
    private final Player player;
    private final Container inputs = new SimpleContainer(2) {
        @Override
        public void setChanged() {
            super.setChanged();
            SmithingAnvilMenu.this.slotsChanged(this);
        }
    };
    private final ResultContainer result = new ResultContainer();
    /**
     * The enhancement numbers this menu last showed. If a {@code /reload} changes them while it is open, the next click is
     * refused once (nothing used up, no level lost), so an attempt always happens under the numbers the player saw.
     */
    private EnhanceBalance enhanceSeen = EnhanceBalance.current();
    private final ContainerData forging = new SimpleContainerData(6);
    private RecipeHolder<ForgingRecipe> currentRecipe;
    /** Server only: the recipes that fit the inputs the last time, so a new set of them starts again at the first. */
    private List<ResourceLocation> lastCandidates = List.of();
    // Server only: when the automatic or manual forge began (game time), and the recipe the automatic one is for.
    private long autoStart = -1;
    private RecipeHolder<ForgingRecipe> autoRecipe;
    private long manualStart = -1;
    /** Server only: the recipe the running minigame started with, so changed inputs are noticed. */
    private ResourceLocation manualRecipe;
    /** Server only: how many items of each rating the running batch made, for the summary at the end. */
    private final int[] batchRatings = new int[ItemRating.values().length];

    /** Client-side constructor, called by the MenuType when the server opens the menu. */
    public SmithingAnvilMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, ContainerLevelAccess.NULL);
    }

    public SmithingAnvilMenu(int containerId, Inventory inventory, ContainerLevelAccess access) {
        super(ModMenus.SMITHING_ANVIL.get(), containerId);
        this.access = access;
        this.player = inventory.player;

        addSlot(new Slot(inputs, TOP_SLOT, 56, 17));
        addSlot(new Slot(inputs, BOTTOM_SLOT, 56, 53));
        addSlot(new ResultSlot(result, 0, 116, 35));

        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 84 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, 142));
        }
        addDataSlots(forging);
    }

    // ---- Forging ----

    @Override
    public void slotsChanged(Container container) {
        super.slotsChanged(container);
        access.execute((level, pos) -> updateResult(level));
    }

    /**
     * Server only (access is NULL on the client); the result slot then syncs by itself. A recipe for a job the player does not hold
     * (Guadalete's blueprint) shows no result, so it can't be forged; the screen tells the player why.
     */
    private void updateResult(Level level) {
        ForgingRecipeInput input = new ForgingRecipeInput(inputs.getItem(TOP_SLOT), inputs.getItem(BOTTOM_SLOT));
        List<ResourceLocation> candidates = ForgingRecipe.candidates(level.getRecipeManager(), input, level).stream()
                .map(RecipeHolder::id).toList();
        if (!candidates.equals(lastCandidates)) {
            lastCandidates = candidates;
            forging.set(DATA_RECIPE_CHOICE, 0);
        }
        Optional<RecipeHolder<ForgingRecipe>> recipe = ForgingRecipe.find(level.getRecipeManager(), input, level, recipeChoice())
                .filter(holder -> holder.value().extras().allows(job -> ProfessionService.holds(player, job)));
        currentRecipe = recipe.orElse(null);
        result.setItem(0, recipe.map(holder -> holder.value().assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY));
    }

    /** Which of the recipes that fit the inputs is chosen (0 = the first); the screen uses it to find the same one. */
    public int recipeChoice() {
        return forging.get(DATA_RECIPE_CHOICE);
    }

    /** Picks the next recipe that fits the inputs (pickaxe, then axe; sword, then hoe), wrapping around. */
    private boolean cycleRecipe() {
        if (autoForging() || manualStart >= 0 || lastCandidates.size() < 2) {
            return false;
        }
        forging.set(DATA_RECIPE_CHOICE, (recipeChoice() + 1) % lastCandidates.size());
        access.execute((level, pos) -> updateResult(level));
        return true;
    }

    /** Whether the inputs make something (the preview slot holds it); synced, so the screen can use it. */
    public boolean canForge() {
        return getSlot(RESULT_SLOT).hasItem();
    }

    public boolean autoForging() {
        return forging.get(DATA_TOTAL) > 0;
    }

    /** Automatic forging progress, 0-1. */
    public float autoProgress() {
        int total = forging.get(DATA_TOTAL);
        return total <= 0 ? 0 : forging.get(DATA_PROGRESS) / (float) total;
    }

    /** The chosen batch size, as an index into {@link ForgingRules#BATCH_SIZES} (0 = ×1). */
    public int batchChoice() {
        return forging.get(DATA_BATCH_CHOICE);
    }

    /** Items the running batch has made so far, and how many it makes in all (1 for a single forge). */
    public int batchDone() {
        return forging.get(DATA_BATCH_DONE);
    }

    public int batchCount() {
        return forging.get(DATA_BATCH_COUNT);
    }

    /** Picks the next batch size the smith has unlocked, wrapping back to ×1. */
    private boolean cycleBatch(ServerPlayer smith) {
        if (autoForging()) {
            return false;
        }
        forging.set(DATA_BATCH_CHOICE, ForgingRules.nextBatchIndex(batchChoice(), ProgressionService.effectiveSmithingLevel(smith)));
        return true;
    }

    /** Starts the chosen batch, capped by what the inputs can make. A single forge is a batch of one. */
    private boolean startAutoForge(ServerPlayer smith) {
        if (currentRecipe == null || autoForging()) {
            return false;
        }
        if (VelascoContest.forcesManual(smith)) {
            smith.displayClientMessage(Component.translatable("message.mitofus.contest_by_hand"), true);
            return false;
        }
        int smithing = ProgressionService.effectiveSmithingLevel(smith);
        int choice = ForgingRules.batchUnlocked(batchChoice(), smithing) ? batchChoice() : 0;
        ForgingRecipe recipe = currentRecipe.value();
        int handles = recipe.handle().isEmpty() ? -1 : inputs.getItem(BOTTOM_SLOT).getCount();
        int count = ForgingRules.batchTotal(ForgingRules.BATCH_SIZES[choice], inputs.getItem(TOP_SLOT).getCount(), recipe.materialCount(), handles);
        forging.set(DATA_BATCH_DONE, 0);
        forging.set(DATA_BATCH_COUNT, Math.max(1, count));
        Arrays.fill(batchRatings, 0);
        autoRecipe = currentRecipe;
        startNextItem(smith);
        return true;
    }

    /** Times the next item; DEX and smithing are read again, so a level gained mid-batch already counts. */
    private void startNextItem(ServerPlayer smith) {
        int dexterity = ProgressionService.effectiveStats(smith).dexterity();
        forging.set(DATA_TOTAL, ForgingRules.autoForgeTicks(dexterity, ProgressionService.effectiveSmithingLevel(smith)));
        forging.set(DATA_PROGRESS, 0);
        autoStart = smith.level().getGameTime();
    }

    /** Ends the automatic forge or batch; the item being forged is cancelled, nothing spent. A batch sums up what it made. */
    private void stopAutoForge(ServerPlayer smith) {
        if (batchCount() > 1 && batchDone() > 0) {
            smith.sendSystemMessage(batchSummary(autoRecipe.value().result().getHoverName()));
        }
        forging.set(DATA_TOTAL, 0);
        forging.set(DATA_PROGRESS, 0);
        forging.set(DATA_BATCH_DONE, 0);
        forging.set(DATA_BATCH_COUNT, 0);
        autoStart = -1;
        autoRecipe = null;
    }

    /** "Lote terminado: 10 × Espada de wolfram (6 Normal, 3 Raro, 1 Épico)", leaving out the ratings it didn't make. */
    private Component batchSummary(Component itemName) {
        MutableComponent ratings = Component.empty();
        for (ItemRating rating : ItemRating.values()) {
            int count = batchRatings[rating.ordinal()];
            if (count > 0) {
                if (!ratings.getSiblings().isEmpty()) {
                    ratings.append(", ");
                }
                ratings.append(Component.literal(count + " ").append(rating.displayName()));
            }
        }
        return Component.translatable("message.mitofus.batch_done", batchDone(), itemName, ratings);
    }

    /** Runs every server tick while the menu is open (ServerPlayer.tick calls broadcastChanges). */
    private void tickAutoForge(ServerPlayer smith) {
        if (currentRecipe == null || !currentRecipe.id().equals(autoRecipe.id())) {
            stopAutoForge(smith); // inputs changed: cancel this item, nothing spent
            return;
        }
        long elapsed = smith.level().getGameTime() - autoStart;
        int total = forging.get(DATA_TOTAL);
        forging.set(DATA_PROGRESS, (int) Math.min(elapsed, total));
        if (elapsed < total) {
            return;
        }
        int done = batchDone() + 1;
        forging.set(DATA_BATCH_DONE, done);
        // Not forging while the inputs are spent: slotsChanged calls broadcastChanges, which would tick back in here.
        forging.set(DATA_TOTAL, 0);
        ItemRating rating = forge(smith, 0, 0, 1, -1);
        if (rating != null) {
            batchRatings[rating.ordinal()]++;
        }
        // Spending the inputs updated the recipe: it is gone when the materials ran out.
        boolean more = done < batchCount() && currentRecipe != null && currentRecipe.id().equals(autoRecipe.id());
        if (more) {
            startNextItem(smith);
        } else {
            stopAutoForge(smith);
        }
    }

    private boolean stopPressed(ServerPlayer smith) {
        if (!autoForging()) {
            return false;
        }
        stopAutoForge(smith);
        return true;
    }

    /** The client asked to play the minigame: remember when, to judge the result it sends back. */
    private boolean startManualForge(ServerPlayer smith) {
        if (currentRecipe == null || autoForging()) {
            return false;
        }
        manualStart = smith.level().getGameTime();
        manualRecipe = currentRecipe.id();
        return true;
    }

    /**
     * The minigame's result arrived. Its precision is clamped to 0-1, and refused if no minigame was started,
     * the inputs no longer make the recipe the game started with, or it came back too fast (or too late) to be a real game.
     */
    public boolean finishManual(ServerPlayer smith, double precision) {
        if (manualStart < 0 || currentRecipe == null || autoForging()) {
            return false;
        }
        long elapsed = smith.level().getGameTime() - manualStart;
        ResourceLocation expected = manualRecipe;
        manualStart = -1;
        manualRecipe = null;
        if (!currentRecipe.id().equals(expected)) {
            return false;
        }
        if (!ForgingRules.plausibleManualDuration(elapsed)) {
            smith.displayClientMessage(Component.translatable("message.mitofus.manual_refused"), true);
            return false;
        }
        double p = ForgingRules.clampPrecision(precision);
        forge(smith, ForgingRules.manualSkillBonus(p), ForgingRules.extraOptionChance(p), ForgingRules.manualXpMultiplier(), p);
        return true;
    }

    /**
     * Makes the previewed item for real: rolls it, spends the inputs, rewards the smith and gives it to them.
     * Returns its rating (null for an unrated result). {@code precision}: the manual forge's, or negative for an automatic one.
     */
    private ItemRating forge(ServerPlayer smith, double skillBonus, double extraOptionChance, int xpMultiplier, double precision) {
        ForgingRecipe recipe = currentRecipe.value();
        ItemStack forged = result.getItem(0).copy();
        // A smithing hammer in either hand (the better one) adds its skill to the roll (and its options more experience), and wears.
        Optional<EquipmentSlot> hammerHand = SmithingHammers.heldHammer(smith.registryAccess(), smith);
        ItemStack hammer = hammerHand.map(smith::getItemBySlot).orElse(ItemStack.EMPTY);
        double hammerSkill = SmithingHammers.skillBonus(smith.registryAccess(), hammer);
        double hammerXp = SmithingHammers.xpBonus(smith.registryAccess(), hammer);
        int plankSkill = RankedPlankItem.forgeSkill(inputs.getItem(TOP_SLOT));
        double greatChance = ForgingRules.greatSuccessChance(ProgressionService.effectiveStats(smith).dexterity(),
                ProgressionService.effectiveSmithingLevel(smith), precision);
        boolean great = EquipmentService.stampForged(smith, forged, recipe.requirements(), recipe.extras(), skillBonus + hammerSkill + plankSkill,
                extraOptionChance, greatChance);
        if (great) {
            access.execute((level, pos) -> GreatSuccess.celebrate(smith, forged, pos));
        }
        inputs.removeItem(TOP_SLOT, recipe.materialCount());
        if (!inputs.getItem(BOTTOM_SLOT).isEmpty()) {
            inputs.removeItem(BOTTOM_SLOT, 1);
        }
        deliver(smith, forged);
        ProgressionService.addSmithingXp(smith, HammerRules.smithingXp(recipe.smithingXp() * xpMultiplier, hammerXp));
        hammerHand.ifPresent(hand -> SmithingHammers.wear(smith, hand));
        ItemRating rating = forged.get(ModDataComponents.ITEM_RATING);
        if (rating != null) {
            NeoForge.EVENT_BUS.post(new ItemForgedEvent(smith, forged, rating, precision));
            Component message = batchCount() > 1
                    ? Component.translatable("message.mitofus.forged_batch", forged.getHoverName(), rating.displayName(), batchDone(), batchCount())
                    : Component.translatable("message.mitofus.forged", forged.getHoverName(), rating.displayName());
            smith.displayClientMessage(message, true);
        }
        access.execute((level, pos) -> level.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 1.0f, 1.0f));
        return rating;
    }

    /**
     * Hands the forged item over as soon as the inputs are spent, before the XP, the hammer and the event, so a failure in any
     * of those cannot lose it. A copy is given: the event still sees the full stack, and the item is never delivered twice.
     */
    private static void deliver(ServerPlayer smith, ItemStack forged) {
        ItemStack gift = forged.copy();
        if (!smith.getInventory().add(gift)) {
            smith.drop(gift, false);
        }
    }

    @Override
    public void broadcastChanges() {
        if (player instanceof ServerPlayer smith && autoForging()) {
            tickAutoForge(smith);
        }
        super.broadcastChanges();
    }

    /** Only shows what the inputs would make; forging happens with the Auto and Manual buttons. */
    private static class ResultSlot extends Slot {
        ResultSlot(Container container, int slot, int x, int y) {
            super(container, slot, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }
    }

    // ---- Enhancing ----

    /** What the enhance button should show for the current inputs. */
    public enum EnhanceState { NONE, READY, WRONG_MATERIAL, MAXED }

    /** The enhancement material in the bottom slot, if there is one. */
    public Optional<EnhanceMaterial> enhanceMaterial() {
        return EnhanceMaterialItem.of(inputs.getItem(BOTTOM_SLOT));
    }

    public EnhanceState enhanceState() {
        Optional<EnhanceMaterial> material = enhanceMaterial();
        ItemStack piece = inputs.getItem(TOP_SLOT);
        if (material.isEmpty() || !EquipmentService.canEnhance(piece)) {
            return EnhanceState.NONE;
        }
        if (!EquipmentService.canEnhance(piece, material.get())) {
            return EnhanceState.WRONG_MATERIAL;
        }
        return currentEnhancement() >= EquipmentRules.MAX_ENHANCEMENT ? EnhanceState.MAXED : EnhanceState.READY;
    }

    public boolean canEnhance() {
        return enhanceState() == EnhanceState.READY;
    }

    public int currentEnhancement() {
        return inputs.getItem(TOP_SLOT).getOrDefault(ModDataComponents.ENHANCEMENT, 0);
    }

    /** Enhances with the material in the bottom slot; it is used up only when the attempt really happened (success or failure). */
    private boolean enhance(ServerPlayer smith) {
        if (!canEnhance()) {
            return false;
        }
        EnhanceBalance now = EnhanceBalance.current();
        if (!now.equals(enhanceSeen)) {
            enhanceSeen = now;
            smith.displayClientMessage(Component.translatable("message.mitofus.enhance_numbers_changed"), true);
            return false;
        }
        EquipmentService.EnhanceOutcome outcome = EquipmentService.enhanceWith(smith, inputs.getItem(TOP_SLOT), enhanceMaterial().orElseThrow());
        boolean spent = outcome.result() == EquipmentService.EnhanceResult.SUCCESS
                || outcome.result() == EquipmentService.EnhanceResult.FAILURE;
        if (spent) {
            inputs.removeItem(BOTTOM_SLOT, 1);
        }
        return spent;
    }

    /** The screen's buttons arrive through vanilla's container-button packet; runs on the server. */
    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!(player instanceof ServerPlayer smith)) {
            return false;
        }
        return switch (id) {
            case ENHANCE_BUTTON -> enhance(smith);
            case AUTO_FORGE_BUTTON -> startAutoForge(smith);
            case MANUAL_FORGE_BUTTON -> startManualForge(smith);
            case BATCH_BUTTON -> cycleBatch(smith);
            case STOP_BUTTON -> stopPressed(smith);
            case RECIPE_BUTTON -> cycleRecipe();
            default -> false;
        };
    }

    // ---- Shared container plumbing ----

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem() || index == RESULT_SLOT) {
            return ItemStack.EMPTY; // the result is only a preview: it can't be shift-clicked out
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();

        boolean moved = index < INVENTORY_START
                ? moveItemStackTo(stack, INVENTORY_START, INVENTORY_END, true)
                : moveItemStackTo(stack, TOP_SLOT, BOTTOM_SLOT + 1, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }

    @Override
    public void removed(Player player) {
        if (player instanceof ServerPlayer smith && autoForging()) {
            stopAutoForge(smith); // closing the anvil ends the batch; what was forged stays forged
        }
        super.removed(player);
        access.execute((level, pos) -> clearContainer(player, inputs));
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, ModBlocks.SMITHING_ANVIL.get());
    }
}
