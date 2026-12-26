package com.orijua.mitofus.feature.bestiary;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.BestiaryBalance;
import com.orijua.mitofus.feature.progression.ClassSlot;
import com.orijua.mitofus.feature.progression.PlayerClasses;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ThreatTest {
    private static void assertBands(int reference, int lastWeak, int lastEven, int lastHard) {
        assertEquals(Threat.WEAK, of(lastWeak, reference));
        assertEquals(Threat.EVEN, of(lastWeak + 1, reference));
        assertEquals(Threat.EVEN, of(lastEven, reference));
        assertEquals(Threat.HARD, of(lastEven + 1, reference));
        assertEquals(Threat.HARD, of(lastHard, reference));
        assertEquals(Threat.VERY_HARD, of(lastHard + 1, reference));
    }

    private static Threat of(int level, int reference) {
        return Threat.of(level, reference, BestiaryBalance.DEFAULT);
    }

    /** The two examples of the approved design, at both sides of every edge. */
    @Test
    void bandsChangeAtTheApprovedLevels() {
        assertBands(20, 16, 23, 26);
        assertBands(200, 189, 210, 240);
    }

    @Test
    void marginsRoundDown() {
        // 5 % of 79 is 3.95 and 20 % is 15.8.
        assertBands(79, 75, 82, 94);
        assertBands(80, 75, 84, 96);
    }

    @Test
    void twoViewersSeeTheSameCreatureDifferently() {
        assertEquals(Threat.HARD, of(25, 20));
        assertEquals(Threat.WEAK, of(25, 30));
    }

    @Test
    void withNoClassThereIsNothingToCompareWith() {
        assertEquals(0, Threat.highestClassLevel(PlayerClasses.DEFAULT));
        assertEquals(Threat.UNKNOWN, of(1, 0));
        assertEquals(Threat.UNKNOWN, of(300, 0));
    }

    /** The reference is the highest level of any branch, so setting one aside does not move the band. */
    @Test
    void theHighestBranchCountsEvenWhenSetAside() {
        ClassSlot low = ClassSlot.fresh(0, Mitofus.id("archer")).withProgress(12, 0);
        ClassSlot high = ClassSlot.fresh(1, Mitofus.id("mage")).withProgress(40, 0);
        PlayerClasses both = PlayerClasses.DEFAULT.withSlot(low).withSlot(high);
        assertEquals(40, Threat.highestClassLevel(both));
        assertEquals(40, Threat.highestClassLevel(PlayerClasses.DEFAULT.withSlot(low).withDormant(List.of(high))));
    }
}
