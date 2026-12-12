package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import net.minecraft.resources.ResourceLocation;

/**
 * The tunable numbers of a region boss, one file per boss: {@code data/mitofus/mitofus/boss/<id>.json}. Every boss follows the
 * same scheme (three phases, a fixed element, one special mechanic). The mechanic fields are those of the first boss's
 * "raising the dead" (feature.mob.BoneLord); a boss with another mechanic will add its own when it exists.
 *
 * @param element               the boss's fixed elemental type (an element_type id): how skills hit it and how its wave hits
 * @param phaseTwoHealth        phase two starts at or below this fraction of max health
 * @param phaseThreeHealth      phase three starts at or below this fraction (below {@code phaseTwoHealth})
 * @param phaseTwoSummons       skeletons called once on entering phase two
 * @param waveRadius            players within this many blocks are caught by its area wave (phases two and three)
 * @param phaseTwoWaveDamage    damage of one wave in phase two (2 = one heart), before armor and elements
 * @param phaseTwoWaveSeconds   seconds between two waves in phase two
 * @param phaseThreeWaveDamage  the same in phase three
 * @param phaseThreeWaveSeconds the same in phase three
 * @param phaseThreeSpeedBonus  extra movement speed in phase three, as a fraction of the base (0.3 = +30 %)
 * @param guards                skeleton guards raised in phase three
 * @param guardedDamageTaken    fraction of the damage the boss takes while any guard lives (0.4 = 40 %)
 * @param guardRaiseSeconds     seconds after the last guard falls before new guards rise
 * @param regenPercent          percent of its max health it heals per second when left alone
 * @param outOfCombatSeconds    seconds without being hurt before it starts healing
 * @param rising                how it rises at its place in the world (optional in the file; the defaults otherwise)
 */
