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

    /**
     * Unit directions across a cone, from the left edge ({@code -cone/2}) to the right edge ({@code +cone/2}), in
     * {@code segments} equal steps. The arc lies in the plane of the look direction and the caster's right-hand side, so it
     * follows yaw and pitch; {@code tiltDegrees} rolls that plane around the look direction (positive lifts the right end),
     * so a level swing is not seen edge-on from the eyes. Looking straight up or down, the right-hand side is -X.
     */
    public static double[][] arcDirections(double lookX, double lookY, double lookZ, double coneDegrees, double tiltDegrees, int segments) {
        double[] look = normalize(lookX, lookY, lookZ);
        double rightX = -look[2];
        double rightZ = look[0];
        double horizontal = Math.sqrt(rightX * rightX + rightZ * rightZ);
        if (horizontal < 1e-6) {
            rightX = -1;
            rightZ = 0;
        } else {
            rightX /= horizontal;
            rightZ /= horizontal;
        }
        // up = right x look: perpendicular to both, pointing up for a level look.
        double upX = -rightZ * look[1];
        double upY = rightZ * look[0] - rightX * look[2];
        double upZ = rightX * look[1];
        double tilt = Math.toRadians(tiltDegrees);
        double sideX = Math.cos(tilt) * rightX + Math.sin(tilt) * upX;
        double sideY = Math.sin(tilt) * upY;
        double sideZ = Math.cos(tilt) * rightZ + Math.sin(tilt) * upZ;
        int steps = Math.max(1, segments);
        double half = Math.toRadians(coneDegrees / 2);
        double[][] directions = new double[steps + 1][];
        for (int i = 0; i <= steps; i++) {
            double angle = -half + 2 * half * i / steps;
            double cos = Math.cos(angle);
            double sin = Math.sin(angle);
            directions[i] = new double[]{cos * look[0] + sin * sideX, cos * look[1] + sin * sideY, cos * look[2] + sin * sideZ};
        }
        return directions;
    }

    /** Segments for a smooth arc: about one every six degrees, at least four. */
    public static int arcSegments(double coneDegrees) {
        return Math.max(4, (int) Math.ceil(coneDegrees / 6.0));
    }

    /**
     * How much of a trail shows at {@code ticks} after the cast: {tail, head} as fractions of its length. The head sweeps
     * from 0 to 1 in {@code duration} ticks; then the tail follows in as many ticks, and the trail is gone.
     */
    public static double[] trailSpan(double ticks, int duration) {
        double t = ticks / Math.max(1, duration);
        return new double[]{Math.clamp(t - 1, 0.0, 1.0), Math.clamp(t, 0.0, 1.0)};
    }

    /** Frames in the sheet of a drawn slash. */
    public static final int SLASH_FRAMES = 18;
    /** A drawn slash is at least this wide, so that a narrow cone still shows a curved cut; its thin tips are what goes past the cone. */
    public static final double SLASH_MIN_ARC = 90;
    private static final double SLASH_START = 0.42;
    private static final double SLASH_END = 0.85;

    /**
     * The frame of a drawn slash at {@code ticks} after the cast, or -1 when there is none. The first tick is empty, while the
     * weapon is drawn back; the slash is gone at twice the {@code duration}, like every other trail.
     */
    public static int slashFrame(double ticks, int duration) {
        int frame = (int) Math.floor((ticks - 1) / Math.max(1, 2 * duration - 1) * SLASH_FRAMES);
        return frame < 0 || frame >= SLASH_FRAMES ? -1 : frame;
    }

    /**
     * How far a drawn slash gets, as a fraction of the reach, at {@code along} (0 to 1) of the cut: it leaves from near the
     * weapon, touches the reach through the middle and draws back at the end.
     */
    public static double slashReach(double along) {
        double out = 1 - Math.clamp(along / 0.42, 0.0, 1.0);
        double back = Math.clamp((along - 0.72) / 0.28, 0.0, 1.0);
        return (SLASH_START + (1 - SLASH_START) * (1 - out * out)) * (1 - (1 - SLASH_END) * back * back);
    }

    /** Whether a trail is drawn: it is decorative, so Off and hidden effects draw none. */
    public static boolean drawTrail(Intensity intensity, boolean visible) {
        return visible && intensity != Intensity.OFF;
    }

    /** Unit directions on a level circle, {@code segments} steps all the way round. */
    public static double[][] ringDirections(int segments) {
        int steps = Math.max(3, segments);
        double[][] directions = new double[steps + 1][];
        for (int i = 0; i <= steps; i++) {
            double angle = 2 * Math.PI * i / steps;
            directions[i] = new double[]{Math.cos(angle), 0, Math.sin(angle)};
        }
        return directions;
    }

    /**
     * Inner and outer radius of a ring band, as fractions of the reach, for a trail span {tail, head}. Outwards, the band's
     * leading edge is the outer one and travels to the reach; inwards, the leading edge is the inner one and travels to the
     * centre. The band is at most {@code band} wide; as the tail catches up it thins out and is gone.
     */
    public static double[] ringRadii(double tail, double head, double band, boolean inward) {
        if (inward) {
            double inner = 1 - head;
            double outer = Math.min(1 - tail, inner + band);
            return new double[]{inner, outer};
        }
        double outer = head;
        double inner = Math.max(tail, head - band);
        return new double[]{inner, outer};
    }

    /** Inner edge of a trail as a fraction of the reach: own trails in first person, trimmed, keep only the outer band. */
    public static double trailInner(double inner, boolean ownFirstPersonTrimmed) {
        return ownFirstPersonTrimmed ? Math.max(inner, FIRST_PERSON_TRIMMED_INNER) : inner;
    }

    /** Trimmed first-person trails start at this fraction of the reach, so they never cover the crosshair. */
    public static final double FIRST_PERSON_TRIMMED_INNER = 0.8;

    /** Impact frame setting: Off, Subtle (default: two frames, half strength) or Full. */
    public enum ImpactFrames {
        OFF(0, 0f), SUBTLE(2, 0.5f), FULL(Integer.MAX_VALUE, 1f);

        private final int maxFrames;
        private final float strength;

        ImpactFrames(int maxFrames, float strength) {
            this.maxFrames = maxFrames;
            this.strength = strength;
        }

        /** How many of a layer's frames show. */
        public int frames(int layerFrames) {
            return Math.min(layerFrames, maxFrames);
        }

        /** Opacity multiplier of the lines and the flash. */
        public float strength() {
            return strength;
        }
    }

    /**
     * Fewest ticks between two impact frames. However many hits land, the screen never flashes more than about three
     * times a second, the usual safe limit for photosensitive players.
     */
    public static final int IMPACT_FRAME_GAP = 7;

    /** Whether a new impact frame may start {@code now}, the previous one having started at {@code last}. */
    public static boolean impactFrameAllowed(long now, long last) {
        return now - last >= IMPACT_FRAME_GAP;
    }

    /**
     * Whether an impact frame of {@code frames} frames may start {@code now}, the previous one ({@code lastFrames}
     * frames) having started at {@code last}. Two cues of one hit arrive in the same tick: the longer, stronger frame
     * replaces the weaker one, so a finishing blow or another cue sent first never takes a big skill's frame.
     */
    public static boolean impactFrameAllowed(long now, long last, int frames, int lastFrames) {
        return impactFrameAllowed(now, last) || (now == last && frames > lastFrames);
    }

    /** Whether a new shake of {@code amplitude} replaces one still shaking at {@code current}: the stronger one wins. */
    public static boolean shakeReplaces(double amplitude, double current) {
        return amplitude >= current;
    }

    /** Flash opacity (0-255, stepped) for frame {@code index} of {@code frames}: strongest first, none on the last. */
    public static int flashAlpha(int index, int frames, float strength) {
        if (index >= frames - 1) {
            return 0;
        }
        int[] steps = {128, 64};
        return Math.round(steps[Math.min(index, steps.length - 1)] * strength);
    }

    /** Shake size in degrees {@code elapsed} ticks into a shake of {@code ticks}: it dies out evenly to nothing. */
    public static double shake(double amplitude, double elapsed, int ticks) {
        if (ticks <= 0 || elapsed >= ticks) {
            return 0;
        }
        return amplitude * (1 - Math.max(0, elapsed) / ticks);
    }

    private static double[] normalize(double x, double y, double z) {
        double length = Math.sqrt(x * x + y * y + z * z);
        return length < 1e-9 ? new double[]{0, 0, 1} : new double[]{x / length, y / length, z / length};
    }

    /** Where point {@code index} (from 1) of {@code points} lies along a line of length {@code reach}: evenly spaced, never at either end. */
    public static double lineDistance(int index, int points, double reach) {
        return index * reach / (points + 1);
    }

    /**
     * How far back along the last tick's flight point {@code index} (from 0) of {@code points} of a follow layer lies, from 0 (where
     * the entity is) to just under 1 (where it was): evenly spaced, so the points of consecutive ticks join without repeating one.
     */
    public static double stepBack(int index, int points) {
        return (double) index / points;
    }

    /** Distance from the camera within which form auras emit particles; the body layer shows at any distance the player renders. */
    public static final double AURA_RANGE = 32;

    /**
     * The strength of a form's body layer: its Medium {@code alpha} scaled by the intensity like the particle counts,
     * never above full, and none when the effects are hidden.
     */
    public static float overlayAlpha(float alpha, Intensity intensity, boolean visible) {
        if (!visible) {
            return 0;
        }
        return (float) Math.min(1.0, alpha * intensity.factor());
    }

    /** Whether a repeating aura plays on this tick: every {@code interval} ticks, shifted by the entity so players do not pulse together. */
    public static boolean auraDue(long gameTime, int entityId, int interval) {
        return Math.floorMod(gameTime + entityId, (long) Math.max(1, interval)) == 0;
    }

    /**
     * How far a hit reaction leans at {@code t}, from 0 (the hit) to 1 (settled), as a fraction of its full lean: a fast
     * push to 1 at a fifth of the time, then a swing back, once past upright, that dies out.
     */
    public static double leanCurve(double t) {
        if (t <= 0 || t >= 1) {
            return 0;
        }
        return t < 0.2 ? Math.sin(t / 0.2 * Math.PI / 2) : Math.cos((t - 0.2) / 0.8 * 1.5 * Math.PI) * (1 - t) / 0.8;
    }

    /** Height a hit reaction takes away at a point of its curve, as a fraction: only while leaning away, not in the rebound. */
    public static double leanSquash(double squash, double curve) {
        return squash * Math.max(0, curve);
    }

    /** Bosses and enemies this wide or this tall lean half as much, so their attack warnings stay readable. */
    private static final double HUGE_WIDTH = 1.9;
    private static final double HUGE_HEIGHT = 3;

    /** Strength of a hit reaction on a body of this size: half for bosses and huge enemies, a ravager and larger. */
    public static double leanStrength(boolean boss, double width, double height) {
        return boss || width >= HUGE_WIDTH || height >= HUGE_HEIGHT ? 0.5 : 1;
    }

    /**
     * Unit direction (x, z) in which a hit pushes the top of its target: away from the attacker, who looks at it along
     * ({@code x}, {@code z}), and as much to the attacker's left.
     */
    public static double[] leanDirection(double x, double z) {
        double length = Math.hypot(x, z);
        if (length < 1.0E-6) {
            return new double[]{0, 1};
        }
        double diagonal = length * Math.sqrt(2);
        return new double[]{(x + z) / diagonal, (z - x) / diagonal};
    }

    /**
     * The age of one hit reaction. It counts from the first frame that draws it, so the push is never cut short, but at
     * most one tick after the hit, so a target seen later does not start late. A new hit takes a new clock: it never adds up.
     */
    public static final class LeanClock {
        private final int hitTick;
        private double start = Double.NaN;

        public LeanClock(int hitTick) {
            this.hitTick = hitTick;
        }

        /** Ticks since it started, at {@code now} in the same count as the hit's tick, with the partial tick. */
        public double age(double now) {
            if (Double.isNaN(start)) {
                start = Math.min(now, hitTick + 1);
            }
            return now - start;
        }
    }

    /** Size of a hit text {@code age} ticks after it appears: it drops in large, lands small, bounces once and settles. */
    public static double textScale(double age) {
        if (age < 1.5) {
            return lerp(age / 1.5, 1.7, 0.9);
        }
        if (age < 3) {
            return lerp((age - 1.5) / 1.5, 0.9, 1.05);
        }
        return age < 4 ? lerp(age - 3, 1.05, 1) : 1;
    }

    /** Tilt of a hit text in degrees, counter-clockwise: tilted while it bounces, then level. */
    public static double textTilt(double age) {
        return age < 3 ? 6 : 0;
    }

    /** Ticks at the end of a hit text in which it fades. */
    private static final double TEXT_FADE = 4;
    private static final int[] TEXT_FADE_STEPS = {0xC0, 0x80, 0x40};

    /** Opacity (0-255) of a hit text that lasts {@code duration} ticks: full, then three equal steps, then gone. */
    public static int textAlpha(double age, int duration) {
        if (age >= duration) {
            return 0;
        }
        double fading = age - (duration - TEXT_FADE);
        return fading < 0 ? 255 : TEXT_FADE_STEPS[(int) (fading / TEXT_FADE * TEXT_FADE_STEPS.length)];
    }

    /** Height of a hit text: above the target's head, but near the attacker's eyes so a large target keeps it on screen. */
    public static double textHeight(double targetTop, double attackerEyes) {
        return Math.min(targetTop + 0.5, attackerEyes + 1.1);
    }

    /** The approved letters of the {@code mitofus:critical} font, in the order of its sheet. */
    public static final String CRITICAL_LETTERS = "Críticalo!¡";
    /** A space of -2 pixels in that font: with it, the outlines of two letters share one pixel column. */
    public static final char LETTER_JOINER = '\uE000';

    /** {@code word} with its neighbouring sheet letters joined; letters the sheet lacks keep their normal spacing. */
    public static String joinLetters(String word) {
        StringBuilder joined = new StringBuilder();
        for (int i = 0; i < word.length(); i++) {
            if (i > 0 && CRITICAL_LETTERS.indexOf(word.charAt(i - 1)) >= 0 && CRITICAL_LETTERS.indexOf(word.charAt(i)) >= 0) {
                joined.append(LETTER_JOINER);
            }
            joined.append(word.charAt(i));
        }
        return joined.toString();
    }

    /** The age of the one hit text on screen. It counts from the first frame that asks, so the drop is never cut short. */
    public static final class TextClock {
        private double start = Double.NaN;

        /** The next frame is age 0 again: a new critical takes the text over. */
        public void restart() {
            start = Double.NaN;
        }

        public double age(double now) {
            if (Double.isNaN(start)) {
                start = now;
            }
            return now - start;
        }
    }

    private static double lerp(double t, double from, double to) {
        return from + (to - from) * t;
    }
}
