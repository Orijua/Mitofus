package com.orijua.mitofus.feature.portal;

/** The pure timing of the crossing effect, apart from the client so it can be unit tested. */
public final class CrossingRules {
    /** Frames of the texture that close from the edges, then those of the full loop. */
    public static final int CLOSING_FRAMES = 12;
    public static final int LOOP_FRAMES = 24;
    public static final int OPENING_TICKS = 24;
    /** Stepping out takes the light back four times faster than it came, as the server's own portal clock. */
    private static final int DECAY = 4;
    private static final int DEFAULT_TICKS = 40;

    private CrossingRules() {
    }

    /** The next tick's charge, 0 to 1; {@code total} is how long the crossing takes, 0 when the player is not crossing. */
    public static float charge(float now, int total) {
        float next = total > 0 ? now + 1f / total : now - (float) DECAY / DEFAULT_TICKS;
        return Math.clamp(next, 0f, 1f);
    }

    /** The frame for this charge: -1 for none, {@link #CLOSING_FRAMES} once the light covers everything. */
    public static int closingFrame(float charge) {
        return charge >= 0.999f ? CLOSING_FRAMES : (int) (charge * (CLOSING_FRAMES + 1)) - 1;
    }

    /** The closing played back: from everything covered to nothing. */
    public static int openingFrame(int ticksLeft) {
        return closingFrame((float) ticksLeft / OPENING_TICKS);
    }
}
