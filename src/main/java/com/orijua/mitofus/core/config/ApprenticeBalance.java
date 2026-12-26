package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;

import java.util.Optional;

/**
 * The tunable numbers of the apprentice blacksmiths, apart from {@link Balance}. The mod's own design (inspired by the
 * production system).
 *
 * @param firstLevel             effective smithing level that allows the first apprentice
 * @param levelsPerApprentice    smithing levels for each apprentice after the first
 * @param maxApprentices         most apprentices a smith may have
 * @param dailyWage              gold each apprentice costs per Minecraft day
 * @param maxPaidDays            days of wage that can be paid ahead
 * @param contractPrice          gold Smith asks for each contract after the first, which he gives
 * @param slowestSecondsPerPiece seconds a beginner takes per piece
 * @param fastestSecondsPerPiece seconds the most skilled apprentice takes per piece (not above the slowest)
 * @param namedChance            chance (0 to 1) that a hired apprentice is named
 * @param semiNamedChance        chance (0 to 1) that a hired apprentice is semi-named; with namedChance it must not pass 1
 * @param wageLevelStep          apprentice levels for each raise of his wage (#113)
 * @param wagePerStep            gold added to {@code dailyWage} at each step
 * @param sellShare              share of the reference paid for a piece an apprentice forged (the master's pieces get the trade share)
 * @param dailySaleCap           gold a master may earn from apprentice pieces per game day, per apprentice hired (at least one)
 * @param work                   how well and how fast he works by his level
 * @param growth                 what he knows when hired and how each grade grows
 */
