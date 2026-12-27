package com.orijua.mitofus.feature.effect;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SurpriseHitsTest {
    private static final int WAIT = 200;
    private final UUID player = UUID.randomUUID();
    private final UUID cow = UUID.randomUUID();

    @Test
    void theSignWaitsOnEachCreatureAndForEachPlayer() {
        assertTrue(SurpriseHits.shows(player, cow, 100, WAIT));
        assertFalse(SurpriseHits.shows(player, cow, 299, WAIT), "still waiting");
        assertTrue(SurpriseHits.shows(player, UUID.randomUUID(), 299, WAIT), "another creature");
        assertTrue(SurpriseHits.shows(UUID.randomUUID(), cow, 299, WAIT), "another player");
        assertTrue(SurpriseHits.shows(player, cow, 300, WAIT), "a quiet hit did not restart the wait");
        assertFalse(SurpriseHits.shows(player, cow, 301, WAIT), "the wait started again");
    }

    @Test
    void noWaitShowsEveryHit() {
        assertTrue(SurpriseHits.shows(player, cow, 100, 0));
        assertTrue(SurpriseHits.shows(player, cow, 100, 0));
    }

    @Test
    void forgettingAPlayerLeavesNothing() {
        SurpriseHits.shows(player, cow, 100, WAIT);
        SurpriseHits.forget(player);
        assertFalse(SurpriseHits.remembers(player));
    }
}
