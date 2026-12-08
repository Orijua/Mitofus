package com.orijua.mitofus.feature.guide;

import com.orijua.mitofus.core.config.GuideBalance;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuideRulesTest {
    private static final GuideBalance EVERY_30S_TEN_TIMES = new GuideBalance(30, 10);

    @Test
    void theHintShowsEveryIntervalForANewPlayer() {
        assertFalse(GuideRules.kHintDue(GuideState.NEW, EVERY_30S_TEN_TIMES, 0), "not on the first tick");
        assertFalse(GuideRules.kHintDue(GuideState.NEW, EVERY_30S_TEN_TIMES, 599), "not before 30 seconds");
        assertTrue(GuideRules.kHintDue(GuideState.NEW, EVERY_30S_TEN_TIMES, 600), "at 30 seconds");
        assertTrue(GuideRules.kHintDue(GuideState.NEW, EVERY_30S_TEN_TIMES, 1200), "and again at 60");
    }

    @Test
    void theHintStopsOnceKWasUsedOrTheHintsRanOut() {
        assertFalse(GuideRules.kHintDue(GuideState.NEW.opened(), EVERY_30S_TEN_TIMES, 600), "K already opened");
        assertFalse(GuideRules.kHintDue(new GuideState(false, 10), EVERY_30S_TEN_TIMES, 600), "ten hints already shown");
        assertTrue(GuideRules.kHintDue(new GuideState(false, 9), EVERY_30S_TEN_TIMES, 600), "the tenth still shows");
        assertFalse(GuideRules.kHintDue(GuideState.NEW, new GuideBalance(30, 0), 600), "0 times turns it off");
    }
}
