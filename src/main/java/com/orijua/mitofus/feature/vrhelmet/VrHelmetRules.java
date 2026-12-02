package com.orijua.mitofus.feature.vrhelmet;

import com.orijua.mitofus.core.config.RuleBalance;
import net.minecraft.core.BlockPos;

import java.util.Optional;

/**
 * The pure rules of the VR helmet (own design: the helmet is how Mitofus is entered and left; the
 * waiting time and the spawn rules below are the mod's adaptation to Minecraft).
 */
public final class VrHelmetRules {
    /** Lying down and connecting takes 3 seconds (the default of {@code RuleBalance.connectSeconds}). */
    public static final int CONNECT_TICKS = 60;
    /** How far the player may get from the VR helmet while connecting before it is cancelled. */
    public static final double MAX_DISTANCE = 3.0;
    /**
     * How far the player may move (3D, measured from where the wait or countdown began, not tick to tick) and still
     * count as standing still.
     */
    public static final double STILL_TOLERANCE = 0.5;

    private VrHelmetRules() {
    }

    /** Where a connection lands. */
    public enum Source { RESIDENCE, LAST_SAVE, COVADONGA }

    public record Spawn(BlockPos pos, Source source) {
    }

    /**
     * Where the player appears in Mitofus: where they last disconnected, or, the first time (or if that is not known),
     * Covadonga's plaza. Empty if the world has neither (an old world without the Mitofus sites).
     */
    public static Optional<Spawn> spawn(Optional<BlockPos> lastSave, Optional<BlockPos> covadonga) {
        if (lastSave.isPresent()) {
            return Optional.of(new Spawn(lastSave.get(), Source.LAST_SAVE));
        }
        return covadonga.map(pos -> new Spawn(pos, Source.COVADONGA));
    }

    /**
     * Where the player reappears after dying in Mitofus: at their residence if they have one, otherwise as a connection does. Nobody has a residence
     * yet: the point is the seam where a chosen return point will plug in.
     */
    public static Optional<Spawn> deathSpawn(Optional<BlockPos> residence, Optional<BlockPos> lastSave, Optional<BlockPos> covadonga) {
        if (residence.isPresent()) {
            return Optional.of(new Spawn(residence.get(), Source.RESIDENCE));
        }
        return spawn(lastSave, covadonga);
    }

    /** Whether the saved state agrees with where the player is. */
    public enum Coherence { OK, CONNECTED_OUTSIDE, DISCONNECTED_INSIDE }

    /** OK: connected and in Mitofus, or disconnected and outside it. */
    public static Coherence coherence(VrHelmetState state, boolean inMitofus) {
        if (state.isConnected()) {
            return inMitofus ? Coherence.OK : Coherence.CONNECTED_OUTSIDE;
        }
        return inMitofus ? Coherence.DISCONNECTED_INSIDE : Coherence.OK;
    }

    /**
     * Whether a trip between dimensions is cancelled: the real world and Mitofus are separate worlds, and the only ways
     * across are the VR helmet (connect/disconnect) and the debug goto, which are {@code allowed}.
     */
    public static boolean crossingBlocked(boolean fromMitofus, boolean toMitofus, boolean allowed) {
        return fromMitofus != toMitofus && !allowed;
    }

    /** Whether the player is still close enough to the VR helmet to keep connecting. */
    public static boolean inReach(double distanceSquared) {
        double max = RuleBalance.current().maxDistance();
        return distanceSquared <= max * max;
    }

    /**
     * Whether the player stayed still: the squared 3D distance from where they started is within {@link #STILL_TOLERANCE}.
     * Turning the camera does not count as moving; NaN counts as moved.
     */
    public static boolean stayedStill(double distanceSquared) {
        double tolerance = RuleBalance.current().stillTolerance();
        return distanceSquared <= tolerance * tolerance;
    }
}
