package com.orijua.mitofus.feature.equipment;

import org.junit.jupiter.api.Test;

import static com.orijua.mitofus.feature.equipment.DurabilityLevel.CRITICAL;
import static com.orijua.mitofus.feature.equipment.DurabilityLevel.LOW;
import static com.orijua.mitofus.feature.equipment.DurabilityLevel.NONE;
import static org.junit.jupiter.api.Assertions.assertEquals;

class DurabilityLevelTest {
    private static void assertLeft(DurabilityLevel expected, int left, int max) {
        assertEquals(expected, DurabilityLevel.of(max - left, max), left + " of " + max);
    }

    @Test
    void startsExactlyAtTheLimits() {
        assertLeft(NONE, 26, 100);
        assertLeft(LOW, 25, 100);
        assertLeft(LOW, 11, 100);
        assertLeft(CRITICAL, 10, 100);
        assertLeft(CRITICAL, 0, 100);
    }

    @Test
    void neverRoundsTowardsAWarning() {
        // Iron tools have 250: a quarter is 62.5.
        assertLeft(NONE, 63, 250);
        assertLeft(LOW, 62, 250);
        assertLeft(LOW, 26, 250);
        assertLeft(CRITICAL, 25, 250);
        // A shield has 336: a tenth is 33.6.
        assertLeft(LOW, 34, 336);
        assertLeft(CRITICAL, 33, 336);
    }

    @Test
    void verySmallAndVeryLargeMaximums() {
        assertLeft(NONE, 1, 1);
        assertLeft(CRITICAL, 0, 1);
        assertLeft(NONE, 1, 3);
        assertLeft(LOW, 1, 4);
        assertLeft(LOW, 1, 9);
        assertLeft(CRITICAL, 1, 10);
        assertLeft(NONE, Integer.MAX_VALUE / 2, Integer.MAX_VALUE);
        assertLeft(LOW, Integer.MAX_VALUE / 4, Integer.MAX_VALUE);
        assertLeft(CRITICAL, 1, Integer.MAX_VALUE);
    }

    @Test
    void theSameWearFollowsAMaximumThatChanges() {
        assertEquals(NONE, DurabilityLevel.of(50, 80));
        assertEquals(LOW, DurabilityLevel.of(50, 60));
        assertEquals(CRITICAL, DurabilityLevel.of(50, 40), "more wear than the new maximum");
    }

    @Test
    void undamagedOrUnreadableSaysNothing() {
        assertEquals(NONE, DurabilityLevel.of(0, 100));
        assertEquals(NONE, DurabilityLevel.of(-5, 100));
        assertEquals(NONE, DurabilityLevel.of(5, 0));
        assertEquals(NONE, DurabilityLevel.of(5, -1));
    }
}