public record BossBalance(ResourceLocation element, double phaseTwoHealth, double phaseThreeHealth, int phaseTwoSummons,
                          double waveRadius, double phaseTwoWaveDamage, int phaseTwoWaveSeconds, double phaseThreeWaveDamage,
                          int phaseThreeWaveSeconds, double phaseThreeSpeedBonus, int guards, double guardedDamageTaken,
                          int guardRaiseSeconds, double regenPercent, double outOfCombatSeconds, Rising rising) {
    public static final ResourceLocation BONE_LORD = Mitofus.id("bone_lord");
    public static final int MAX_SUMMONS = 8;
    public static final double MAX_RADIUS = 16.0;
    public static final double MAX_DAMAGE = 40.0;
    public static final int MIN_INTERVAL = 1;
    public static final int MAX_SECONDS = 600;

    /** The Bone Lord as designed: Shadow, phases at 66 % and 33 %, two guards that leave it 40 % of the damage. */
    public static final BossBalance DEFAULT = new BossBalance(Mitofus.id("shadow"), 0.66, 0.33, 2,
            5.0, 6.0, 8, 8.0, 6, 0.3, 2, 0.4, 15, 2.0, 10.0, Rising.DEFAULT);

    /**
     * How a boss rises at its place in the world (the Lord of the Bones on the Field of the Fallen): at night, when a player
     * comes within {@code radius} blocks of its stone, after a warning of {@code warningSeconds}; never again before
     * {@code restSeconds} after its defeat. Its level is the nearest player's plus {@code levelsAbovePlayer}, never below
     * {@code minLevel}. Fully healed and with no player near for {@code sinkSeconds}, it sinks back into the stone.
     */
    public record Rising(double radius, int warningSeconds, int restSeconds, int sinkSeconds, int minLevel, int levelsAbovePlayer) {
        public static final int MAX_LEVEL = 1000;
        public static final int MAX_REST = 24_000 * 7 / 20;
        /** One in-game day of rest, a short warning, never below level 50: late-core content (Orijua, 2026-12-10). */
        public static final Rising DEFAULT = new Rising(8.0, 3, 1200, 30, 50, 2);

        public Rising {
            if (!(radius > 0.0 && radius <= MAX_RADIUS)) {
                throw new IllegalArgumentException("rising.radius must be above 0 and at most " + MAX_RADIUS + ": " + radius);
            }
            check("rising.warning_seconds", warningSeconds, 0, MAX_SECONDS);
            check("rising.rest_seconds", restSeconds, 0, MAX_REST);
            check("rising.sink_seconds", sinkSeconds, 1, MAX_SECONDS);
            check("rising.min_level", minLevel, 1, MAX_LEVEL);
            check("rising.levels_above_player", levelsAbovePlayer, 0, MAX_LEVEL);
        }

        /** Its own copy of the range check: calling the outer one would start BossBalance's class init in the middle of Rising's. */
        private static void check(String name, double value, double min, double max) {
            if (!(value >= min && value <= max)) {
                throw new IllegalArgumentException(name + " must be between " + min + " and " + max + ": " + value);
            }
        }

        /** The level it rises at with {@code playerLevel} as the nearest player's (0 with no player near). */
        public int level(int playerLevel) {
            return Math.min(MAX_LEVEL, Math.max(minLevel, playerLevel + levelsAbovePlayer));
        }

        static final Codec<Rising> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.fieldOf("radius").forGetter(Rising::radius),
                BalanceData.WHOLE.fieldOf("warning_seconds").forGetter(Rising::warningSeconds),
                BalanceData.WHOLE.fieldOf("rest_seconds").forGetter(Rising::restSeconds),
                BalanceData.WHOLE.fieldOf("sink_seconds").forGetter(Rising::sinkSeconds),
                BalanceData.WHOLE.fieldOf("min_level").forGetter(Rising::minLevel),
                BalanceData.WHOLE.fieldOf("levels_above_player").forGetter(Rising::levelsAbovePlayer)
        ).apply(instance, Rising::new)));
    }

    public BossBalance {
        check("phase_two_health", phaseTwoHealth, 0.0, 1.0);
        check("phase_three_health", phaseThreeHealth, 0.0, phaseTwoHealth);
        check("phase_two_summons", phaseTwoSummons, 0, MAX_SUMMONS);
        if (!(waveRadius > 0.0 && waveRadius <= MAX_RADIUS)) {
            throw new IllegalArgumentException("wave_radius must be above 0 and at most " + MAX_RADIUS + ": " + waveRadius);
        }
        check("phase_two_wave_damage", phaseTwoWaveDamage, 0.0, MAX_DAMAGE);
        check("phase_two_wave_seconds", phaseTwoWaveSeconds, MIN_INTERVAL, MAX_SECONDS);
        check("phase_three_wave_damage", phaseThreeWaveDamage, 0.0, MAX_DAMAGE);
        check("phase_three_wave_seconds", phaseThreeWaveSeconds, MIN_INTERVAL, MAX_SECONDS);
        check("phase_three_speed_bonus", phaseThreeSpeedBonus, 0.0, 2.0);
        check("guards", guards, 0, MAX_SUMMONS);
        check("guarded_damage_taken", guardedDamageTaken, 0.0, 1.0);
        check("guard_raise_seconds", guardRaiseSeconds, 0, MAX_SECONDS);
        check("regen_percent", regenPercent, 0.0, 100.0);
        check("out_of_combat_seconds", outOfCombatSeconds, 0.0, MAX_SECONDS);
    }

    private static void check(String name, double value, double min, double max) {
        // NaN fails both comparisons, so it is rejected too.
        if (!(value >= min && value <= max)) {
            throw new IllegalArgumentException(name + " must be between " + min + " and " + max + ": " + value);
        }
    }

    /** Health is a float: a boss left at exactly 66 % of its max must not read as a hair above it. */
    private static final double THRESHOLD_TOLERANCE = 1.0E-6;

    /** The phase (1, 2 or 3) that a boss at {@code healthFraction} of its max health is in. */
    public int phaseAt(double healthFraction) {
        if (healthFraction <= phaseThreeHealth + THRESHOLD_TOLERANCE) {
            return 3;
        }
        return healthFraction <= phaseTwoHealth + THRESHOLD_TOLERANCE ? 2 : 1;
    }

    /** Seconds between two waves in {@code phase}; 0 in phase one, which has no wave. */
    public int waveSeconds(int phase) {
        return phase >= 3 ? phaseThreeWaveSeconds : phase == 2 ? phaseTwoWaveSeconds : 0;
    }

    /** Damage of one wave in {@code phase}; 0 in phase one. */
    public double waveDamage(int phase) {
        return phase >= 3 ? phaseThreeWaveDamage : phase == 2 ? phaseTwoWaveDamage : 0.0;
    }

    /** The damage the boss takes from a hit of {@code amount}, with {@code guarded} true while any guard lives. */
    public float damageTaken(float amount, boolean guarded) {
        return guarded ? (float) (amount * guardedDamageTaken) : amount;
    }

    public int outOfCombatTicks() {
        return (int) Math.round(outOfCombatSeconds * 20.0);
    }

    /** The shape of {@code data/mitofus/mitofus/boss/<id>.json}. */
    public static final Codec<BossBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("element").forGetter(BossBalance::element),
            Codec.DOUBLE.fieldOf("phase_two_health").forGetter(BossBalance::phaseTwoHealth),
            Codec.DOUBLE.fieldOf("phase_three_health").forGetter(BossBalance::phaseThreeHealth),
            BalanceData.WHOLE.fieldOf("phase_two_summons").forGetter(BossBalance::phaseTwoSummons),
            Codec.DOUBLE.fieldOf("wave_radius").forGetter(BossBalance::waveRadius),
            Codec.DOUBLE.fieldOf("phase_two_wave_damage").forGetter(BossBalance::phaseTwoWaveDamage),
            BalanceData.WHOLE.fieldOf("phase_two_wave_seconds").forGetter(BossBalance::phaseTwoWaveSeconds),
            Codec.DOUBLE.fieldOf("phase_three_wave_damage").forGetter(BossBalance::phaseThreeWaveDamage),
            BalanceData.WHOLE.fieldOf("phase_three_wave_seconds").forGetter(BossBalance::phaseThreeWaveSeconds),
            Codec.DOUBLE.fieldOf("phase_three_speed_bonus").forGetter(BossBalance::phaseThreeSpeedBonus),
            BalanceData.WHOLE.fieldOf("guards").forGetter(BossBalance::guards),
            Codec.DOUBLE.fieldOf("guarded_damage_taken").forGetter(BossBalance::guardedDamageTaken),
            BalanceData.WHOLE.fieldOf("guard_raise_seconds").forGetter(BossBalance::guardRaiseSeconds),
            Codec.DOUBLE.fieldOf("regen_percent").forGetter(BossBalance::regenPercent),
            Codec.DOUBLE.fieldOf("out_of_combat_seconds").forGetter(BossBalance::outOfCombatSeconds),
            Rising.CODEC.optionalFieldOf("rising", Rising.DEFAULT).forGetter(BossBalance::rising)
    ).apply(instance, BossBalance::new)));

    /** Set only inside {@link #withOverride}; read by {@link #boneLord()} before the data. */
    private static volatile BossBalance override;

    /** The Bone Lord's numbers in force ({@code boss/bone_lord.json}), or {@link #DEFAULT} before a world is loaded. */
    public static BossBalance boneLord() {
        if (override != null) {
            return override;
        }
        return BalanceData.current(ModDatapackRegistries.BOSS, BONE_LORD, DEFAULT);
    }

    /** For game tests: {@link #boneLord()} returns {@code balance} while {@code action} runs, then the data again. */
    public static void withOverride(BossBalance balance, Runnable action) {
        BossBalance previous = override;
        override = balance;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }
}
