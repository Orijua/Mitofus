package com.orijua.mitofus.feature.quest;

import com.orijua.mitofus.feature.board.BoardState;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.feature.combination.TalentReward;
import com.orijua.mitofus.feature.quest.goal.Goal;
import com.orijua.mitofus.feature.trial.BrazierTrial;
import com.orijua.mitofus.feature.trial.DuelTrial;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * A quest from data/<namespace>/mitofus/quest/<id>.json: accept it, meet its goal, claim the rewards.
 * {@code form_reward} gives the player that form (see form.FormService) when claimed.
 * {@code required_class} limits who can accept it; {@code class_reward} changes the player's class
 * and {@code job_reward} gives the legendary form of a profession (see ProfessionService) when claimed.
 * {@code requires_quest} chains quests: this one unlocks once that one has been completed.
 * {@code discover_when} makes it a hidden quest: invisible until the player meets that secret goal
 * (counted over their whole life, like titles), then it shows up and can be accepted.
 * {@code giver} is the NPC (entity type) that gives it: such a quest is only accepted, delivered to and claimed at an NPC
 * of that type, from its quest window; the Quests tab lists it with a hint to go and talk to them.
 * {@code loaned_items} are lent on accepting it and taken back (from the inventory) when it is claimed or abandoned.
 * No quest has a deadline, and a quest failed or abandoned can be taken again at once. A quest linked in a chain (it needs
 * another quest, or another needs it) keeps the progress made and goes on from there when taken again;
 * {@code restart_on_abandon} makes it start over instead, like any other quest.
 * {@code grade_quest} makes it a class grade quest: it needs {@code required_class} and raises that class's grade when claimed.
 * {@code accept_skill} is a skill learned on accepting it.
 * {@code required_classes} limits it to players holding all those branches (in any slot order): with a full trio this is
 * a final class. {@code required_level} is the character level needed to accept and claim it. A quest with both
 * {@code required_classes} and {@code form_reward} is the unlock quest of that final class's form (see form.FinalClassAccess).
 * {@code legacy_goal} is the goal the quest had before {@code goal} replaced it: runs accepted before the change keep it, with
 * their stored progress, until claimed or abandoned (see {@link #goalFor}).
 * {@code talent_reward} is a final class talent given when claimed (see combination.LegendService). {@code requires_quests} chains
 * the quest to several others, all of them completed, in any order. {@code duel} and {@code braziers} are the trials a quest can
 * run (see the trial package): a champion called on accepting it, or braziers to light in the Altamira sanctum.
 * {@code board} makes it a commission of Covadonga's public board: while the board stands it is accepted, delivered to and
 * claimed there, and its {@code giver} only stands in for the board while there is none (see board.CommissionBoards). A board
 * quest therefore always names a giver.
 */
public record QuestDefinition(
        Component name,
        Component description,
        Goal goal,
        Optional<ResourceLocation> requiredClass,
        Optional<ResourceLocation> requiresQuest,
        Optional<Goal> discoverWhen,
        int xpReward,
        List<ItemStack> itemRewards,
        Optional<ResourceLocation> classReward,
        Optional<ResourceLocation> jobReward,
        boolean repeatable,
        Optional<EntityType<?>> giver,
        List<ItemStack> loanedItems,
        boolean restartOnAbandon,
        Optional<ResourceLocation> acceptSkill,
        Optional<GradeQuest> gradeQuest,
        Optional<ResourceLocation> formReward,
        List<ResourceLocation> requiredClasses,
        int requiredLevel,
        Optional<Goal> legacyGoal,
        Optional<TalentReward> talentReward,
        List<ResourceLocation> requiresQuests,
        Optional<DuelTrial> duel,
        Optional<BrazierTrial> braziers,
        boolean board) {

    public static final Codec<QuestDefinition> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ComponentSerialization.CODEC.fieldOf("name").forGetter(QuestDefinition::name),
            ComponentSerialization.CODEC.optionalFieldOf("description", Component.empty()).forGetter(QuestDefinition::description),
            Goal.CODEC.fieldOf("goal").forGetter(QuestDefinition::goal),
            ResourceLocation.CODEC.optionalFieldOf("required_class").forGetter(QuestDefinition::requiredClass),
            ResourceLocation.CODEC.optionalFieldOf("requires_quest").forGetter(QuestDefinition::requiresQuest),
            Goal.CODEC.optionalFieldOf("discover_when").forGetter(QuestDefinition::discoverWhen),
            Codec.intRange(0, 1_000_000).optionalFieldOf("xp_reward", 0).forGetter(QuestDefinition::xpReward),
            ItemStack.CODEC.listOf().optionalFieldOf("item_rewards", List.of()).forGetter(QuestDefinition::itemRewards),
            ResourceLocation.CODEC.optionalFieldOf("class_reward").forGetter(QuestDefinition::classReward),
            ResourceLocation.CODEC.optionalFieldOf("job_reward").forGetter(QuestDefinition::jobReward),
            Codec.BOOL.optionalFieldOf("repeatable", false).forGetter(QuestDefinition::repeatable),
            BuiltInRegistries.ENTITY_TYPE.byNameCodec().optionalFieldOf("giver").forGetter(QuestDefinition::giver),
            ItemStack.CODEC.listOf().optionalFieldOf("loaned_items", List.of()).forGetter(QuestDefinition::loanedItems),
            Codec.BOOL.optionalFieldOf("restart_on_abandon", false).forGetter(QuestDefinition::restartOnAbandon),
            Extras.CODEC.forGetter(quest -> new Extras(quest.acceptSkill(), quest.gradeQuest(), quest.formReward(),
                    quest.requiredClasses(), quest.requiredLevel(), quest.legacyGoal(), quest.talentReward(), quest.requiresQuests(),
                    quest.duel(), quest.braziers(), quest.board()))
    ).apply(instance, (name, description, goal, requiredClass, requiresQuest, discoverWhen, xpReward, itemRewards, classReward,
                       jobReward, repeatable, giver, loanedItems, restartOnAbandon, extras) -> new QuestDefinition(name, description, goal,
            requiredClass, requiresQuest, discoverWhen, xpReward, itemRewards, classReward, jobReward, repeatable, giver, loanedItems,
            restartOnAbandon, extras.acceptSkill(), extras.gradeQuest(), extras.formReward(),
            extras.requiredClasses(), extras.requiredLevel(), extras.legacyGoal(), extras.talentReward(), extras.requiresQuests(),
            extras.duel(), extras.braziers(), extras.board())));

    /** The last fields of the JSON, grouped only because a codec takes at most 16 fields; they stay flat in the file. */
    private record Extras(Optional<ResourceLocation> acceptSkill, Optional<GradeQuest> gradeQuest,
                          Optional<ResourceLocation> formReward,
        List<ResourceLocation> requiredClasses,
        int requiredLevel,
        Optional<Goal> legacyGoal,
        Optional<TalentReward> talentReward,
        List<ResourceLocation> requiresQuests,
        Optional<DuelTrial> duel,
        Optional<BrazierTrial> braziers,
        boolean board) {
        static final MapCodec<Extras> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                ResourceLocation.CODEC.optionalFieldOf("accept_skill").forGetter(Extras::acceptSkill),
                GradeQuest.CODEC.optionalFieldOf("grade_quest").forGetter(Extras::gradeQuest),
                ResourceLocation.CODEC.optionalFieldOf("form_reward").forGetter(Extras::formReward),
                ResourceLocation.CODEC.listOf().optionalFieldOf("required_classes", List.of()).forGetter(Extras::requiredClasses),
                Codec.intRange(0, 100_000).optionalFieldOf("required_level", 0).forGetter(Extras::requiredLevel),
                Goal.CODEC.optionalFieldOf("legacy_goal").forGetter(Extras::legacyGoal),
                TalentReward.CODEC.optionalFieldOf("talent_reward").forGetter(Extras::talentReward),
                ResourceLocation.CODEC.listOf().optionalFieldOf("requires_quests", List.of()).forGetter(Extras::requiresQuests),
                DuelTrial.CODEC.optionalFieldOf("duel").forGetter(Extras::duel),
                BrazierTrial.CODEC.optionalFieldOf("braziers").forGetter(Extras::braziers),
                Codec.BOOL.optionalFieldOf("board", false).forGetter(Extras::board)
        ).apply(instance, Extras::new));
    }

    /**
     * The goal of quest {@code id} for this player: its {@code legacy_goal} for a run accepted before the goal changed (active and
     * not marked by {@link PlayerQuests#onCurrentGoal}), otherwise {@code goal}. The stored value of a legacy run is never read
     * with the current goal.
     */
    public Goal goalFor(ResourceLocation id, PlayerQuests quests) {
        return legacyGoal.isPresent() && quests.isActive(id) && !quests.isOnCurrentGoal(id) ? legacyGoal.get() : goal;
    }

    /** No class required, or the player has it in any of their slots ({@code playerClasses}). */
    public boolean allowsClass(Set<ResourceLocation> playerClasses) {
        return requiredClass.isEmpty() || playerClasses.contains(requiredClass.get());
    }

    /** No required branches, or the player holds every one of them ({@code playerClasses}), in any slot order. */
    public boolean fitsClasses(Set<ResourceLocation> playerClasses) {
        return playerClasses.containsAll(requiredClasses);
    }

    /** The class and level requirements of {@code required_classes} and {@code required_level}. */
    public boolean fitsFinalClass(Set<ResourceLocation> playerClasses, int level) {
        return fitsClasses(playerClasses) && level >= requiredLevel;
    }

    /** The unlock quest of a final class's form: it needs a set of branches and gives a form. */
    public boolean isFormUnlock() {
        return !requiredClasses.isEmpty() && formReward.isPresent();
    }

    /** No previous quest in the chain, or the player has completed it (and every one of {@code requires_quests}). */
    public boolean isUnlockedBy(PlayerQuests quests) {
        return requiresQuest.map(quests::isCompleted).orElse(true) && requiresQuests.stream().allMatch(quests::isCompleted);
    }

    public boolean isGivenBy(EntityType<?> type) {
        return giver.isPresent() && giver.get() == type;
    }

    /** A board commission while the board stands: dealt with at the board, not at its giver. */
    public boolean atBoard(BoardState boardState) {
        return board && boardState == BoardState.STANDING;
    }

    /**
     * A board commission while the board is destroyed, or put back but still waiting for the chief to post it: nobody offers
     * it; the giver only takes active ones in.
     */
    public boolean closed(BoardState boardState) {
        return board && (boardState == BoardState.GONE || boardState == BoardState.WAITING);
    }

    /** Whether an NPC of this type deals with it now: its giver, unless the board has taken it ({@link #atBoard}). */
    public boolean isGivenBy(EntityType<?> type, BoardState boardState) {
        return !atBoard(boardState) && isGivenBy(type);
    }

    /** Somewhere it must be dealt with: the board while it stands, or its giver. */
    public boolean hasPlace(BoardState boardState) {
        return atBoard(boardState) || giver.isPresent();
    }

    /**
     * Where to go for it, for the Quests tab: "quest.&lt;namespace&gt;.giver.&lt;npc&gt;" ("Talk to Smith in Covadonga"), or
     * the board's line while the board has it.
     */
    public Optional<Component> giverHint(BoardState boardState) {
        if (atBoard(boardState)) {
            return Optional.of(Component.translatable("quest.mitofus.giver.commission_board"));
        }
        return giver.map(BuiltInRegistries.ENTITY_TYPE::getKey)
                .map(id -> Component.translatable("quest." + id.getNamespace() + ".giver." + id.getPath()));
    }

    public boolean isHidden() {
        return discoverWhen.isPresent();
    }

    /** Visible quests are listed and can be accepted; a hidden one only once {@code quests} has discovered it. */
    public boolean isVisibleTo(ResourceLocation id, PlayerQuests quests) {
        return !isHidden() || quests.isDiscovered(id);
    }
}
