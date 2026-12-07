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

import com.orijua.mitofus.feature.vfx.VfxRules.Intensity;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VfxRulesTest {
    private static final double[] RANDOMS = {0.0, 0.25, 0.5, 0.75, 0.999};

    @Test
    void mediumDrawsExactlyTheWrittenCountWhateverTheRandom() {
        // Parity with the server particles a cue replaced: the default settings draw the counts as written.
        for (int count : new int[]{1, 6, 13}) {
            for (double random : RANDOMS) {
                assertEquals(count, VfxRules.scaledCount(count, 0, false, Intensity.MEDIUM, true, random));
            }
        }
    }

    @Test
    void offDrawsNothingButTheEssentialMinimum() {
        assertEquals(0, VfxRules.scaledCount(6, 0, false, Intensity.OFF, true, 0.5));
        assertEquals(2, VfxRules.scaledCount(6, 2, false, Intensity.OFF, true, 0.5));
        assertEquals(2, VfxRules.scaledCount(6, 2, true, Intensity.OFF, true, 0.5));
    }

    @Test
    void hiddenEffectsKeepOnlyTheEssentialMinimum() {
        assertEquals(0, VfxRules.scaledCount(6, 0, false, Intensity.HIGH, false, 0.5));
        assertEquals(1, VfxRules.scaledCount(6, 1, false, Intensity.HIGH, false, 0.5));
    }

    @Test
    void lowDropsSecondaryLayersAndScalesTheRest() {
        assertEquals(0, VfxRules.scaledCount(6, 0, true, Intensity.LOW, true, 0.0));
        // 6 * 25/60 = 2.5: two or three, three half of the time.
        assertEquals(2, VfxRules.scaledCount(6, 0, false, Intensity.LOW, true, 0.75));
        assertEquals(3, VfxRules.scaledCount(6, 0, false, Intensity.LOW, true, 0.25));
        assertEquals(1, VfxRules.scaledCount(6, 1, true, Intensity.LOW, true, 0.0), "the essential minimum survives");
    }

    @Test
    void highDrawsMoreThanMediumAndNeverBelowTheEssentialMinimum() {
        // 6 * 100/60 = 10.
        assertEquals(10, VfxRules.scaledCount(6, 0, false, Intensity.HIGH, true, 0.5));
        assertEquals(1, VfxRules.scaledCount(1, 1, false, Intensity.LOW, true, 0.99));
    }

    @Test
    void yawAndPitchGiveTheDirectionBack() {
        double[][] directions = {{0, 0, 1}, {1, 0, 0}, {-0.6, 0, -0.8}, {0, -1, 0}, {0.48, 0.6, 0.64}};
        for (double[] d : directions) {
            double[] back = VfxRules.direction(VfxRules.yaw(d[0], d[2]), VfxRules.pitch(d[1]));
            for (int i = 0; i < 3; i++) {
                assertEquals(d[i], back[i], 1e-5, "axis " + i + " of " + java.util.Arrays.toString(d));
            }
        }
    }

    @Test
    void minecraftConventions() {
        // Yaw 0 looks south (+Z), yaw 90 looks west (-X); positive pitch looks down.
        assertArrayEquals(new double[]{0, 0, 1}, VfxRules.direction(0, 0), 1e-9);
        assertArrayEquals(new double[]{-1, 0, 0}, VfxRules.direction(90, 0), 1e-9);
        assertTrue(VfxRules.direction(0, 45)[1] < 0);
    }

    @Test
    void lineMatchesTheOldSweepPoints() {
        // The old sweep drew three points at a quarter, a half and three quarters of the reach.
        assertEquals(3.5 / 4, VfxRules.lineDistance(1, 3, 3.5), 1e-12);
        assertEquals(3.5 / 2, VfxRules.lineDistance(2, 3, 3.5), 1e-12);
        assertEquals(3.5 * 3 / 4, VfxRules.lineDistance(3, 3, 3.5), 1e-12);
    }
}
