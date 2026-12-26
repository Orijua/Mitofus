package com.orijua.mitofus.feature.quest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.feature.board.CommissionBoards;
import net.minecraft.core.BlockPos;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.notification.NotificationEvents;
import com.orijua.mitofus.feature.notification.SystemNotification;
import com.orijua.mitofus.feature.progression.ClassGrade;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.feature.progression.ClassSlot;
import com.orijua.mitofus.feature.progression.ClassSlotRules;
import com.orijua.mitofus.feature.progression.PlayerClasses;
import com.orijua.mitofus.feature.quest.goal.GoalTracker;
import com.orijua.mitofus.feature.talent.TalentRules;
import com.orijua.mitofus.feature.talent.TalentService;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.progression.ProfessionService;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.quest.goal.DeliverGoal;
import com.orijua.mitofus.feature.quest.goal.Goal;
import com.orijua.mitofus.feature.quest.goal.PlayerCounters;
import com.orijua.mitofus.feature.skill.SkillService;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.common.NeoForge;

import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.Optional;
import java.util.Set;
import java.util.function.ToIntFunction;
import javax.annotation.Nullable;

public final class QuestService {
    public enum Result { SUCCESS, UNKNOWN_QUEST, NOT_AVAILABLE, NOT_ACTIVE, NOT_DONE, TALK_TO_GIVER, NOTHING_TO_DELIVER, TRACKING_FULL }

    /** What only the player hears when they take a quest on themselves, or when it is refused. */
    public static final ResourceLocation ACCEPTED_CUE = Mitofus.id("quest/accepted");
    public static final ResourceLocation REFUSED_CUE = Mitofus.id("quest/refused");

    /** How close (in blocks) the player must stand to an NPC to deal with its quests. */
    public static final double GIVER_REACH = 8.0;

    private QuestService() {
    }

    public static PlayerQuests get(Player player) {
        return player.getData(ModAttachments.PLAYER_QUESTS);
    }

    /** Progress of an accepted quest, from the value it stored. Pure: also used by the client to draw the quests. */
    public static int progress(Goal goal, int stored, PlayerCounters counters, PlayerStats stats) {
        return Math.max(0, Math.min(goal.target(), goal.questProgress(stored, counters, stats)));
    }

    /**
     * A quest with a giver is only dealt with at a living NPC of that type, within reach. {@code at} is the NPC whose
     * window the player used, or null from the Quests tab. Quests without a giver are fine anywhere.
     */
    public static boolean atGiver(QuestDefinition quest, Player player, @Nullable Entity at) {
        return atDesk(quest, player, new Desk(at, null));
    }

    /** Where the player deals with a quest: an NPC's window, the commission board's, or neither (the Quests tab). */
    private record Desk(@Nullable Entity npc, @Nullable BlockPos board) {
    }

    /**
     * A board commission while the world's board stands is dealt with only at a commission board within reach; otherwise
     * a quest with a giver only at a living NPC of that type within reach, and one without a giver anywhere.
     */
    private static boolean atDesk(QuestDefinition quest, Player player, Desk desk) {
        if (quest.atBoard(CommissionBoards.state(player.level()))) {
            return desk.board() != null && atBoard(player, desk.board());
        }
        Entity at = desk.npc();
        return quest.giver().isEmpty() || at != null && at.isAlive() && quest.isGivenBy(at.getType())
                && at.distanceToSqr(player) <= GIVER_REACH * GIVER_REACH;
    }

    /** A commission board stands at {@code pos} within the player's reach. */
    public static boolean atBoard(Player player, BlockPos pos) {
        return player.level().getBlockState(pos).is(ModBlocks.COMMISSION_BOARD.get())
                && pos.distToCenterSqr(player.position()) <= GIVER_REACH * GIVER_REACH;
    }

