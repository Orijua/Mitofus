package com.orijua.mitofus.feature.progression;

import com.orijua.mitofus.feature.npc.MasteryStage;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BlacksmithLevelTest {
    @Test
    void theLevelStopsAtTheCapAndKeepsTheXp() {
        int xp = ProgressionRules.smithingXpFor(120) + 5;
        BlacksmithLevel level = BlacksmithLevel.of(xp, 0, 100, true);
        assertEquals(100, level.base());
        assertEquals(xp, level.xp(), "XP past the cap is kept");
        assertTrue(level.maxed());
        assertEquals(0, level.xpInLevel());
        assertEquals(0, level.xpForLevel());
        assertEquals(100, ProgressionRules.blacksmithLevel(xp, 100));
        assertEquals(120, ProgressionRules.blacksmithLevel(xp, 1000));
    }

    @Test
    void theJobBonusAddsOnTopOfTheCap() {
        BlacksmithLevel legendary = BlacksmithLevel.of(ProgressionRules.smithingXpFor(100), 15, 100, true);
        assertEquals(115, legendary.total());
        assertEquals(MasteryStage.MASTER, legendary.stage());
        assertEquals(0, BlacksmithLevel.of(0, -3, 100, true).bonus(), "a negative bonus counts as none");
    }

    @Test
    void theStageFollowsTheLevelWithTheBonus() {
        assertEquals(MasteryStage.BEGINNER, BlacksmithLevel.of(ProgressionRules.smithingXpFor(14), 5, 100, true).stage());
        assertEquals(MasteryStage.INTERMEDIATE, BlacksmithLevel.of(ProgressionRules.smithingXpFor(15), 5, 100, true).stage());
    }

    @Test
    void theXpInsideALevelCountsFromWhereItStarts() {
        BlacksmithLevel level = BlacksmithLevel.of(ProgressionRules.smithingXpFor(10) + 40, 0, 100, true);
        assertEquals(10, level.base());
        assertFalse(level.maxed());
        assertEquals(40, level.xpInLevel());
        assertEquals(ProgressionRules.smithingXpFor(11) - ProgressionRules.smithingXpFor(10), level.xpForLevel());
    }
}
