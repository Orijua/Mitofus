package com.orijua.mitofus.feature.quest;

import com.orijua.mitofus.feature.progression.ClassSlot;
import net.minecraft.resources.ResourceLocation;

import java.util.Collection;
import java.util.Optional;

/**
 * Pure rules of when a class grade quest can be taken: the class is in a slot at the quest's grade, the class level reaches the next
 * grade, the whole talent tree that can be bought at this grade is owned, and a profession's variant asks for that mastery.
 */
public final class GradeQuestRules {
    private GradeQuestRules() {
    }

    /** Why a grade quest can or cannot be taken now; the first thing that stops it. */
    public enum Check { OK, NO_CLASS, WRONG_GRADE, WRONG_JOB, LEVEL_TOO_LOW, TREE_INCOMPLETE }

    /**
     * @param slot            the slot that holds the quest's class, if any
     * @param treeComplete    the slot owns every node it can buy at its grade
     * @param masteries       the professions the player has mastered: each opens its own variant, beside the generic quest
     */
    public static Check check(GradeQuest quest, Optional<ClassSlot> slot, boolean treeComplete,
                              Collection<ResourceLocation> masteries) {
        if (slot.isEmpty()) {
            return Check.NO_CLASS;
        }
        if (slot.get().grade() != quest.from()) {
            return Check.WRONG_GRADE;
        }
        if (quest.job().filter(job -> !masteries.contains(job)).isPresent()) {
            return Check.WRONG_JOB;
        }
        // The last grade has no next one to rank up to, but its own quest opens at the level the grade ends.
        boolean levelReached = quest.from().next().isPresent() ? quest.from().canRankUp(slot.get().classLevel())
                : slot.get().classLevel() >= quest.from().levelToRankUp();
        if (!levelReached) {
            return Check.LEVEL_TOO_LOW;
        }
        return treeComplete ? Check.OK : Check.TREE_INCOMPLETE;
    }

    /** Whether the quest is one the player is meant to see for their class, grade and masteries, whatever their level or tree. */
    public static boolean isForPlayer(Check check) {
        return check != Check.NO_CLASS && check != Check.WRONG_GRADE && check != Check.WRONG_JOB;
    }
}