    /** The goal the player's run of quest {@code id} follows: its legacy goal for a run accepted before the goal changed. */
    public static Goal goal(Player player, ResourceLocation id, QuestDefinition quest) {
        return quest.goalFor(id, get(player));
    }

    public static int progress(Player player, ResourceLocation id, QuestDefinition quest, int baseline) {
        return progress(goal(player, id, quest), baseline, player.getData(ModAttachments.PLAYER_COUNTERS), ProgressionService.get(player));
    }

    /** Whether {@code id} is active and its goal is met, ready to claim. */
    public static boolean progressDone(Player player, ResourceLocation id) {
        PlayerQuests quests = get(player);
        return quests.isActive(id) && Definitions.get(player.level(), ModDatapackRegistries.QUEST, id)
                .map(quest -> progress(player, id, quest, quests.active().get(id)) >= quest.goalFor(id, quests).target()).orElse(false);
    }

    /**
     * Visible (a hidden quest must be discovered), not already active, not done (unless repeatable),
     * the player has the required class if there is one, and the previous quest of its chain is completed.
     */
    public static boolean canAccept(Player player, ResourceLocation id, QuestDefinition quest) {
        PlayerQuests quests = get(player);
        return quest.isVisibleTo(id, quests)
                && !quests.isActive(id)
                && (quest.repeatable() || !quests.isCompleted(id))
                && quest.allowsClass(Set.copyOf(player.getData(ModAttachments.PLAYER_CLASSES).classIds()))
                && fitsFinalClass(player, quest)
                && quest.isUnlockedBy(quests)
                && !quest.closed(CommissionBoards.state(player.level()))
                && gradeCheck(player, quest).map(check -> check == GradeQuestRules.Check.OK).orElse(true)
                && !doingSameGrade(player, quest);
    }

    /**
     * For a class grade quest, whether the player can take it now and, if not, why; empty for any other quest. Reads the player's
     * slot, talent tree and masteries.
     */
    public static Optional<GradeQuestRules.Check> gradeCheck(Player player, QuestDefinition quest) {
        if (quest.gradeQuest().isEmpty() || quest.requiredClass().isEmpty()) {
            return Optional.empty();
        }
        GradeQuest grade = quest.gradeQuest().get();
        ResourceLocation classId = quest.requiredClass().get();
        PlayerClasses classes = player.getData(ModAttachments.PLAYER_CLASSES);
        Optional<ClassSlot> slot = classes.slots().stream().filter(placed -> placed.classId().equals(classId)).findFirst();
        boolean treeComplete = slot.isPresent() && TalentRules.treeComplete(TalentService.all(player.level()), slot.get());
        return Optional.of(GradeQuestRules.check(grade, slot, treeComplete, ProfessionService.get(player).masteries()));
    }

    /** Whether the player already has another quest for the same grade of the same class: only one of them is done. */
    private static boolean doingSameGrade(Player player, QuestDefinition quest) {
        return quest.gradeQuest().isPresent() && get(player).active().keySet().stream()
                .flatMap(id -> Definitions.get(player.level(), ModDatapackRegistries.QUEST, id).stream())
                .anyMatch(other -> other.requiredClass().equals(quest.requiredClass())
                        && other.gradeQuest().filter(grade -> grade.from() == quest.gradeQuest().get().from()).isPresent());
    }

    /** The player holds the quest's {@code required_classes} and has its {@code required_level}. */
    public static boolean fitsFinalClass(Player player, QuestDefinition quest) {
        return quest.fitsFinalClass(Set.copyOf(player.getData(ModAttachments.PLAYER_CLASSES).classIds()),
                ProgressionService.get(player).level());
    }

    /**
     * Whether the Quests tab lists the quest: any quest that is not a grade quest, or one that is the player's own variant (even if not open yet).
     * A final-class quest is only listed once the player holds that final class (or has it in the journal).
     */
    public static boolean listedFor(Player player, ResourceLocation id, QuestDefinition quest) {
        PlayerQuests quests = get(player);
        if (quests.isActive(id) || quests.isCompleted(id)) {
            return true;
        }
        if (!fitsFinalClass(player, quest)) {
            return false;
        }
        return gradeCheck(player, quest).map(GradeQuestRules::isForPlayer).orElse(true);
    }

