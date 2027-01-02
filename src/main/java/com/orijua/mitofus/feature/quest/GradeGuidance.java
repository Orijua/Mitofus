package com.orijua.mitofus.feature.quest;

import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.board.CommissionBoards;
import com.orijua.mitofus.feature.progression.ClassGrade;
import com.orijua.mitofus.feature.progression.ClassSlot;
import com.orijua.mitofus.feature.talent.TalentRules;
import com.orijua.mitofus.feature.talent.TalentService;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * What a held class needs for its next grade, for the Profile. It only reads: the level and talents come from the class, and the grade
 * quest from the same checks the server uses to offer it, so the text never says more than the quest windows do. The client can build it
 * from what it already has.
 *
 * @param talentsLeft the nodes still to buy among those the class's grade allows
 * @param quest       the grade quest {@code trial} is about: only one the player holds or can take now
 * @param place       where that quest is dealt with, if anywhere but the Quests tab
 */
public record GradeGuidance(ClassSlot slot, int talentsLeft, Trial trial, Optional<Component> quest, Optional<Component> place) {
    /**
     * Where the class's grade quest stands. {@code NOT_YET}: the level or the talents are missing. {@code NONE_OPEN}: both are there but
     * the player can take no quest (an undiscovered one is not told apart). {@code DONE}: its goal is met and it waits to be claimed.
     */
    public enum Trial { NOT_YET, NONE_OPEN, OPEN, ACTIVE, DONE }

    /** A quest already taken comes before everything else: taking it needed the level and the talents. */
    static Trial trial(ClassSlot slot, int talentsLeft, boolean open, boolean active, boolean goalMet) {
        if (active) {
            return goalMet ? Trial.DONE : Trial.ACTIVE;
        }
        if (open) {
            return Trial.OPEN;
        }
        return levelReached(slot) && talentsLeft == 0 ? Trial.NONE_OPEN : Trial.NOT_YET;
    }

    private static boolean levelReached(ClassSlot slot) {
        return slot.classLevel() >= slot.grade().levelToRankUp();
    }

    public static GradeGuidance of(Player player, ClassSlot slot) {
        return of(player, slot, Definitions.all(player.level(), ModDatapackRegistries.QUEST));
    }

    /** With the given quests (the loaded ones in play; tests pass their own). */
    public static GradeGuidance of(Player player, ClassSlot slot, List<Definitions.Entry<QuestDefinition>> quests) {
        // The generic quest first: a mastery's variant is never needed.
        List<Definitions.Entry<QuestDefinition>> ofGrade = quests.stream()
                .filter(entry -> entry.value().requiredClass().filter(slot.classId()::equals).isPresent()
                        && entry.value().gradeQuest().filter(grade -> grade.from() == slot.grade()).isPresent())
                .sorted(Comparator.comparing(entry -> entry.value().gradeQuest().orElseThrow().job().isPresent()))
                .toList();
        List<Definitions.Entry<QuestDefinition>> active = ofGrade.stream().filter(entry -> QuestService.get(player).isActive(entry.id())).toList();
        Optional<Definitions.Entry<QuestDefinition>> done = active.stream().filter(entry -> goalMet(player, entry)).findFirst();
        Optional<Definitions.Entry<QuestDefinition>> open = ofGrade.stream()
                .filter(entry -> QuestService.canAccept(player, entry.id(), entry.value())).findFirst();
        int talentsLeft = TalentRules.missing(TalentService.all(player.level()), slot);
        Trial trial = trial(slot, talentsLeft, open.isPresent(), !active.isEmpty(), done.isPresent());
        Optional<QuestDefinition> quest = done.or(() -> active.stream().findFirst()).or(() -> open).map(Definitions.Entry::value);
        return new GradeGuidance(slot, talentsLeft, trial, quest.map(QuestDefinition::name),
                quest.flatMap(found -> found.giverHint(CommissionBoards.state(player.level()))));
    }

    private static boolean goalMet(Player player, Definitions.Entry<QuestDefinition> entry) {
        return QuestService.progress(player, entry.id(), entry.value(), QuestService.get(player).active().get(entry.id()))
                >= QuestService.goal(player, entry.id(), entry.value()).target();
    }

    /** The hover's lines; what is reached has a tick and what is missing a circle, so color is never needed to read it. */
    public List<Component> tooltip(Component className) {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("screen.mitofus.grade_tip.class", className, slot.grade().displayName()).withStyle(ChatFormatting.GOLD));
        Optional<ClassGrade> next = slot.grade().next();
        if (next.isPresent()) {
            lines.add(Component.translatable("screen.mitofus.grade_tip.next", next.get().displayName()));
            lines.add(condition(levelReached(slot), Component.translatable("screen.mitofus.grade_tip.class_level", slot.classLevel(),
                    slot.grade().levelToRankUp())));
        } else {
            lines.add(Component.translatable("screen.mitofus.grade_tip.highest"));
        }
        switch (trial) {
            case NOT_YET -> {
                if (next.isPresent()) {
                    if (talentsLeft > 0) {
                        lines.add(condition(false, Component.translatable("screen.mitofus.grade_tip.talents", talentsLeft)));
                    }
                    lines.add(Component.translatable("screen.mitofus.grade_tip.then_trial").withStyle(ChatFormatting.GRAY));
                }
            }
            case NONE_OPEN -> {
                if (next.isPresent()) {
                    lines.add(Component.translatable("screen.mitofus.grade_tip.none_open").withStyle(ChatFormatting.GRAY));
                }
            }
            case OPEN -> addQuest(lines, "screen.mitofus.grade_tip.open", true);
            case ACTIVE -> addQuest(lines, "screen.mitofus.grade_tip.active", false);
            case DONE -> addQuest(lines, "screen.mitofus.grade_tip.done", true);
        }
        return lines;
    }

    /** The quest and where to go: its giver or board when the player must deal with it there now, else the Quests tab. */
    private void addQuest(List<Component> lines, String key, boolean atPlace) {
        lines.add(Component.translatable(key, quest.orElseThrow()));
        if (slot.grade().next().isEmpty()) {
            lines.add(Component.translatable("screen.mitofus.grade_tip.separate").withStyle(ChatFormatting.GRAY));
        }
        lines.add(place.filter(hint -> atPlace).orElseGet(() -> Component.translatable("screen.mitofus.grade_tip.quests_tab")).copy()
                .withStyle(ChatFormatting.GRAY));
    }

    private static Component condition(boolean met, Component text) {
        return Component.literal(met ? "✔ " : "○ ").append(text).withStyle(met ? ChatFormatting.GREEN : ChatFormatting.WHITE);
    }
}
