package com.orijua.mitofus.feature.vrhelmet;

import com.orijua.mitofus.core.config.RuleBalance;
import net.minecraft.core.BlockPos;

import java.util.Optional;

/**
 * The pure rules of the VR helmet (own design: the helmet is how Mitofus is entered and left for now).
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
     * Whether a trip between dimensions is cancelled: the real world and Mitofus are separate worlds, and the only ways
     * across are the helmet and the debug goto, which are {@code allowed}.
     */
    public static boolean crossingBlocked(boolean fromMitofus, boolean toMitofus, boolean allowed) {
        return fromMitofus != toMitofus && !allowed;
    }
}
