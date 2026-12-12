package com.orijua.mitofus.feature.form;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

import java.util.Optional;

/**
 * Shows the elemental matchup of a hit that landed: a strong hit plays its element's {@code strong_hit} cue on the target,
 * a weak hit plays {@link #WEAK}, a neutral hit nothing extra. Visual only; the damage was already decided.
 */
public final class MatchupCues {
    /** The cue of a weak hit, whatever the element: a cracked chevron that sinks and a dull clank. */
    public static final ResourceLocation WEAK = Mitofus.id("matchup/weak");

    private MatchupCues() {
    }

    /** After a hit of {@code element} from {@code attacker} landed on {@code target} with the matchup {@code multiplier}. */
    public static void hit(ServerLevel level, Entity attacker, Entity target, Optional<ResourceLocation> element, double multiplier) {
        cue(level, element, multiplier).ifPresent(cue -> VfxEvents.on(attacker, cue, target));
    }

    /** The cue a hit with this matchup shows, if any. */
    public static Optional<ResourceLocation> cue(ServerLevel level, Optional<ResourceLocation> element, double multiplier) {
        if (element.isEmpty() || multiplier == 1.0) {
            return Optional.empty();
        }
        if (multiplier < 1.0) {
            return Optional.of(WEAK);
        }
        return Definitions.get(level, ModDatapackRegistries.ELEMENT_TYPE, element.get())
                .flatMap(type -> type.vfx().strongHit());
    }
}
