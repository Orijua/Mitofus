package com.orijua.mitofus.feature.accessory;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SeparationRulesTest {
    private static final int WINDOW = 100; // 5 s

    @Test
    void aHitSoonAfterTheEnemyLeftItsGroupIsASeparation() {
        assertTrue(SeparationRules.separated(1_000, 1_000, false, WINDOW));
        assertTrue(SeparationRules.separated(1_100, 1_000, false, WINDOW));
    }

    @Test
    void anEnemyThatWasAlwaysAloneOrLeftTooLongAgoIsNot() {
        assertFalse(SeparationRules.separated(1_000, SeparationRules.NEVER, false, WINDOW));
        assertFalse(SeparationRules.separated(1_101, 1_000, false, WINDOW));
    }

    @Test
    void anEnemyThatAlreadyGaveABurstDoesNotGiveAnother() {
        assertFalse(SeparationRules.separated(1_010, 1_000, true, WINDOW));
    }

    @Test
    void theCooldownEndsAtItsTick() {
        assertFalse(SeparationRules.coolingDown(500, 0));
        assertTrue(SeparationRules.coolingDown(699, 700));
        assertFalse(SeparationRules.coolingDown(700, 700));
    }
}