    /** The player opened the Quests tab: their discoveries stop being marked "New!". */
    public static void markDiscoveriesSeen(ServerPlayer player) {
        PlayerQuests quests = get(player);
        PlayerQuests seen = quests.seeAllDiscovered();
        if (seen != quests) {
            player.setData(ModAttachments.PLAYER_QUESTS, seen);
        }
    }

    /** Reveals every hidden quest whose secret goal is now met. Called by GoalTracker after any countable event. */
    public static void checkDiscoveries(ServerPlayer player) {
        PlayerQuests quests = get(player);
        PlayerCounters counters = player.getData(ModAttachments.PLAYER_COUNTERS);
        PlayerStats stats = ProgressionService.get(player);
        List<ResourceLocation> found = new ArrayList<>();
        for (Definitions.Entry<QuestDefinition> entry : Definitions.all(player.level(), ModDatapackRegistries.QUEST)) {
            Optional<Goal> secret = entry.value().discoverWhen();
            if (secret.isPresent() && !quests.isDiscovered(entry.id()) && secret.get().progress(counters, stats) >= secret.get().target()) {
                quests = quests.discover(entry.id());
                found.add(entry.id());
            }
        }
        if (!found.isEmpty()) {
            player.setData(ModAttachments.PLAYER_QUESTS, quests);
            found.forEach(id -> NeoForge.EVENT_BUS.post(new QuestDiscoveredEvent(player, id)));
            startOwnQuests(player);
        }
    }

    /**
     * A quest nobody gives (no giver and not on the board): the final-class form unlocks and the hidden quests. It starts on
     * its own once the player qualifies or discovers it ({@link #startOwnQuests}).
     */
    public static boolean startsOnItsOwn(QuestDefinition quest) {
        return quest.giver().isEmpty() && !quest.board();
    }

    /**
     * Starts every quest without a giver the player can take now and has not set aside (dropped), with a "New quest" line. It is
     * not followed on the HUD, so the followed quests stay as they are. Called on login, on discoveries and every few seconds.
     */
    public static void startOwnQuests(ServerPlayer player) {
        for (Definitions.Entry<QuestDefinition> entry : Definitions.all(player.level(), ModDatapackRegistries.QUEST)) {
            QuestDefinition quest = entry.value();
            if (startsOnItsOwn(quest) && !get(player).isSetAside(entry.id()) && !get(player).isCompleted(entry.id())
                    && canAccept(player, entry.id(), quest)) {
                start(player, entry.id(), quest, false, null);
                player.displayClientMessage(Component.translatable("message.mitofus.quest_started", quest.name()), false);
            }
        }
    }

    /**
     * Starts a giver's quest because the player began it by deed: they killed one of the creatures placed for that quest alone
     * before talking to its giver. Only if they could take it now. It is followed on the HUD.
     */
    public static void startByDeed(ServerPlayer player, ResourceLocation id) {
        Definitions.get(player.level(), ModDatapackRegistries.QUEST, id).filter(quest -> canAccept(player, id, quest)).ifPresent(quest -> {
            start(player, id, quest, true, null);
            player.displayClientMessage(Component.translatable("message.mitofus.quest_started", quest.name()), false);
        });
    }

    /** From the Quests tab: only quests without a giver (taking up one the player set aside). */
    public static Result accept(ServerPlayer player, ResourceLocation id) {
        return accept(player, id, (Entity) null);
    }

    /** {@code at}: the NPC whose quest window the player used, or null (see {@link #atGiver}). */
    public static Result accept(ServerPlayer player, ResourceLocation id, @Nullable Entity at) {
        return accept(player, id, new Desk(at, null));
    }

