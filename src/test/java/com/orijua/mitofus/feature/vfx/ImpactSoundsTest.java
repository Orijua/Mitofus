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
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ImpactSoundsTest {
    private final ImpactSounds sounds = new ImpactSounds();

    private static VfxPayload hit(String cue, int source, double x) {
        return new VfxPayload(Mitofus.id(cue), source, x, 64, 0, 0, 0, 0, 0, (byte) 0, VfxPayload.FLAG_HIT, (byte) 1);
    }

    @Test
    void aCastThatHitsSeveralTargetsSoundsOnceOnTheNearest() {
        VfxPayload nearest = hit("fire_impact", 1, 2);
        for (VfxPayload payload : List.of(hit("fire_impact", 1, 5), nearest, hit("fire_impact", 1, -3))) {
            sounds.add(payload, 0, 64, 0);
        }
        assertEquals(List.of(nearest), sounds.drain());
    }

    @Test
    void otherCastersAndOtherImpactsKeepTheirSound() {
        List<VfxPayload> all = List.of(hit("fire_impact", 1, 2), hit("fire_impact", 2, 2), hit("light_impact", 1, 2));
        all.forEach(payload -> sounds.add(payload, 0, 64, 0));
        assertEquals(all, sounds.drain());
    }

    /** It sounds on the player, so it is no hit event. */
    @Test
    void severalCreaturesSurprisedAtOnceSoundOnce() {
        for (int x = 2; x < 5; x++) {
            VfxPayload sign = new VfxPayload(VfxEvents.SURPRISE_HIT, 1, x, 64, 0, 0, 0, 0, 0, (byte) 0, (byte) 0, (byte) 0, x);
            assertTrue(ImpactSounds.coalesces(sign));
            sounds.add(sign, 0, 64, 0);
        }
        assertEquals(1, sounds.drain().size());
    }

    @Test
    void theNextTickSoundsAgain() {
        VfxPayload payload = hit("steel_impact", 1, 2);
        sounds.add(payload, 0, 64, 0);
        assertEquals(List.of(payload), sounds.drain());
        assertEquals(List.of(), sounds.drain());
        sounds.add(payload, 0, 64, 0);
        assertEquals(List.of(payload), sounds.drain());
    }

    @Test
    void onlyHitsOfTheSharedImpactCuesWait() {
        assertTrue(ImpactSounds.coalesces(hit("steel_impact", 1, 0)));
        for (String cue : List.of("melee_crit", "finisher", "matchup/weak", "matchup/strong_fire", "almond_staff/roots", "tarasca_clank")) {
            assertFalse(ImpactSounds.coalesces(hit(cue, 1, 0)), cue);
        }
        assertFalse(ImpactSounds.coalesces(new VfxPayload(Mitofus.id("steel_impact"), 1, 0, 0, 0, 0, 0, 0, 0, (byte) 0, (byte) 0, (byte) 0)),
                "a cue played around an entity is not a hit");
    }
}
