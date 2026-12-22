package com.orijua.mitofus.feature.woodcutting;

import com.orijua.mitofus.core.config.WoodcuttingBalance;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The clock of a cut: each strike once, in its turn, scored by the server's own time. */
class CutTest {
    private static final WoodcuttingBalance.Cutting RHYTHM = WoodcuttingBalance.DEFAULT.cutting();
    private static final int TURN = RHYTHM.strikeTicks();
    private static final int ROUND = 7;

    private static Cut cut(int delay) {
        return new Cut(ROUND, RHYTHM, delay);
    }

    private static void until(Cut cut, int tick) {
        while (cut.ticks() < tick) {
            cut.tick();
        }
    }

    @Test
    void threeStrikesOnTheMarkArePerfect() {
        Cut cut = cut(0);
        for (int strike = 0; strike < RHYTHM.strikes(); strike++) {
            assertFalse(cut.finished());
            until(cut, strike * TURN + RHYTHM.hitAt());
            assertTrue(cut.strike(ROUND, strike));
        }
        assertTrue(cut.finished() && !cut.missed());
        assertEquals(1, cut.precision(), 1e-9);
        assertFalse(cut.strike(ROUND, 3) || cut.strike(ROUND, 2), "a finished cut takes nothing more");
    }

    @Test
    void aStrikeIsTakenOnceAndOnlyInItsTurn() {
        Cut cut = cut(0);
        until(cut, RHYTHM.hitAt());
        assertFalse(cut.strike(ROUND + 1, 0), "another cut's");
        assertFalse(cut.strike(ROUND, 1) || cut.strike(ROUND, 2) || cut.strike(ROUND, -1), "out of order");
        assertTrue(cut.strike(ROUND, 0));
        assertFalse(cut.strike(ROUND, 0), "repeated");
        assertFalse(cut.strike(ROUND, 1), "the next one, before its turn");
        assertEquals(1, cut.strikesDone());
        until(cut, TURN);
        assertFalse(cut.strike(ROUND, 0), "the first one again, in the next turn");
        assertTrue(cut.strike(ROUND, 1), "the earliest press of its turn");
        assertEquals(0, cut.lastScore(), "is worth nothing");
    }

    @Test
    void aTurnWithoutAStrikeLosesTheCut() {
        Cut cut = cut(0);
        until(cut, TURN + Cut.LATE_TICKS - 1);
        assertFalse(cut.missed());
        until(cut, TURN + Cut.LATE_TICKS);
        assertTrue(cut.missed());
        assertFalse(cut.strike(ROUND, 0), "too late");

        Cut late = cut(0);
        until(late, TURN + 1);
        assertTrue(late.strike(ROUND, 0), "a hair late is still taken");
        assertEquals(0, late.lastScore());
    }

    @Test
    void aSlowConnectionIsMadeUpForOnlySoFar() {
        int most = RHYTHM.maxDelayTicks();
        Cut slow = cut(most);
        until(slow, RHYTHM.hitAt() + most);
        assertTrue(slow.strike(ROUND, 0));
        assertEquals(1, slow.lastScore());
        Cut slower = cut(1000);
        until(slower, RHYTHM.hitAt() + most + RHYTHM.goodTicks());
        assertTrue(slower.strike(ROUND, 0));
        assertEquals(0, slower.lastScore(), "claiming more lag gives no more time");
        Cut odd = cut(-50);
        until(odd, RHYTHM.hitAt());
        assertTrue(odd.strike(ROUND, 0));
        assertEquals(1, odd.lastScore());
    }

    @Test
    void theScoreFallsEvenlyAwayFromTheMark() {
        for (int away = 0; away <= TURN; away++) {
            double score = RHYTHM.score(RHYTHM.hitAt() + away);
            assertEquals(score, RHYTHM.score(RHYTHM.hitAt() - away), 1e-12, "the same early and late");
            assertTrue(score >= 0 && score <= 1);
            assertEquals(away <= RHYTHM.perfectTicks(), score == 1, "perfect at " + away);
            assertEquals(away >= RHYTHM.goodTicks(), score == 0, "nothing at " + away);
        }
        assertEquals(0, RHYTHM.score(RHYTHM.opensAt()), "a hand that keeps pressing strikes when its turn opens, for nothing");
    }
}