    /** From the commission board's window at {@code board}. */
    public static Result acceptAtBoard(ServerPlayer player, ResourceLocation id, BlockPos board) {
        return accept(player, id, new Desk(null, board));
    }

    /**
     * The player's own request, answered with one private sound. A second click on a quest they already hold stays silent: the
     * first one was answered. Quests that start on their own ({@link #startOwnQuests}) do not come through here.
     */
    private static Result accept(ServerPlayer player, ResourceLocation id, Desk at) {
        boolean held = get(player).isActive(id);
        Result result = tryAccept(player, id, at);
        if (!held) {
            VfxEvents.toSelf(player, result == Result.SUCCESS ? ACCEPTED_CUE : REFUSED_CUE);
        }
        return result;
    }

    private static Result tryAccept(ServerPlayer player, ResourceLocation id, Desk at) {
        Optional<QuestDefinition> quest = Definitions.get(player.level(), ModDatapackRegistries.QUEST, id);
        if (quest.isEmpty()) {
            return Result.UNKNOWN_QUEST;
        }
        if (!canAccept(player, id, quest.get())) {
            return Result.NOT_AVAILABLE;
        }
        if (!atDesk(quest.get(), player, at)) {
            return Result.TALK_TO_GIVER;
        }
        start(player, id, quest.get(), true, at.npc());
        player.displayClientMessage(Component.translatable("message.mitofus.quest_accepted", quest.get().name()), true);
        return Result.SUCCESS;
    }

    /** Makes the quest active: its starting value, the HUD (if {@code track}), its loans and its skill. */
    private static void start(ServerPlayer player, ResourceLocation id, QuestDefinition quest, boolean track, @Nullable Entity npc) {
        PlayerQuests quests = get(player);
        PlayerCounters counters = player.getData(ModAttachments.PLAYER_COUNTERS);
        PlayerStats stats = ProgressionService.get(player);
        Goal goal = quest.goal();
        OptionalInt kept = quests.keptProgress(id);
        int stored = kept.isPresent() ? goal.resumeValue(kept.getAsInt(), counters, stats) : goal.startingValue(counters, stats);
        PlayerQuests accepted = quests.accept(id, stored, track);
        if (quest.legacyGoal().isPresent()) {
            accepted = accepted.onCurrentGoal(id);
        }
        player.setData(ModAttachments.PLAYER_QUESTS, accepted);
        lend(player, id, quest);
        quest.acceptSkill().ifPresent(skill -> learnOnAccept(player, skill));
        NeoForge.EVENT_BUS.post(new QuestAcceptedEvent(player, id, npc));
    }

    /** The quest's acceptance reward: a skill is created (a system window). */
    private static void learnOnAccept(ServerPlayer player, ResourceLocation skill) {
        if (SkillService.learn(player, skill)) {
            SkillService.definition(player, skill).ifPresent(definition -> NotificationEvents.send(player, SystemNotification.Kind.SKILL,
                    List.of(definition.name(), definition.description())));
        }
    }

    /** Hands over the quest's loaned items, marked as lent for it. */
    private static void lend(ServerPlayer player, ResourceLocation id, QuestDefinition quest) {
        for (ItemStack loan : quest.loanedItems()) {
            ItemStack copy = loan.copy();
            copy.set(ModDataComponents.LOANED_FOR, id);
            if (!player.getInventory().add(copy)) {
                player.drop(copy, false);
            }
        }
        if (!quest.loanedItems().isEmpty()) {
            player.displayClientMessage(Component.translatable("message.mitofus.quest_loaned", quest.name()), false);
        }
    }

    /**
     * Takes back everything lent for quest {@code id}: from the inventory, the Ender chest, the cursor, the crafting
     * grid and what is inside shulker boxes and bundles being carried. Returns how many stacks.
     */
    public static int reclaimLoans(ServerPlayer player, ResourceLocation id) {
        return sweep(player, stack -> id.equals(stack.get(ModDataComponents.LOANED_FOR)) ? stack.getCount() : 0);
    }

