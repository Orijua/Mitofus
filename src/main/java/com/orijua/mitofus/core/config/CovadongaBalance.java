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
 * @param stuck               when the chief, walking, has made no progress toward where he is going: he recalculates his path,
 *                            then tries a spot near it, then skips that stop; stuck on his way home, he is put back home
 * @param posting             the chief bringing the commissions to a board put up again
 * @param boardMarginBlocks   a commission board can be put back anywhere within the village's bounds plus this many blocks
 */
public record CovadongaBalance(int walkPauseSeconds, int walkMaxSeconds, double walkLeashBlocks, double walkSpeed,
                               double fixtureRadiusBlocks, Stuck stuck, Posting posting, int boardMarginBlocks) {
    /**
     * A board put up again stays empty until the chief walks over and posts the commissions he holds (#426).
     *
     * @param animationSeconds how long he stands at the board with his arm raised, posting
     * @param fallbackSeconds  if he has not posted them by then (he could not get there), they appear on the board anyway
     */
    public record Posting(int animationSeconds, int fallbackSeconds) {
        public static final int MAX_ANIMATION = 10;
        public static final int MIN_FALLBACK = 10;
        public static final int MAX_FALLBACK = 600;
        public static final Posting DEFAULT = new Posting(2, 60);

        public Posting {
            if (animationSeconds < 0 || animationSeconds > MAX_ANIMATION) {
                throw new IllegalArgumentException("animation_seconds must be between 0 and " + MAX_ANIMATION + ": " + animationSeconds);
            }
            if (fallbackSeconds < MIN_FALLBACK || fallbackSeconds > MAX_FALLBACK) {
                throw new IllegalArgumentException("fallback_seconds must be between " + MIN_FALLBACK + " and " + MAX_FALLBACK + ": "
                        + fallbackSeconds);
            }
        }

        public int animationTicks() {
            return animationSeconds * 20;
        }

        public int fallbackTicks() {
            return fallbackSeconds * 20;
        }

        static final Codec<Posting> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BalanceData.WHOLE.fieldOf("animation_seconds").forGetter(Posting::animationSeconds),
                BalanceData.WHOLE.fieldOf("fallback_seconds").forGetter(Posting::fallbackSeconds)
        ).apply(instance, Posting::new));
    }

    /**
     * The chief's stuck recovery, in seconds without progress, each later than the one before (#426).
     *
     * @param recalculateSeconds he recalculates his path
     * @param alternativeSeconds he heads for a reachable spot near the stop instead
     * @param skipSeconds        he gives the stop up and goes on to the next; on his way home, he is put back home
     */
    public record Stuck(int recalculateSeconds, int alternativeSeconds, int skipSeconds) {
        public static final int MAX_SECONDS = 60;
        public static final Stuck DEFAULT = new Stuck(3, 6, 10);

        public Stuck {
            if (recalculateSeconds < 1 || alternativeSeconds <= recalculateSeconds || skipSeconds <= alternativeSeconds
                    || skipSeconds > MAX_SECONDS) {
                throw new IllegalArgumentException("stuck seconds must grow from at least 1 to at most " + MAX_SECONDS
                        + " (recalculate < alternative < skip): " + recalculateSeconds + ", " + alternativeSeconds + ", " + skipSeconds);
            }
        }

        static final Codec<Stuck> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BalanceData.WHOLE.fieldOf("recalculate_seconds").forGetter(Stuck::recalculateSeconds),
                BalanceData.WHOLE.fieldOf("alternative_seconds").forGetter(Stuck::alternativeSeconds),
                BalanceData.WHOLE.fieldOf("skip_seconds").forGetter(Stuck::skipSeconds)
        ).apply(instance, Stuck::new));

        /** What to do after {@code ticks} without progress: exactly at each threshold, one step; otherwise nothing. */
        public Step step(int ticks) {
            if (ticks == skipSeconds * 20) {
                return Step.SKIP;
            }
            if (ticks == alternativeSeconds * 20) {
                return Step.ALTERNATIVE;
            }
            return ticks == recalculateSeconds * 20 ? Step.RECALCULATE : Step.NONE;
        }
    }

    /** A step of the stuck recovery. */
    public enum Step { NONE, RECALCULATE, ALTERNATIVE, SKIP }

    public static final int MAX_PAUSE = 30;
    public static final int MIN_WALK = 10;
    public static final int MAX_WALK = 900;
    public static final double MIN_LEASH = 8.0;
    public static final double MAX_LEASH = 128.0;
    public static final double MAX_SPEED = 2.0;
    public static final double MIN_FIXTURE_RADIUS = 16.0;
    public static final double MAX_FIXTURE_RADIUS = 128.0;
    public static final int MAX_BOARD_MARGIN = 32;

    public static final CovadongaBalance DEFAULT = new CovadongaBalance(4, 240, 48.0, 0.7, 48.0, Stuck.DEFAULT, Posting.DEFAULT, 8);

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
        if (boardMarginBlocks < 0 || boardMarginBlocks > MAX_BOARD_MARGIN) {
            throw new IllegalArgumentException("board_margin_blocks must be between 0 and " + MAX_BOARD_MARGIN + ": " + boardMarginBlocks);
        }
    }

    public int walkPauseTicks() {
        return walkPauseSeconds * 20;
    }

    public int walkMaxTicks() {
        return walkMaxSeconds * 20;
    }

    /** The shape of {@code data/mitofus/mitofus/covadonga/default.json}. */
    public static final Codec<CovadongaBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            BalanceData.WHOLE.fieldOf("walk_pause_seconds").forGetter(CovadongaBalance::walkPauseSeconds),
            BalanceData.WHOLE.fieldOf("walk_max_seconds").forGetter(CovadongaBalance::walkMaxSeconds),
            Codec.DOUBLE.fieldOf("walk_leash_blocks").forGetter(CovadongaBalance::walkLeashBlocks),
            Codec.DOUBLE.fieldOf("walk_speed").forGetter(CovadongaBalance::walkSpeed),
            Codec.DOUBLE.fieldOf("fixture_radius_blocks").forGetter(CovadongaBalance::fixtureRadiusBlocks),
            Stuck.CODEC.fieldOf("stuck").forGetter(CovadongaBalance::stuck),
            Posting.CODEC.fieldOf("posting").forGetter(CovadongaBalance::posting),
            BalanceData.WHOLE.fieldOf("board_margin_blocks").forGetter(CovadongaBalance::boardMarginBlocks)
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
