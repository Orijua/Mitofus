package com.orijua.mitofus.feature.vrhelmet;

import net.minecraft.core.BlockPos;

import java.util.Optional;

/**
 * The pure rules of the helmet (own design: the portal is the way into Mitofus and the helmet crosses without one, Mitofus-docs#1000).
 */
public final class VrHelmetRules {
    private VrHelmetRules() {
    }

    /** Where a trip into Mitofus lands. */
    public enum Source { LAST_SAVE, COVADONGA }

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
     * Whether the helmet connects to Mitofus from where the player is: the basic helmet from the overworld only, the
     * attuned helmet from any dimension of the real world (the Nether, the End and other mods' dimensions too).
     */
    public static boolean connectsFrom(boolean inOverworld, boolean attuned) {
        return inOverworld || attuned;
    }

    /**
     * Whether a trip between dimensions is cancelled: the real world and Mitofus are separate worlds, and the only ways
     * across are a portal to Mitofus, the helmet and the debug goto, which are {@code allowed}.
     */
    public static boolean crossingBlocked(boolean fromMitofus, boolean toMitofus, boolean allowed) {
        return fromMitofus != toMitofus && !allowed;
    }
}
