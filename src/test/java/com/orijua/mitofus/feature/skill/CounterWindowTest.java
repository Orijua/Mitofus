package com.orijua.mitofus.feature.skill;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The counter window is open for exactly its length: from the block tick up to, not including, the closing tick. */
class CounterWindowTest {
    @Test
    void openFromTheBlockUntilTheLastTick() {
        long blockedAt = 1000;
        long closesAt = blockedAt + 30;
        assertTrue(CounterWindow.isOpen(blockedAt, closesAt), "open on the block tick");
        assertTrue(CounterWindow.isOpen(closesAt - 1, closesAt), "open on its last tick");
        assertFalse(CounterWindow.isOpen(closesAt, closesAt), "closed once its length has passed");
        assertFalse(CounterWindow.isOpen(closesAt + 100, closesAt), "and stays closed");
    }
}