public record ApprenticeBalance(int firstLevel, int levelsPerApprentice, int maxApprentices, int dailyWage, int maxPaidDays,
                                int contractPrice, int slowestSecondsPerPiece, int fastestSecondsPerPiece,
                                double namedChance, double semiNamedChance, int wageLevelStep, int wagePerStep,
                                double sellShare, int dailySaleCap, Work work, Growth growth) {
    public static final int MAX_LEVEL = 1000;
    public static final int MAX_APPRENTICES = 50;
    public static final int MAX_GOLD = 100_000;
    public static final int MAX_DAYS = 365;
    public static final int MAX_SECONDS = 3600;

    public static final double DEFAULT_NAMED_CHANCE = 0.01;
    public static final double DEFAULT_SEMI_NAMED_CHANCE = 0.09;
    public static final int DEFAULT_WAGE_LEVEL_STEP = 25;
    public static final int DEFAULT_WAGE_PER_STEP = 1;
    public static final double DEFAULT_SELL_SHARE = 0.3;
    public static final int DEFAULT_DAILY_SALE_CAP = 10;

    public static final Work DEFAULT_WORK = new Work(0.30, 0.05, 0.004, -10, 0, 10);
    public static final Growth DEFAULT_GROWTH = new Growth(250, new Grade(1.0, Optional.of(40)), new Grade(1.5, Optional.of(70)),
            new Grade(2.0, Optional.empty()));

    public static final ApprenticeBalance DEFAULT = new ApprenticeBalance(50, 10, 5, 1, 14, 21, 60, 20);

    /** The numbers of hiring and work, with the default grade chances. */
    public ApprenticeBalance(int firstLevel, int levelsPerApprentice, int maxApprentices, int dailyWage, int maxPaidDays,
                             int contractPrice, int slowestSecondsPerPiece, int fastestSecondsPerPiece) {
        this(firstLevel, levelsPerApprentice, maxApprentices, dailyWage, maxPaidDays, contractPrice, slowestSecondsPerPiece,
                fastestSecondsPerPiece, DEFAULT_NAMED_CHANCE, DEFAULT_SEMI_NAMED_CHANCE);
    }

    /** The numbers of hiring, work and grades, with the default money rules (#113). */
    public ApprenticeBalance(int firstLevel, int levelsPerApprentice, int maxApprentices, int dailyWage, int maxPaidDays,
                             int contractPrice, int slowestSecondsPerPiece, int fastestSecondsPerPiece,
                             double namedChance, double semiNamedChance) {
        this(firstLevel, levelsPerApprentice, maxApprentices, dailyWage, maxPaidDays, contractPrice, slowestSecondsPerPiece,
                fastestSecondsPerPiece, namedChance, semiNamedChance, DEFAULT_WAGE_LEVEL_STEP, DEFAULT_WAGE_PER_STEP,
                DEFAULT_SELL_SHARE, DEFAULT_DAILY_SALE_CAP);
    }

    /** The numbers of hiring, work, grades and money, with the default work and growth. */
    public ApprenticeBalance(int firstLevel, int levelsPerApprentice, int maxApprentices, int dailyWage, int maxPaidDays,
                             int contractPrice, int slowestSecondsPerPiece, int fastestSecondsPerPiece,
                             double namedChance, double semiNamedChance, int wageLevelStep, int wagePerStep,
                             double sellShare, int dailySaleCap) {
        this(firstLevel, levelsPerApprentice, maxApprentices, dailyWage, maxPaidDays, contractPrice, slowestSecondsPerPiece,
                fastestSecondsPerPiece, namedChance, semiNamedChance, wageLevelStep, wagePerStep, sellShare, dailySaleCap,
                DEFAULT_WORK, DEFAULT_GROWTH);
    }

    /**
     * How an apprentice works.
     *
     * @param maxFailChance          chance (0 to 1) that a beginner botches a piece and loses its materials
     * @param minFailChance          the least it can be, however skilled he is (not above the maximum)
     * @param failChancePerLevel     what each of his levels takes off it
     * @param ratingPenalty          skill points added to the rating roll of his pieces (negative: worse than his master's automatic forging)
     * @param craftsmanRatingPenalty the same once he is a Craftsman
     * @param ticksSavedPerLevel     ticks each level takes off a piece, between the slowest and the fastest
     */
    public record Work(double maxFailChance, double minFailChance, double failChancePerLevel, double ratingPenalty,
                       double craftsmanRatingPenalty, int ticksSavedPerLevel) {
        public static final double MAX_PENALTY = 1000;
        public static final int MAX_TICKS_SAVED = 1000;

        public Work {
            checkChance("work.max_fail_chance", maxFailChance);
            RarityBalance.check("work.min_fail_chance", minFailChance, 0, maxFailChance);
            checkChance("work.fail_chance_per_level", failChancePerLevel);
            RarityBalance.check("work.rating_penalty", ratingPenalty, -MAX_PENALTY, 0);
            RarityBalance.check("work.craftsman_rating_penalty", craftsmanRatingPenalty, -MAX_PENALTY, 0);
            check("work.ticks_saved_per_level", ticksSavedPerLevel, 0, MAX_TICKS_SAVED);
        }

        static final Codec<Work> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.fieldOf("max_fail_chance").forGetter(Work::maxFailChance),
                Codec.DOUBLE.fieldOf("min_fail_chance").forGetter(Work::minFailChance),
                Codec.DOUBLE.fieldOf("fail_chance_per_level").forGetter(Work::failChancePerLevel),
                Codec.DOUBLE.fieldOf("rating_penalty").forGetter(Work::ratingPenalty),
                Codec.DOUBLE.fieldOf("craftsman_rating_penalty").forGetter(Work::craftsmanRatingPenalty),
                BalanceData.WHOLE.fieldOf("ticks_saved_per_level").forGetter(Work::ticksSavedPerLevel)
        ).apply(instance, Work::new));
    }

    /**
     * How an apprentice grows.
     *
     * @param startingXp smithing XP a new apprentice already has (250 = level 5)
     */
    public record Growth(int startingXp, Grade normal, Grade semiNamed, Grade named) {
        public static final int MAX_STARTING_XP = 1_000_000;

        public Growth {
            check("growth.starting_xp", startingXp, 0, MAX_STARTING_XP);
        }

        static final Codec<Growth> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BalanceData.WHOLE.fieldOf("starting_xp").forGetter(Growth::startingXp),
                Grade.CODEC.fieldOf("normal").forGetter(Growth::normal),
                Grade.CODEC.fieldOf("semi_named").forGetter(Growth::semiNamed),
                Grade.CODEC.fieldOf("named").forGetter(Growth::named)
        ).apply(instance, Growth::new));
    }

    /**
     * How one grade grows.
     *
     * @param xpMultiplier what the XP of each piece is multiplied by
     * @param levelCap     the highest level it can reach; none when the file leaves it out
     */
    public record Grade(double xpMultiplier, Optional<Integer> levelCap) {
        public static final double MAX_XP_MULTIPLIER = 100;

        public Grade {
            RarityBalance.check("growth.xp_multiplier", xpMultiplier, 0, MAX_XP_MULTIPLIER);
            levelCap.ifPresent(cap -> check("growth.level_cap", cap, 1, MAX_LEVEL));
        }

        static final Codec<Grade> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.fieldOf("xp_multiplier").forGetter(Grade::xpMultiplier),
                BalanceData.WHOLE.optionalFieldOf("level_cap").forGetter(Grade::levelCap)
        ).apply(instance, Grade::new));
    }

    /** The wage in gold per game day of an apprentice at {@code level}: the base plus a step every {@code wageLevelStep} levels. */
    public int wage(int level) {
        long raise = (long) (Math.max(0, level) / wageLevelStep) * wagePerStep;
        return (int) Math.min(MAX_GOLD, dailyWage + raise);
    }

    /** Gold a master may earn today from apprentice pieces with {@code hired} apprentices (counted as at least one). */
    public long saleCapGold(int hired) {
        return (long) dailySaleCap * Math.max(1, hired);
    }

    public ApprenticeBalance {
        check("firstLevel", firstLevel, 0, MAX_LEVEL);
        check("levelsPerApprentice", levelsPerApprentice, 1, MAX_LEVEL);
        check("maxApprentices", maxApprentices, 0, MAX_APPRENTICES);
        check("dailyWage", dailyWage, 1, MAX_GOLD);
        check("maxPaidDays", maxPaidDays, 1, MAX_DAYS);
        check("contractPrice", contractPrice, 1, MAX_GOLD);
        check("slowestSecondsPerPiece", slowestSecondsPerPiece, 1, MAX_SECONDS);
        check("fastestSecondsPerPiece", fastestSecondsPerPiece, 1, MAX_SECONDS);
        if (fastestSecondsPerPiece > slowestSecondsPerPiece) {
            throw new IllegalArgumentException("fastestSecondsPerPiece must not be above slowestSecondsPerPiece: "
                    + fastestSecondsPerPiece + " > " + slowestSecondsPerPiece);
        }
        checkChance("namedChance", namedChance);
        checkChance("semiNamedChance", semiNamedChance);
        check("wageLevelStep", wageLevelStep, 1, MAX_LEVEL);
        check("wagePerStep", wagePerStep, 0, MAX_GOLD);
        checkChance("sellShare", sellShare);
        check("dailySaleCap", dailySaleCap, 0, MAX_GOLD);
        if (namedChance + semiNamedChance > 1.0) {
            throw new IllegalArgumentException("namedChance + semiNamedChance must not pass 1: " + (namedChance + semiNamedChance));
        }
    }

    private static void checkChance(String name, double value) {
        // NaN fails both comparisons, so it is rejected too.
        if (!(value >= 0.0 && value <= 1.0)) {
            throw new IllegalArgumentException(name + " must be between 0 and 1: " + value);
        }
    }

    private static void check(String name, int value, int min, int max) {
        if (value < min || value > max) {
            throw new IllegalArgumentException(name + " must be between " + min + " and " + max + ": " + value);
        }
    }

    /** The shape of {@code data/mitofus/mitofus/apprentice/default.json}. */
    public static final Codec<ApprenticeBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            BalanceData.WHOLE.fieldOf("first_level").forGetter(ApprenticeBalance::firstLevel),
            BalanceData.WHOLE.fieldOf("levels_per_apprentice").forGetter(ApprenticeBalance::levelsPerApprentice),
            BalanceData.WHOLE.fieldOf("max_apprentices").forGetter(ApprenticeBalance::maxApprentices),
            BalanceData.WHOLE.fieldOf("daily_wage").forGetter(ApprenticeBalance::dailyWage),
            BalanceData.WHOLE.fieldOf("max_paid_days").forGetter(ApprenticeBalance::maxPaidDays),
            BalanceData.WHOLE.fieldOf("contract_price").forGetter(ApprenticeBalance::contractPrice),
            BalanceData.WHOLE.fieldOf("slowest_seconds_per_piece").forGetter(ApprenticeBalance::slowestSecondsPerPiece),
            BalanceData.WHOLE.fieldOf("fastest_seconds_per_piece").forGetter(ApprenticeBalance::fastestSecondsPerPiece),
            Codec.DOUBLE.fieldOf("named_chance").forGetter(ApprenticeBalance::namedChance),
            Codec.DOUBLE.fieldOf("semi_named_chance").forGetter(ApprenticeBalance::semiNamedChance),
            BalanceData.WHOLE.optionalFieldOf("wage_level_step", DEFAULT_WAGE_LEVEL_STEP).forGetter(ApprenticeBalance::wageLevelStep),
            BalanceData.WHOLE.optionalFieldOf("wage_per_step", DEFAULT_WAGE_PER_STEP).forGetter(ApprenticeBalance::wagePerStep),
            Codec.DOUBLE.optionalFieldOf("sell_share", DEFAULT_SELL_SHARE).forGetter(ApprenticeBalance::sellShare),
            BalanceData.WHOLE.optionalFieldOf("daily_sale_cap", DEFAULT_DAILY_SALE_CAP).forGetter(ApprenticeBalance::dailySaleCap),
            Work.CODEC.optionalFieldOf("work", DEFAULT_WORK).forGetter(ApprenticeBalance::work),
            Growth.CODEC.optionalFieldOf("growth", DEFAULT_GROWTH).forGetter(ApprenticeBalance::growth)
    ).apply(instance, ApprenticeBalance::new)));

    /** Set only inside {@link #withOverride}; read by {@link #current()} before the data. */
    private static volatile ApprenticeBalance override;

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static ApprenticeBalance current() {
        if (override != null) {
            return override;
        }
        return BalanceData.current(ModDatapackRegistries.APPRENTICE, DEFAULT);
    }

    /** For game tests: {@link #current()} returns {@code balance} while {@code action} runs, then the data again. */
    public static void withOverride(ApprenticeBalance balance, Runnable action) {
        ApprenticeBalance previous = override;
        override = balance;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }
}