    /**
     * Takes from everywhere a player keeps things on them as many items of each stack as {@code take} says: all of them
     * removes the stack, fewer trim it. Returns how many stacks were removed or trimmed.
     */
    static int sweep(ServerPlayer player, ToIntFunction<ItemStack> take) {
        int taken = clear(player.getInventory(), take) + clear(player.getEnderChestInventory(), take)
                + clear(player.inventoryMenu.getCraftSlots(), take);
        ItemStack carried = player.containerMenu.getCarried();
        if (!carried.isEmpty()) {
            int amount = amount(take, carried);
            if (amount > 0) {
                player.containerMenu.setCarried(carried.copyWithCount(carried.getCount() - amount));
                taken++;
            } else {
                taken += strip(carried, take);
            }
        }
        return taken;
    }

    private static int clear(Container container, ToIntFunction<ItemStack> take) {
        int taken = 0;
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            int amount = amount(take, stack);
            if (amount > 0) {
                container.setItem(slot, stack.copyWithCount(stack.getCount() - amount));
                taken++;
            } else {
                taken += strip(stack, take);
            }
        }
        return taken;
    }

    /** How many items to take from a nonempty stack, between 0 and its count. */
    private static int amount(ToIntFunction<ItemStack> take, ItemStack stack) {
        return Math.clamp(take.applyAsInt(stack), 0, stack.getCount());
    }

    /** Removes or trims the matching stacks inside a shulker box or a bundle. Returns how many. */
    private static int strip(ItemStack holder, ToIntFunction<ItemStack> take) {
        int taken = 0;
        ItemContainerContents box = holder.get(DataComponents.CONTAINER);
        if (box != null) {
            List<ItemStack> kept = new ArrayList<>();
            int touched = keep(box.stream().toList(), take, kept);
            if (touched > 0) {
                taken += touched;
                holder.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(kept));
            }
        }
        BundleContents bundle = holder.get(DataComponents.BUNDLE_CONTENTS);
        if (bundle != null) {
            List<ItemStack> kept = new ArrayList<>();
            int touched = keep(bundle.itemCopyStream().toList(), take, kept);
            if (touched > 0) {
                taken += touched;
                kept.removeIf(ItemStack::isEmpty);
                holder.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(kept));
            }
        }
        return taken;
    }

    /**
     * Copies into {@code kept} what is left of each of {@code stacks} after {@code take}, keeping the positions (an
     * emptied stack stays as an empty one, so a shulker box keeps its slots). Returns how many stacks were touched.
     */
    private static int keep(List<ItemStack> stacks, ToIntFunction<ItemStack> take, List<ItemStack> kept) {
        int touched = 0;
        for (ItemStack inside : stacks) {
            int amount = inside.isEmpty() ? 0 : amount(take, inside);
            if (amount > 0) {
                touched++;
            }
            kept.add(inside.copyWithCount(inside.getCount() - amount));
        }
        return touched;
    }

    /**
     * Hands the giver what the player carries towards a deliver quest, up to what is still missing; the items are
     * taken from the inventory. Partial deliveries add up.
     */
    public static Result deliver(ServerPlayer player, ResourceLocation id, @Nullable Entity at) {
        return deliver(player, id, new Desk(at, null));
    }

    /** Delivers at the commission board at {@code board}. */
    public static Result deliverAtBoard(ServerPlayer player, ResourceLocation id, BlockPos board) {
        return deliver(player, id, new Desk(null, board));
    }

    private static Result deliver(ServerPlayer player, ResourceLocation id, Desk at) {
        Optional<QuestDefinition> found = Definitions.get(player.level(), ModDatapackRegistries.QUEST, id);
        if (found.isEmpty()) {
            return Result.UNKNOWN_QUEST;
        }
        QuestDefinition quest = found.get();
        PlayerQuests quests = get(player);
        if (!quests.isActive(id) || !(quest.goalFor(id, quests) instanceof DeliverGoal goal)) {
            return Result.NOT_ACTIVE;
        }
        if (!atDesk(quest, player, at)) {
            return Result.TALK_TO_GIVER;
        }
        int missing = goal.target() - quests.active().get(id);
        int taken = 0;
        Inventory inventory = player.getInventory();
        for (int slot = 0; slot < inventory.getContainerSize() && taken < missing; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (goal.accepts(stack)) {
                int amount = Math.min(stack.getCount(), missing - taken);
                stack.shrink(amount);
                taken += amount;
            }
        }
        if (taken == 0) {
            player.displayClientMessage(Component.translatable("message.mitofus.quest_nothing_to_deliver", goal.itemsName()), true);
            return Result.NOTHING_TO_DELIVER;
        }
        PlayerQuests delivered = quests.deliver(id, taken);
        player.setData(ModAttachments.PLAYER_QUESTS, delivered);
        player.displayClientMessage(Component.translatable("message.mitofus.quest_delivered", taken, goal.itemsName(),
                delivered.active().get(id), goal.target()), true);
        player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.6f, 1.0f);
        return Result.SUCCESS;
    }

    /**
     * Drops an accepted quest without rewards, to be taken again at once. A chain quest keeps its progress for then (see
     * {@link #keepsProgress}); any other starts over, which the Quests tab warns about first.
     */
    public static Result abandon(ServerPlayer player, ResourceLocation id) {
        PlayerQuests quests = get(player);
        if (!quests.isActive(id)) {
            return Result.NOT_ACTIVE;
        }
        Optional<QuestDefinition> quest = Definitions.get(player.level(), ModDatapackRegistries.QUEST, id);
        quest.ifPresent(found -> player.displayClientMessage(Component.translatable("message.mitofus.quest_abandoned", found.name()), false));
        PlayerQuests dropped = quests.abandon(id, keptOnDrop(player, id));
        // A quest without a giver does not start again on its own once dropped; the Quests tab can take it up again.
        player.setData(ModAttachments.PLAYER_QUESTS, quest.filter(QuestService::startsOnItsOwn).isPresent() ? dropped.setAside(id) : dropped);
        reclaimLoans(player, id);
        return Result.SUCCESS;
    }

    /**
     * Whether quest {@code id} keeps its progress when failed or abandoned: it is linked in a chain (it needs another quest, or
     * another quest needs it), unless its {@code restart_on_abandon} says to start over.
     */
    public static boolean keepsProgress(List<Definitions.Entry<QuestDefinition>> all, ResourceLocation id, QuestDefinition quest) {
        if (quest.restartOnAbandon()) {
            return false;
        }
        return quest.requiresQuest().isPresent() || !quest.requiresQuests().isEmpty()
                || all.stream().map(Definitions.Entry::value)
                        .anyMatch(other -> other.requiresQuest().filter(id::equals).isPresent() || other.requiresQuests().contains(id));
    }

    /**
     * What the player's run of {@code id} would keep if dropped now, in its goal's own form (see {@link Goal#keptValue}): 0 for a
     * quest that starts over, and for a run still on a goal the quest has since replaced (it is taken again on the new goal).
     */
    public static int keptOnDrop(Player player, ResourceLocation id) {
        PlayerQuests quests = get(player);
        Optional<QuestDefinition> quest = Definitions.get(player.level(), ModDatapackRegistries.QUEST, id);
        if (!quests.isActive(id) || quest.isEmpty() || !keepsProgress(Definitions.all(player.level(), ModDatapackRegistries.QUEST), id, quest.get())
                || quest.get().goalFor(id, quests) != quest.get().goal()) {
            return 0;
        }
        return quest.get().goal().keptValue(quests.active().get(id), player.getData(ModAttachments.PLAYER_COUNTERS), ProgressionService.get(player));
    }

    /**
     * Whether dropping the player's run of {@code id} now loses progress they made: it starts over (not a chain quest) and its goal
     * counts something already done since accepting. Pure on the definitions given, so the client asks it too before abandoning.
     */
    public static boolean losesProgress(Player player, List<Definitions.Entry<QuestDefinition>> all, ResourceLocation id, QuestDefinition quest) {
        PlayerQuests quests = get(player);
        if (!quests.isActive(id) || keepsProgress(all, id, quest)) {
            return false;
        }
        return quest.goalFor(id, quests).keptValue(quests.active().get(id), player.getData(ModAttachments.PLAYER_COUNTERS),
                ProgressionService.get(player)) != 0;
    }

    /** Follows an accepted quest on the HUD panel, or stops following it; at most {@link PlayerQuests#MAX_TRACKED}. */
    public static Result toggleTracked(ServerPlayer player, ResourceLocation id) {
        PlayerQuests quests = get(player);
        if (!quests.isActive(id)) {
            return Result.NOT_ACTIVE;
        }
        PlayerQuests toggled = quests.toggleTracked(id);
        if (toggled == quests) {
            player.displayClientMessage(Component.translatable("message.mitofus.quest_tracking_full", PlayerQuests.MAX_TRACKED), true);
            return Result.TRACKING_FULL;
        }
        player.setData(ModAttachments.PLAYER_QUESTS, toggled);
        return Result.SUCCESS;
    }

    /** From the Quests tab: only quests without a giver (taking up one the player set aside). */
    public static Result claim(ServerPlayer player, ResourceLocation id) {
        return claim(player, id, (Entity) null);
    }

    /** Gives the item rewards (to the inventory, or dropped if full) and the XP of the quest; nothing else (no class, no loans). */
    public static void giveRewards(ServerPlayer player, QuestDefinition quest) {
        for (ItemStack reward : quest.itemRewards()) {
            ItemStack copy = reward.copy();
            if (!player.getInventory().add(copy)) {
                player.drop(copy, false);
            }
        }
        if (quest.xpReward() > 0) {
            ProgressionService.awardXp(player, quest.xpReward());
        }
    }

    /** A class grade quest was claimed: a class still at the quest's grade {@code from} goes up to the next, and that counts as a story milestone (the grade titles use it). */
    private static void raiseGrade(ServerPlayer player, ResourceLocation classId, ClassGrade from) {
        ClassService.slotOf(player, classId).filter(slot -> ClassService.classes(player).slot(slot).orElseThrow().grade() == from).ifPresent(slot -> {
            if (ClassService.advanceGrade(player, slot) == ClassSlotRules.Advance.OK) {
                int number = ClassService.classes(player).slot(slot).map(placed -> placed.grade().number()).orElse(1);
                GoalTracker.milestone(player, ResourceLocation.fromNamespaceAndPath("mitofus", "grade_" + number));
            }
        });
    }

    /** {@code at}: the NPC whose quest window the player used, or null (see {@link #atGiver}). */
    public static Result claim(ServerPlayer player, ResourceLocation id, @Nullable Entity at) {
        return Definitions.get(player.level(), ModDatapackRegistries.QUEST, id).map(quest -> claim(player, id, quest, at)).orElse(Result.UNKNOWN_QUEST);
    }

    /** Claims at the commission board at {@code board}. */
    public static Result claimAtBoard(ServerPlayer player, ResourceLocation id, BlockPos board) {
        return Definitions.get(player.level(), ModDatapackRegistries.QUEST, id)
                .map(quest -> claim(player, id, quest, new Desk(null, board))).orElse(Result.UNKNOWN_QUEST);
    }

    /**
     * Claims {@code id} with the given definition (the loaded one in play; tests pass their own). The quest is marked completed before
     * any reward is given, so a second claim is always refused and nothing is granted twice. A reward that names no loaded class,
     * job or legendary talent is skipped and the others are still given; a class reward with no free slot tells the player and
     * gives nothing (see {@link ClassService#grantClass}).
     */
    public static Result claim(ServerPlayer player, ResourceLocation id, QuestDefinition quest, @Nullable Entity at) {
        return claim(player, id, quest, new Desk(at, null));
    }

    private static Result claim(ServerPlayer player, ResourceLocation id, QuestDefinition quest, Desk at) {
        PlayerQuests quests = get(player);
        if (!quests.isActive(id)) {
            return Result.NOT_ACTIVE;
        }
        if (progress(player, id, quest, quests.active().get(id)) < quest.goalFor(id, quests).target()) {
            return Result.NOT_DONE;
        }
        if (!fitsFinalClass(player, quest)) {
            return Result.NOT_AVAILABLE;
        }
        if (!atDesk(quest, player, at)) {
            return Result.TALK_TO_GIVER;
        }

        player.setData(ModAttachments.PLAYER_QUESTS, quests.complete(id));
        if (reclaimLoans(player, id) > 0) {
            player.displayClientMessage(Component.translatable("message.mitofus.quest_loan_returned", quest.name()), false);
        }
        giveRewards(player, quest);
        quest.classReward().ifPresent(classId -> ClassService.grantClass(player, classId));
        quest.jobReward().ifPresent(form -> ProfessionService.grantLegendary(player, form));
        quest.formReward().ifPresent(formId -> com.orijua.mitofus.feature.form.FormService.grant(player, formId));
        quest.talentReward().ifPresent(reward -> com.orijua.mitofus.feature.combination.LegendService.grantTalent(player, reward.combination(), reward.talent()));
        quest.gradeQuest().ifPresent(grade -> quest.requiredClass().ifPresent(classId -> raiseGrade(player, classId, grade.from())));
        player.displayClientMessage(Component.translatable("message.mitofus.quest_completed", quest.name()), false);
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 0.8f, 1.5f);
        NeoForge.EVENT_BUS.post(new QuestCompletedEvent(player, id));
        return Result.SUCCESS;
    }

    /** The active quests that {@link #restartOnClassChange} would restart if the held branches went from {@code before} to {@code after}. */
    public static List<ResourceLocation> restartedByClassChange(List<Definitions.Entry<QuestDefinition>> all, PlayerQuests quests,
                                                                Set<ResourceLocation> before, Set<ResourceLocation> after) {
        return all.stream()
                .filter(entry -> quests.isActive(entry.id()) && !entry.value().requiredClasses().isEmpty()
                        && entry.value().fitsClasses(before) != entry.value().fitsClasses(after))
                .map(Definitions.Entry::id).toList();
    }

    /**
     * After a branch change: an active quest that needs a set of branches starts its progress again from zero when the player
     * leaves that set and again when they come back, so only progress made while holding it counts. The quest stays in the journal.
     */
    public static void restartOnClassChange(ServerPlayer player, Set<ResourceLocation> before, Set<ResourceLocation> after) {
        PlayerQuests quests = get(player);
        List<ResourceLocation> restart = restartedByClassChange(Definitions.all(player.level(), ModDatapackRegistries.QUEST), quests, before, after);
        for (ResourceLocation id : restart) {
            QuestDefinition quest = Definitions.get(player.level(), ModDatapackRegistries.QUEST, id).orElseThrow();
            quests = quests.accept(id, quest.goalFor(id, quests).startingValue(player.getData(ModAttachments.PLAYER_COUNTERS), ProgressionService.get(player)));
            if (!quest.fitsClasses(after)) {
                player.displayClientMessage(Component.translatable("message.mitofus.quest_class_reset", quest.name()), false);
            }
        }
        if (!restart.isEmpty()) {
            player.setData(ModAttachments.PLAYER_QUESTS, quests);
        }
    }
}
