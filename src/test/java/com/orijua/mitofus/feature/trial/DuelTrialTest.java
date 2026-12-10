package com.orijua.mitofus.feature.trial;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DuelTrialTest {
    @Test
    void theDuelGoesOnUpToTheLimitOfHits() {
        DuelTrial trial = DuelTrial.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow();
        assertEquals(3, trial.maxHitsTaken(), "three hits by default");
        assertTrue(trial.allows(0));
        assertTrue(trial.allows(3));
        assertFalse(trial.allows(4), "the fourth hit ends it");
    }

    @Test
    void theBrazierTrialDefaultsToThree() {
        BrazierTrial trial = BrazierTrial.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{}")).getOrThrow();
        assertEquals(3, trial.count());
    }
}
