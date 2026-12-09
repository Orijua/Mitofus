package com.orijua.mitofus.feature.notification;

/**
 * The timing of the final class reveal, in milliseconds from its start. Pure, so the client draws it and the unit tests
 * check it the same way. About five seconds: the edges darken, the three branches gather in the centre, one stepped
 * flash, the name is written letter by letter, everything fades.
 */
public final class RevealTimeline {
    public static final long TOTAL_MS = 5000;
    /** The vignette and the bars come in over this time, and leave over the last {@link #FADE_OUT_MS}. */
    public static final long FADE_IN_MS = 400;
    public static final long FADE_OUT_MS = 800;
    /** The branch names appear at the corners of a triangle, then slide to the centre. */
    public static final long BRANCHES_IN_MS = 400;
    public static final long GATHER_START_MS = 700;
    /** The branches meet: the flash, on the same tick as the burst of the world cue (tick 28). */
    public static final long MEET_MS = 1400;
    /** The flash is three steps of 50 ms (full, half, quarter); never repeated. */
    public static final long FLASH_STEP_MS = 50;
    public static final long TITLE_MS = 1600;
    public static final long LETTER_MS = 60;
    public static final long BRANCH_LINE_MS = 2300;

    private RevealTimeline() {
    }

    public static boolean done(long ms) {
        return ms >= TOTAL_MS;
    }

    /** Opacity of the whole reveal: in, held, out. */
    public static float alpha(long ms) {
        if (ms < 0 || ms >= TOTAL_MS) {
            return 0f;
        }
        if (ms < FADE_IN_MS) {
            return ms / (float) FADE_IN_MS;
        }
        long left = TOTAL_MS - ms;
        return left < FADE_OUT_MS ? left / (float) FADE_OUT_MS : 1f;
    }

    /** Opacity of the branch names before they meet; 0 after. */
    public static float branchesAlpha(long ms) {
        if (ms < BRANCHES_IN_MS || ms >= MEET_MS) {
            return 0f;
        }
        return Math.min(1f, (ms - BRANCHES_IN_MS) / 300f);
    }

    /** How far the branch names have travelled to the centre: 0 at their corners, 1 met (eased in, so they speed up). */
    public static float gathered(long ms) {
        if (ms <= GATHER_START_MS) {
            return 0f;
        }
        if (ms >= MEET_MS) {
            return 1f;
        }
        float t = (ms - GATHER_START_MS) / (float) (MEET_MS - GATHER_START_MS);
        return t * t;
    }

    /** The flash strength (1, 1/2, 1/4, then 0) before the player's impact frame setting scales it. */
    public static float flash(long ms) {
        if (ms < MEET_MS) {
            return 0f;
        }
        long step = (ms - MEET_MS) / FLASH_STEP_MS;
        return step >= 3 ? 0f : 1f / (1 << step);
    }

    /** How many letters of a {@code length}-letter name are written. */
    public static int letters(long ms, int length) {
        if (ms < TITLE_MS) {
            return 0;
        }
        return (int) Math.min(length, (ms - TITLE_MS) / LETTER_MS + 1);
    }

    /** How wide the ornament lines beside the title are drawn, 0 to 1. */
    public static float ornament(long ms) {
        if (ms < TITLE_MS) {
            return 0f;
        }
        return Math.min(1f, (ms - TITLE_MS) / 400f);
    }

    /** Whether the line with the three branches under the title shows. */
    public static boolean branchLine(long ms) {
        return ms >= BRANCH_LINE_MS;
    }

    /** Whether the rays behind the title show: from the meeting until the fade out ends. */
    public static boolean rays(long ms) {
        return ms >= MEET_MS && ms < TOTAL_MS;
    }
}
