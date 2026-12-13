package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;

/**
 * Covadonga's welcome: the chief's optional walk through the village (feature.npc.ChiefWalk) and when the commission board
 * and the village's signs are put on a square that has none yet (feature.world.CovadongaFixtures).
 *
 * @param walkPauseSeconds    how long the chief stops at each place of the walk
 * @param walkMaxSeconds      a walk that takes longer than this ends, and the chief goes home
 * @param walkLeashBlocks     the walk ends if the player who asked for it is farther than this from the chief
 * @param walkSpeed           the chief's walking speed (a multiplier of his base speed)
 * @param fixtureRadiusBlocks the board and the signs are put up once a player in Mitofus comes this close to the landing spot
 * @param walkStuckSeconds    a chief who has not reached his next stop (or his home) after this long is stuck: he is moved there
 */
public record CovadongaBalance(int walkPauseSeconds, int walkMaxSeconds, double walkLeashBlocks, double walkSpeed,
                               double fixtureRadiusBlocks, int walkStuckSeconds) {
    public static final int MAX_PAUSE = 30;
    public static final int MIN_WALK = 10;
    public static final int MAX_WALK = 900;
    public static final double MIN_LEASH = 8.0;
    public static final double MAX_LEASH = 128.0;
    public static final double MAX_SPEED = 2.0;
    public static final double MIN_FIXTURE_RADIUS = 16.0;
    public static final double MAX_FIXTURE_RADIUS = 128.0;
    public static final int MIN_STUCK = 5;
    public static final int MAX_STUCK = 120;

    public static final CovadongaBalance DEFAULT = new CovadongaBalance(4, 240, 48.0, 0.7, 48.0, 20);

    public CovadongaBalance {
        if (walkPauseSeconds < 0 || walkPauseSeconds > MAX_PAUSE) {
            throw new IllegalArgumentException("walk_pause_seconds must be between 0 and " + MAX_PAUSE + ": " + walkPauseSeconds);
        }
        if (walkMaxSeconds < MIN_WALK || walkMaxSeconds > MAX_WALK) {
            throw new IllegalArgumentException("walk_max_seconds must be between " + MIN_WALK + " and " + MAX_WALK + ": " + walkMaxSeconds);
        }
        if (!(walkLeashBlocks >= MIN_LEASH && walkLeashBlocks <= MAX_LEASH)) {
            throw new IllegalArgumentException("walk_leash_blocks must be between " + MIN_LEASH + " and " + MAX_LEASH + ": " + walkLeashBlocks);
        }
        if (!(walkSpeed > 0.0 && walkSpeed <= MAX_SPEED)) {
            throw new IllegalArgumentException("walk_speed must be above 0 and at most " + MAX_SPEED + ": " + walkSpeed);
        }
        if (!(fixtureRadiusBlocks >= MIN_FIXTURE_RADIUS && fixtureRadiusBlocks <= MAX_FIXTURE_RADIUS)) {
            throw new IllegalArgumentException("fixture_radius_blocks must be between " + MIN_FIXTURE_RADIUS + " and " + MAX_FIXTURE_RADIUS
                    + ": " + fixtureRadiusBlocks);
        }
        if (walkStuckSeconds < MIN_STUCK || walkStuckSeconds > MAX_STUCK) {
            throw new IllegalArgumentException("walk_stuck_seconds must be between " + MIN_STUCK + " and " + MAX_STUCK + ": " + walkStuckSeconds);
        }
    }

    public int walkPauseTicks() {
        return walkPauseSeconds * 20;
    }

    public int walkMaxTicks() {
        return walkMaxSeconds * 20;
    }

    public int walkStuckTicks() {
        return walkStuckSeconds * 20;
    }

    /** The shape of {@code data/mitofus/mitofus/covadonga/default.json}. */
    public static final Codec<CovadongaBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            BalanceData.WHOLE.fieldOf("walk_pause_seconds").forGetter(CovadongaBalance::walkPauseSeconds),
            BalanceData.WHOLE.fieldOf("walk_max_seconds").forGetter(CovadongaBalance::walkMaxSeconds),
            Codec.DOUBLE.fieldOf("walk_leash_blocks").forGetter(CovadongaBalance::walkLeashBlocks),
            Codec.DOUBLE.fieldOf("walk_speed").forGetter(CovadongaBalance::walkSpeed),
            Codec.DOUBLE.fieldOf("fixture_radius_blocks").forGetter(CovadongaBalance::fixtureRadiusBlocks),
            BalanceData.WHOLE.fieldOf("walk_stuck_seconds").forGetter(CovadongaBalance::walkStuckSeconds)
    ).apply(instance, CovadongaBalance::new)));

    /** Set only inside {@link #withOverride}; read by {@link #current()} before the data. */
    private static volatile CovadongaBalance override;

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static CovadongaBalance current() {
        if (override != null) {
            return override;
        }
        return BalanceData.current(ModDatapackRegistries.COVADONGA, DEFAULT);
    }

    /**
     * For game tests that span ticks (the chief's walk): {@link #current()} returns {@code balance} until it is set back to
     * null, which the test must do when it ends.
     */
    public static void testOverride(CovadongaBalance balance) {
        override = balance;
    }

    /** For game tests: {@link #current()} returns {@code balance} while {@code action} runs, then the data again. */
    public static void withOverride(CovadongaBalance balance, Runnable action) {
        CovadongaBalance previous = override;
        override = balance;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }
}
