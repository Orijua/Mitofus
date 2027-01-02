package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.core.config.BossBalance.Readiness;
import com.orijua.mitofus.feature.mob.ReadinessWatch.Warning;
import org.junit.jupiter.api.Test;

import static com.orijua.mitofus.feature.mob.StoneReadiness.READY;
import static com.orijua.mitofus.feature.mob.StoneReadiness.RESTING;
import static com.orijua.mitofus.feature.mob.StoneReadiness.UNCERTAIN;
import static com.orijua.mitofus.feature.mob.StoneReadiness.UNDERWAY;
import static com.orijua.mitofus.feature.mob.StoneReadiness.WAITING_FOR_NIGHT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** The state of the field's stone, and when a player is told it. */
class ReadinessWatchTest {
    private static final Readiness D = Readiness.DEFAULT;
    private final ReadinessWatch watch = new ReadinessWatch();

    private StoneReadiness at(double distance, StoneReadiness state, int second) {
        return at(distance, state, Warning.NONE, second);
    }

    private StoneReadiness at(double distance, StoneReadiness state, Warning warning, int second) {
        return watch.check(distance, state, warning, second * 20L, D);
    }

    /** Every combination of what the stone can say, against the approved table. */
    @Test
    void everyStateFollowsTheTable() {
        for (int bits = 0; bits < 32; bits++) {
            boolean warning = (bits & 1) != 0;
            boolean found = (bits & 2) != 0;
            boolean remembered = (bits & 4) != 0;
            boolean resting = (bits & 8) != 0;
            boolean dark = (bits & 16) != 0;
            StoneReadiness expected = warning || found ? UNDERWAY : remembered ? UNCERTAIN : resting ? RESTING : dark ? READY : WAITING_FOR_NIGHT;
            assertEquals(expected, StoneReadiness.of(warning, found, remembered, resting, dark), "case " + bits);
        }
        assertEquals(RESTING, StoneReadiness.of(false, false, false, true, false), "a rest counts before the time of day");
        assertEquals(UNCERTAIN, StoneReadiness.of(false, false, true, false, true), "a boss nobody can find is never ready");
    }

    @Test
    void oncePerVisitWhateverTheStay() {
        assertNull(at(12.1, READY, 0), "not near yet");
        assertEquals(READY, at(12.0, READY, 1));
        for (int second = 2; second < 60; second++) {
            assertNull(at(5.0, READY, second), "once per visit");
        }
    }

    @Test
    void walkingAlongTheEdgeRepeatsNothing() {
        assertEquals(RESTING, at(11.9, RESTING, 0));
        for (int second = 10; second < 60; second += 2) {
            assertNull(at(12.5, RESTING, second));
            assertNull(at(11.5, RESTING, second + 1));
        }
        assertNull(at(16.1, RESTING, 70), "the visit ends");
        assertNull(at(12.5, RESTING, 71), "and the next starts at the information radius");
        assertEquals(RESTING, at(12.0, RESTING, 72));
    }

    @Test
    void aRealChangeIsToldWhileNear() {
        assertEquals(WAITING_FOR_NIGHT, at(10.0, WAITING_FOR_NIGHT, 0));
        assertEquals(READY, at(14.0, READY, 30), "still the same visit");
        assertNull(at(14.0, READY, 60));
    }

    @Test
    void neverTwiceWithinTheShortestTime() {
        assertEquals(WAITING_FOR_NIGHT, at(10.0, WAITING_FOR_NIGHT, 0));
        assertNull(at(10.0, READY, 4), "too soon");
        assertEquals(READY, at(10.0, READY, 5), "told once the time has passed");
        assertNull(at(20.0, READY, 6));
        assertNull(at(10.0, READY, 7), "a quick return waits too");
        assertEquals(READY, at(10.0, READY, 10));
        assertNull(at(10.0, RESTING, 11));
        assertNull(at(10.0, READY, 20), "a change that came and went is no news");
    }

    @Test
    void theWarningComesFirst() {
        assertNull(at(7.0, UNDERWAY, Warning.TREMBLES_NOW, 0));
        assertNull(at(7.0, UNDERWAY, Warning.ON_SCREEN, 1));
        assertNull(at(7.0, UNDERWAY, 10), "the tremble already told it");
        assertEquals(RESTING, at(7.0, RESTING, 60), "the next change is told");
    }

    @Test
    void whoArrivesDuringTheWarningWaitsForIt() {
        assertNull(at(11.0, UNDERWAY, Warning.ON_SCREEN, 1));
        assertEquals(UNDERWAY, at(11.0, UNDERWAY, 3));
    }
}
