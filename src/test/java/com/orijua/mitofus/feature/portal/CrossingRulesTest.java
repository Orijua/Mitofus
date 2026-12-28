package com.orijua.mitofus.feature.portal;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CrossingRulesTest {
    @Test
    void theLightCoversEverythingWhenTheServerCrosses() {
        float charge = 0;
        int last = -1;
        for (int tick = 0; tick < 40; tick++) {
            charge = CrossingRules.charge(charge, 40);
            int frame = CrossingRules.closingFrame(charge);
            assertTrue(frame >= last && frame <= CrossingRules.CLOSING_FRAMES, "it only closes");
            last = frame;
        }
        assertTrue(charge > 0.99f, "after 40 ticks: " + charge);
    }

    @Test
    void steppingOutTakesItBack() {
        assertTrue(CrossingRules.charge(0.5f, 0) < 0.5f);
        assertEquals(0f, CrossingRules.charge(0.01f, 0));
        assertEquals(-1, CrossingRules.closingFrame(0f), "nothing drawn");
    }

    @Test
    void itOpensFromEverythingToNothing() {
        assertEquals(CrossingRules.CLOSING_FRAMES, CrossingRules.openingFrame(CrossingRules.OPENING_TICKS));
        assertEquals(-1, CrossingRules.openingFrame(0));
    }
}
