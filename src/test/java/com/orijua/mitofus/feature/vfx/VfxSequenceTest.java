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

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VfxSequenceTest {
    private static final ResourceLocation CUE = ResourceLocation.fromNamespaceAndPath("mitofus", "charge");

    @Test
    void aRepeatingBeatPlaysEveryStepUntilItsEnd() {
        VfxCue.Beat charge = new VfxCue.Beat(0, CUE, 3, 32, 2f);
        List<Integer> ticks = new ArrayList<>();
        for (int tick = 0; tick < 40; tick++) {
            if (charge.playsAt(tick)) {
                ticks.add(tick);
            }
        }
        assertEquals(List.of(0, 3, 6, 9, 12, 15, 18, 21, 24, 27, 30), ticks);
    }

    @Test
    void aSingleBeatPlaysOnce() {
        VfxCue.Beat burst = new VfxCue.Beat(32, CUE, 0, 0, 1f);
        assertTrue(burst.playsAt(32));
        assertFalse(burst.playsAt(31));
        assertFalse(burst.playsAt(35));
    }

    @Test
    void theLastBeatIsTheBurstAndBeatsMustFitTheSequence() {
        var ok = VfxCue.Sequence.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
                "{\"ticks\": 40, \"camera\": true, \"beats\": [{\"cue\": \"mitofus:a\", \"every\": 3, \"until\": 32}, {\"at\": 32, \"cue\": \"mitofus:b\"}]}"));
        assertEquals(32, ok.getOrThrow().lastBeat());
        assertTrue(VfxCue.Sequence.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
                "{\"ticks\": 20, \"beats\": [{\"at\": 32, \"cue\": \"mitofus:b\"}]}")).isError());
        assertTrue(VfxCue.Sequence.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"beats\": []}")).isError());
    }
}
