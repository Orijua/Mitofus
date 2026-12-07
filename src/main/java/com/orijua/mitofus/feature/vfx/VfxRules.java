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

/** Pure maths of the visual cues, with no Minecraft types so unit tests can reach it. */
public final class VfxRules {
    /** Client intensity setting. The factor is relative to Medium, the default, so Medium draws a cue exactly as written. */
    public enum Intensity {
        OFF(0.0), LOW(25.0 / 60.0), MEDIUM(1.0), HIGH(100.0 / 60.0);

        private final double factor;

        Intensity(double factor) {
            this.factor = factor;
        }

        public double factor() {
            return factor;
        }
    }

    private VfxRules() {
    }

    /**
     * How many particles a layer draws for one emission point.
     *
     * @param count          the layer's count, written for Medium intensity
     * @param essentialCount the minimum drawn whatever the settings (0: not essential)
     * @param secondary      a secondary layer is dropped at Low intensity
     * @param visible        false when the player hides own or other players' effects: only the essential minimum stays
     * @param random         a number in [0, 1) that rounds a fractional count up or down, so the average stays right
     */
    public static int scaledCount(int count, int essentialCount, boolean secondary, Intensity intensity, boolean visible, double random) {
        int essential = Math.min(essentialCount, count);
        if (!visible || intensity == Intensity.OFF || (secondary && intensity == Intensity.LOW)) {
            return essential;
        }
        double scaled = count * intensity.factor();
        int whole = (int) Math.floor(scaled);
        int drawn = random < scaled - whole ? whole + 1 : whole;
        return Math.max(essential, drawn);
    }

    /** Minecraft yaw in degrees for a direction, as {@code Vec3.directionFromRotation} expects it back. */
    public static float yaw(double x, double z) {
        return (float) Math.toDegrees(Math.atan2(-x, z));
    }

    /** Minecraft pitch in degrees for a direction of length one (positive looks down). */
    public static float pitch(double y) {
        return (float) -Math.toDegrees(Math.asin(Math.max(-1.0, Math.min(1.0, y))));
    }

    /** The unit direction of a yaw and a pitch, the same as {@code Vec3.directionFromRotation(pitch, yaw)}. */
    public static double[] direction(float yaw, float pitch) {
        double yawRad = Math.toRadians(yaw);
        double pitchRad = Math.toRadians(pitch);
        double horizontal = Math.cos(pitchRad);
        return new double[]{-Math.sin(yawRad) * horizontal, -Math.sin(pitchRad), Math.cos(yawRad) * horizontal};
    }

    /** Where point {@code index} (from 1) of {@code points} lies along a line of length {@code reach}: evenly spaced, never at either end. */
    public static double lineDistance(int index, int points, double reach) {
        return index * reach / (points + 1);
    }
}
