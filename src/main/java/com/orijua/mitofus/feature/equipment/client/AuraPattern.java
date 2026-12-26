package com.orijua.mitofus.feature.equipment.client;

import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.equipment.RatingIndicators;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;

import java.util.Arrays;

/**
 * The aura of a flat item as a picture: pixels around its silhouette, on the item's own pixel grid. The shape grows with the
 * rating, so it does not rely on colour alone: a broken line for Epic, a full one for Exceptional, longer tongues for Unique,
 * Legendary and Ancestral, and a second contour of crystals for Mythic. Alpha has four steps and time moves in {@link #STEP_MILLIS}.
 */
final class AuraPattern {
    static final int ITEM = 32;
    /** Room around the item for its aura. */
    static final int BORDER = 6;
    static final int SIZE = ITEM + 2 * BORDER;
    static final int STEP_MILLIS = 100;
    /** It starts over after almost three hours, so the noise never runs out of precision. */
    static final int LOOP_STEPS = 100_000;
    private static final int REACH = 4;
    private static final int FAR = 99;

    private static final int FULL = 0xFF;
    private static final int STRONG = 0xC0;
    private static final int HALF = 0x80;
    private static final int FAINT = 0x40;

    private static final int STAR_LIFE = 14;

    private AuraPattern() {
    }

    interface Silhouette {
        boolean solid(int x, int y);
    }

    /** For every pixel, how many steps it is from the silhouette: 0 on the item itself. */
    static int[] rings(Silhouette item) {
        int[] rings = new int[SIZE * SIZE];
        Arrays.fill(rings, FAR);
        for (int y = 0; y < ITEM; y++) {
            for (int x = 0; x < ITEM; x++) {
                if (item.solid(x, y)) {
                    rings[(y + BORDER) * SIZE + x + BORDER] = 0;
                }
            }
        }
        for (int ring = 1; ring <= REACH; ring++) {
            for (int i = 0; i < rings.length; i++) {
                if (rings[i] == FAR && touches(rings, i, ring - 1)) {
                    rings[i] = ring;
                }
            }
        }
        return rings;
    }

    private static boolean touches(int[] rings, int i, int ring) {
        int x = i % SIZE;
        return x > 0 && rings[i - 1] == ring || x < SIZE - 1 && rings[i + 1] == ring
                || i >= SIZE && rings[i - SIZE] == ring || i < rings.length - SIZE && rings[i + SIZE] == ring;
    }

    /** The aura at a moment, as ARGB per pixel, 0 where there is none. */
    static int[] paint(int[] rings, ItemRating rating, long step) {
        Ramp ramp = Ramp.of(rating);
        int[] picture = new int[rings.length];
        int edgeLength = 0;
        for (int i = 0; i < rings.length; i++) {
            if (rings[i] > 0 && rings[i] <= REACH) {
                picture[i] = shade(rating, ramp, rings[i], i % SIZE, i / SIZE, step);
            }
            if (rings[i] == 2) {
                edgeLength++;
            }
        }
        if (rating.compareTo(RatingIndicators.FIRST_GLEAM) >= 0 && edgeLength > 0) {
            star(picture, rings, edgeLength, ramp, step, 0);
            star(picture, rings, edgeLength, ramp, step + STAR_LIFE / 2, 1);
        }
        return picture;
    }

    private static int shade(ItemRating rating, Ramp ramp, int ring, int x, int y, long step) {
        float time = step * 0.16f;
        float noise = noise(x * 0.22f, y * 0.22f + time * 1.1f, time);
        if (ring == 1) {
            if (rating == ItemRating.EPIC) {
                return argb(noise > 0.5f ? STRONG : HALF, ramp.mid);
            }
            boolean spark = Mth.positiveModulo((x - y) / 44f - step % 26 / 26f, 1) < 0.12f;
            return spark ? argb(FULL, ramp.light) : argb(STRONG, ramp.mid);
        }
        if (rating == ItemRating.MYTHIC) {
            if (ring == 3) {
                float crystal = Mth.positiveModulo((x - y) / 14f + step % 18 / 18f, 1);
                return crystal < 0.34f ? argb(STRONG, ramp.light) : crystal < 0.5f ? argb(HALF, ramp.mid) : 0;
            }
            return ring == 2 ? argb(FAINT, ramp.shadow) : 0;
        }
        return noise > threshold(rating, ring) ? ring == 2 ? argb(HALF, ramp.mid) : argb(FAINT, ramp.shadow) : 0;
    }

    /** The lower, the more of that ring is lit; 1 is never reached. */
    private static float threshold(ItemRating rating, int ring) {
        float[] byRing = switch (rating) {
            case EPIC -> new float[]{0.72f};
            case EXCEPTIONAL -> new float[]{0.58f};
            case UNIQUE -> new float[]{0.42f, 0.7f};
            case LEGENDARY -> new float[]{0.34f, 0.58f};
            default -> new float[]{0.25f, 0.5f, 0.66f};
        };
        return ring - 2 < byRing.length ? byRing[ring - 2] : 1;
    }

    /** A small star that opens and closes somewhere on the edge. */
    private static void star(int[] picture, int[] rings, int edgeLength, Ramp ramp, long step, int seed) {
        int age = (int) (step % STAR_LIFE);
        if (age > 4) {
            return;
        }
        int left = (int) (hash((int) (step / STAR_LIFE), seed, 5) * (edgeLength - 1));
        int at = 0;
        while (rings[at] != 2 || left-- > 0) {
            at++;
        }
        int arm = 2 - Math.abs(age - 2);
        for (int k = -arm; k <= arm; k++) {
            put(picture, at % SIZE + k, at / SIZE, argb(FULL, ramp.light));
            put(picture, at % SIZE, at / SIZE + k, argb(FULL, ramp.light));
        }
        picture[at] = argb(FULL, 0xFFFFFF);
    }

    private static void put(int[] picture, int x, int y, int color) {
        if (x >= 0 && x < SIZE && y >= 0 && y < SIZE) {
            picture[y * SIZE + x] = color;
        }
    }

    private static int argb(int alpha, int rgb) {
        return FastColor.ARGB32.color(alpha, rgb);
    }

    private static float noise(float x, float y, float z) {
        int x0 = Mth.floor(x);
        int y0 = Mth.floor(y);
        int z0 = Mth.floor(z);
        return (float) Mth.lerp3(Mth.smoothstep(x - x0), Mth.smoothstep(y - y0), Mth.smoothstep(z - z0),
                hash(x0, y0, z0), hash(x0 + 1, y0, z0), hash(x0, y0 + 1, z0), hash(x0 + 1, y0 + 1, z0),
                hash(x0, y0, z0 + 1), hash(x0 + 1, y0, z0 + 1), hash(x0, y0 + 1, z0 + 1), hash(x0 + 1, y0 + 1, z0 + 1));
    }

    /** From 0 to 1, always the same for the same three numbers. */
    private static float hash(int x, int y, int z) {
        int n = x * 374761393 + y * 668265263 + z * 1274126177;
        n = (n ^ n >>> 13) * 1103515245;
        return ((n ^ n >>> 16) & 0xFFFF) / 65535f;
    }

    /** The tones of a rating, from its text colour: the same steps as its slot frame. */
    record Ramp(int light, int mid, int shadow) {
        static Ramp of(ItemRating rating) {
            return new Ramp(FastColor.ARGB32.lerp(0.45f, rating.color(), 0xFFFFFF), rating.color(), FastColor.ARGB32.lerp(0.35f, rating.color(), 0));
        }
    }
}
