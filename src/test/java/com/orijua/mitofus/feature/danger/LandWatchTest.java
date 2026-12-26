package com.orijua.mitofus.feature.danger;

import com.orijua.mitofus.core.config.DangerNoticeBalance;
import com.orijua.mitofus.core.config.OutsideBalance.LevelRange;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** When the notice comes and when it stays quiet, with the clock passed in (seconds here, ticks in the rule). */
class LandWatchTest {
    private static final LevelRange STARTER = new LevelRange(1, 5);
    private static final LevelRange ORDINARY = new LevelRange(6, 12);
    private static final LevelRange ROUGH = new LevelRange(13, 20);

    private final LandWatch watch = new LandWatch();

    private LandDanger at(LevelRange land, int level, double second) {
        return watch.check(land, level, Math.round(second * 20), DangerNoticeBalance.DEFAULT);
    }

    /** Enters {@code land} at {@code second} and returns the answer three seconds later. */
    private LandDanger enter(LevelRange land, int level, double second) {
        assertEquals(LandDanger.NONE, at(land, level, second));
        return at(land, level, second + 3);
    }

    @Test
    void theNoticeComesAfterThreeSecondsAndOnlyOnce() {
        assertEquals(LandDanger.NONE, at(ORDINARY, 1, 0));
        assertEquals(LandDanger.NONE, at(ORDINARY, 1, 2.95));
        assertEquals(LandDanger.RED, at(ORDINARY, 1, 3));
        for (int second = 4; second < 1000; second++) {
            assertEquals(LandDanger.NONE, at(ORDINARY, 1, second), "staying in the land says nothing more");
        }
    }

    @Test
    void aBorderCrossedForLessThanThreeSecondsSaysNothing() {
        for (int second = 0; second < 60; second += 4) {
            assertEquals(LandDanger.NONE, at(ORDINARY, 1, second));
            assertEquals(LandDanger.NONE, at(ORDINARY, 1, second + 2));
            assertEquals(LandDanger.NONE, at(STARTER, 1, second + 3));
        }
    }

    @Test
    void theSameRangeWaitsFiveMinutesFromItsNotice() {
        assertEquals(LandDanger.RED, enter(ORDINARY, 1, 0));
        at(STARTER, 1, 10);
        assertEquals(LandDanger.NONE, enter(ORDINARY, 1, 299.95), "3 s after entering is 302.95 s, one tick short of 5 minutes");
        assertEquals(LandDanger.NONE, at(ORDINARY, 1, 400), "that entry was settled, so it does not warn late");
        at(STARTER, 1, 401);
        assertEquals(LandDanger.RED, enter(ORDINARY, 1, 402));
    }

    @Test
    void fiveMinutesToTheTickWarnsAgain() {
        assertEquals(LandDanger.RED, enter(ORDINARY, 1, 0));
        at(STARTER, 1, 10);
        assertEquals(LandDanger.RED, enter(ORDINARY, 1, 300));
    }

    @Test
    void aHigherRangeWarnsAgainAtOnce() {
        assertEquals(LandDanger.AMBER, enter(ORDINARY, 5, 0));
        assertEquals(LandDanger.RED, enter(ROUGH, 5, 4));
        assertEquals(LandDanger.NONE, enter(ORDINARY, 5, 10), "both ranges are remembered");
        assertEquals(LandDanger.NONE, enter(ROUGH, 5, 20));
    }

    @Test
    void arrivingCountsAsEnteringButKeepsTheMemory() {
        assertEquals(LandDanger.RED, enter(ORDINARY, 1, 0));
        watch.leave();
        assertEquals(LandDanger.NONE, enter(ORDINARY, 1, 100));
        watch.leave();
        assertEquals(LandDanger.NONE, at(ORDINARY, 1, 400));
        assertEquals(LandDanger.NONE, at(ORDINARY, 1, 402));
        assertEquals(LandDanger.RED, at(ORDINARY, 1, 403));
    }

    /** The land is asked again every second until it warns, so a new level or a reloaded table counts from the next check. */
    @Test
    void theNextCheckUsesTheLevelAndTheNumbersOfThatMoment() {
        assertEquals(LandDanger.NONE, enter(ORDINARY, 6, 0));
        assertEquals(LandDanger.AMBER, at(ORDINARY, 5, 4));

        LandWatch other = new LandWatch();
        DangerNoticeBalance strict = new DangerNoticeBalance(0, 0, 100, 0, 0, 300);
        assertEquals(LandDanger.NONE, other.check(ORDINARY, 8, 0, DangerNoticeBalance.DEFAULT));
        assertEquals(LandDanger.AMBER, other.check(ORDINARY, 8, 20, strict));
    }
}
