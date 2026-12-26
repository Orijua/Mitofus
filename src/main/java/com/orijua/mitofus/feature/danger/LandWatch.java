package com.orijua.mitofus.feature.danger;

import com.orijua.mitofus.core.config.DangerNoticeBalance;
import com.orijua.mitofus.core.config.OutsideBalance.LevelRange;

import java.util.HashMap;
import java.util.Map;

/**
 * What one player is remembered for: the land they stand in, since when, and when each level range was last announced. A land is
 * its level range, so two biomes of the same range are one land. Time is passed in as ticks. Never saved.
 */
final class LandWatch {
    private static final long TICKS_PER_SECOND = 20;

    private LevelRange land;
    private long since;
    /** This stay already had its answer: announced, or kept quiet because the same range was announced a short time ago. */
    private boolean settled;
    private final Map<LevelRange, Long> announced = new HashMap<>();

    /** The player is nowhere that counts: the next check is an entry. What was announced is still remembered. */
    void leave() {
        land = null;
    }

    /** The player stands in {@code here} at {@code now}: the notice to give, or {@link LandDanger#NONE}. */
    LandDanger check(LevelRange here, int playerLevel, long now, DangerNoticeBalance balance) {
        if (!here.equals(land)) {
            land = here;
            since = now;
            settled = false;
        }
        if (settled || now - since < balance.enterSeconds() * TICKS_PER_SECOND) {
            return LandDanger.NONE;
        }
        LandDanger danger = LandDanger.of(here, playerLevel, balance);
        if (danger == LandDanger.NONE) {
            return LandDanger.NONE;
        }
        settled = true;
        Long last = announced.get(here);
        if (last != null && now - last < balance.repeatSeconds() * TICKS_PER_SECOND) {
            return LandDanger.NONE;
        }
        announced.put(here, now);
        return danger;
    }
}
