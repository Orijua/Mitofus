package com.orijua.mitofus.feature.quest;

import com.orijua.mitofus.feature.progression.ClassGrade;
import com.orijua.mitofus.feature.progression.ClassSlot;
import com.orijua.mitofus.feature.quest.GradeGuidance.Trial;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GradeGuidanceTest {
    private static final String TIP = "screen.mitofus.grade_tip.";

    private static ClassSlot slot(int level, ClassGrade grade) {
        return new ClassSlot(0, ResourceLocation.fromNamespaceAndPath("test", "swordsman"), level, 0, grade);
    }

    /** The translation keys of the hover under its first line, without their common start. */
    private static List<String> keys(ClassSlot slot, int talentsLeft, Trial trial, boolean place) {
        boolean quest = trial == Trial.OPEN || trial == Trial.ACTIVE || trial == Trial.DONE;
        return new GradeGuidance(slot, talentsLeft, trial, quest ? Optional.of(Component.literal("Trial")) : Optional.empty(),
                place ? Optional.of(Component.translatable(TIP + "giver")) : Optional.empty())
                .tooltip(Component.literal("Swordsman")).stream().skip(1)
                .flatMap(line -> Stream.concat(Stream.of(line), line.getSiblings().stream()))
                .filter(part -> part.getContents() instanceof TranslatableContents)
                .map(part -> ((TranslatableContents) part.getContents()).getKey().substring(TIP.length())).toList();
    }

    @Test
    void theTrialIsNotYetWhileTheLevelOrTheTalentsAreMissing() {
        assertEquals(Trial.NOT_YET, GradeGuidance.trial(slot(99, ClassGrade.APPRENTICE), 0, false, false, false));
        assertEquals(Trial.NOT_YET, GradeGuidance.trial(slot(100, ClassGrade.APPRENTICE), 1, false, false, false));
        assertEquals(Trial.NOT_YET, GradeGuidance.trial(slot(199, ClassGrade.ADEPT), 0, false, false, false));
    }

    @Test
    void reachingTheConditionsNeverClaimsATrialThatIsNotOpen() {
        assertEquals(Trial.NONE_OPEN, GradeGuidance.trial(slot(100, ClassGrade.APPRENTICE), 0, false, false, false));
        assertEquals(Trial.OPEN, GradeGuidance.trial(slot(100, ClassGrade.APPRENTICE), 0, true, false, false));
    }

    @Test
    void aTakenTrialComesFirst() {
        assertEquals(Trial.ACTIVE, GradeGuidance.trial(slot(100, ClassGrade.APPRENTICE), 3, false, true, false));
        assertEquals(Trial.DONE, GradeGuidance.trial(slot(100, ClassGrade.APPRENTICE), 0, false, true, true));
    }

    @Test
    void theHoverListsOnlyWhatIsMissing() {
        assertEquals(List.of("next", "class_level", "talents", "then_trial"), keys(slot(82, ClassGrade.APPRENTICE), 3, Trial.NOT_YET, false));
        assertEquals(List.of("next", "class_level", "then_trial"), keys(slot(82, ClassGrade.APPRENTICE), 0, Trial.NOT_YET, false));
        assertEquals(List.of("next", "class_level", "none_open"), keys(slot(100, ClassGrade.APPRENTICE), 0, Trial.NONE_OPEN, false));
    }

    @Test
    void theHoverPointsToTheGiverOnlyWhenThereIsSomethingToDoThere() {
        ClassSlot ready = slot(100, ClassGrade.APPRENTICE);
        assertEquals(List.of("next", "class_level", "open", "giver"), keys(ready, 0, Trial.OPEN, true));
        assertEquals(List.of("next", "class_level", "active", "quests_tab"), keys(ready, 0, Trial.ACTIVE, true));
        assertEquals(List.of("next", "class_level", "done", "giver"), keys(ready, 0, Trial.DONE, true));
        assertEquals(List.of("next", "class_level", "done", "quests_tab"), keys(ready, 0, Trial.DONE, false));
    }

    @Test
    void theHighestGradeAnnouncesNoOther() {
        assertEquals(List.of("highest"), keys(slot(450, ClassGrade.GRAND_MASTER), 4, Trial.NOT_YET, false));
        assertEquals(List.of("highest"), keys(slot(500, ClassGrade.GRAND_MASTER), 0, Trial.NONE_OPEN, false));
        assertEquals(List.of("highest", "open", "separate", "giver"), keys(slot(500, ClassGrade.GRAND_MASTER), 0, Trial.OPEN, true));
    }
}
