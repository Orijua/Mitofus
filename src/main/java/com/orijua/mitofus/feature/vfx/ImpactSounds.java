/*
 * SPDX-License-Identifier: MPL-2.0
 * Copyright (c) 2026 Orijua
 *
 * This Source Code Form is subject to the terms of the
 * Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file,
 * You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.orijua.mitofus.feature.vfx;

import com.orijua.mitofus.Mitofus;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The impact sounds waiting for the end of a client tick. A cast that hits several targets sends one event per confirmed hit
 * and each one shows its particles, but its impact sounds once, on the target nearest to the listener. Two casters, or two
 * different impact cues, never silence each other. Presentation only: the server knows nothing of it.
 */
public final class ImpactSounds {
    /** The impact cues the skills share, by family; every other hit cue sounds at once and on each target, except the surprise sign, which also waits. */
    public static final Set<ResourceLocation> CUES = Stream.of("steel_impact", "steel_impact_strong", "big_impact",
            "fire_impact", "fire_big_impact", "water_impact", "water_big_impact", "earth_impact", "earth_big_impact",
            "lightning_impact", "lightning_big_impact", "light_impact", "light_big_impact", "shadow_impact", "shadow_big_impact")
            .map(Mitofus::id).collect(Collectors.toUnmodifiableSet());

    private record Key(int source, ResourceLocation cue) {
    }

    private record Nearest(VfxPayload payload, double distanceSqr) {
    }

    private final Map<Key, Nearest> waiting = new LinkedHashMap<>();

    /** Whether the sounds of this event wait here instead of playing at once. */
    public static boolean coalesces(VfxPayload payload) {
        return payload.cue().equals(VfxEvents.SURPRISE_HIT) || (payload.flags() & VfxPayload.FLAG_HIT) != 0 && CUES.contains(payload.cue());
    }

    /** Keeps the event if it is the nearest to the listener at {@code x, y, z} of its caster and cue so far. */
    public void add(VfxPayload payload, double x, double y, double z) {
        double dx = payload.x() - x;
        double dy = payload.y() - y;
        double dz = payload.z() - z;
        waiting.merge(new Key(payload.source(), payload.cue()), new Nearest(payload, dx * dx + dy * dy + dz * dz),
                (kept, next) -> next.distanceSqr < kept.distanceSqr ? next : kept);
    }

    /** The events to sound now, one per caster and cue; the next tick starts empty. */
    public List<VfxPayload> drain() {
        if (waiting.isEmpty()) {
            return List.of();
        }
        List<VfxPayload> sounding = waiting.values().stream().map(Nearest::payload).toList();
        waiting.clear();
        return sounding;
    }
}
