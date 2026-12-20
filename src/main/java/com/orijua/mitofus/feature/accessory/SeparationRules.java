package com.orijua.mitofus.feature.accessory;

/** When a hit counts as the first one after separating an enemy from its group. Pure: the event glue is in {@link ExplorerWristband}. */
public final class SeparationRules {
    /** The tick of a track that has never seen the enemy in a group. */
    public static final long NEVER = Long.MIN_VALUE;

    private SeparationRules() {
    }

    /**
     * Whether a hit at {@code now} on an enemy with no ally near it counts as a separation: the enemy was last seen in a group at
     * {@code lastGrouped}, no longer ago than {@code windowTicks}, and has not already given a burst since then ({@code spent}).
     * An enemy that was always alone ({@link #NEVER}) never counts.
     */
    public static boolean separated(long now, long lastGrouped, boolean spent, int windowTicks) {
        return !spent && lastGrouped != NEVER && now >= lastGrouped && now - lastGrouped <= windowTicks;
    }

    /** Whether a wearer whose next burst is allowed from {@code readyAt} (0 = never had one) must still wait at {@code now}. */
    public static boolean coolingDown(long now, long readyAt) {
        return now < readyAt;
    }
}
