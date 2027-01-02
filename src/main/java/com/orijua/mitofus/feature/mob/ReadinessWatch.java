package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.core.config.BossBalance;
import org.jetbrains.annotations.Nullable;

/**
 * When one player is told the state of a stone: once on coming near, and again when it really changes while they stay. A visit
 * starts inside the information radius and ends beyond the larger distance, so walking along the edge repeats nothing.
 */
public final class ReadinessWatch {
    /** How the encounter's own messages (the tremble, the rising) stand at a check: they always come first. */
    public enum Warning {
        /** None on the screen. */
        NONE,
        /** The ground trembles at this very check: whoever is near has just been told that the encounter starts. */
        TREMBLES_NOW,
        /** One of them is still on the screen. */
        ON_SCREEN
    }

    private boolean visiting;
    private @Nullable StoneReadiness known;
    private long quietUntil = Long.MIN_VALUE;

    /** One check at game time {@code now}, {@code distance} blocks from the stone. Returns the state to tell, or null for silence. */
    public @Nullable StoneReadiness check(double distance, StoneReadiness state, Warning warning, long now, BossBalance.Readiness numbers) {
        if (distance > (visiting ? numbers.againRadius() : numbers.radius())) {
            leave();
            return null;
        }
        visiting = true;
        if (warning == Warning.TREMBLES_NOW) {
            known = StoneReadiness.UNDERWAY;
            return null;
        }
        if (warning == Warning.ON_SCREEN || state == known || now < quietUntil) {
            return null;
        }
        known = state;
        quietUntil = now + numbers.secondsBetween() * 20L;
        return state;
    }

    /** The visit is over: the next one tells the state again, still no sooner than the shortest time between messages. */
    public void leave() {
        visiting = false;
        known = null;
    }
}
