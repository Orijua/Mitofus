package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * The tunable numbers of La Tarasca, the region boss of the northern plateau (#403): {@code data/mitofus/mitofus/tarasca/default.json}.
 * Its mechanic is shell and charge: it charges, and right after a charge it is dazed and takes more damage; from phase two it
 * also hides in its shell (no damage) and rolls; in phase three each charge and roll ends in a burst of rubble.
 *
 * @param element               its fixed elemental type
 * @param phaseTwoHealth        phase two starts at or below this fraction of max health
 * @param phaseThreeHealth      phase three starts at or below this fraction (below {@code phaseTwoHealth})
 * @param charge                its charge
 * @param roll                  its shell roll (phases two and three)
 * @param rubble                the rubble burst where a charge or a roll ends (phase three)
 * @param dazedDamageTaken      how much of a blow it takes while dazed (1.5 = 150 %)
 * @param phaseThreeSpeedBonus  extra movement speed in phase three (0.2 = +20 %)
 * @param regenPercent          percent of its max health it heals per second when left alone
 * @param outOfCombatSeconds    seconds without being hurt before it heals
 * @param rising                how it digs out at the Tarasca's Hollow
 */
public record TarascaBalance(ResourceLocation element, double phaseTwoHealth, double phaseThreeHealth, Charge charge, Roll roll,
                             Rubble rubble, double dazedDamageTaken, double phaseThreeSpeedBonus, double regenPercent,
                             double outOfCombatSeconds, BossBalance.Rising rising) {
    public static final double MAX_DAMAGE = 40.0;
    public static final int MAX_SECONDS = 600;

    /**
     * It paws the ground for {@code windupTicks}, then runs at {@code speed} blocks a tick for up to {@code range} blocks or
     * until a wall; a hit deals {@code damage} and throws the player back by {@code knockback}; then it is dazed for
     * {@code dazeSeconds}. {@code everySeconds} is the time between charges in phases one, two and three.
     */
    public record Charge(int windupTicks, double range, double speed, double damage, double knockback, int dazeSeconds, List<Integer> everySeconds) {
        public Charge {
            everySeconds = List.copyOf(everySeconds);
            check("charge.windup_ticks", windupTicks, 0, 200);
            check("charge.range", range, 1.0, 48.0);
            check("charge.speed", speed, 0.05, 2.0);
            check("charge.damage", damage, 0.0, MAX_DAMAGE);
            check("charge.knockback", knockback, 0.0, 5.0);
            check("charge.daze_seconds", dazeSeconds, 0, 30);
            if (everySeconds.size() != 3) {
                throw new IllegalArgumentException("charge.every_seconds must list phases one, two and three: " + everySeconds);
            }
            everySeconds.forEach(s -> check("charge.every_seconds", s, 1, MAX_SECONDS));
        }

        /** Ticks between two charges in {@code phase} (1 to 3). */
        public int intervalTicks(int phase) {
            return everySeconds.get(Math.clamp(phase, 1, 3) - 1) * 20;
        }

        /** Ticks a charge can last at most: its range at its speed. */
        public int maxTicks() {
            return (int) Math.ceil(range / speed);
        }

        static final Codec<Charge> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
                BalanceData.WHOLE.fieldOf("windup_ticks").forGetter(Charge::windupTicks),
                Codec.DOUBLE.fieldOf("range").forGetter(Charge::range),
                Codec.DOUBLE.fieldOf("speed").forGetter(Charge::speed),
                Codec.DOUBLE.fieldOf("damage").forGetter(Charge::damage),
                Codec.DOUBLE.fieldOf("knockback").forGetter(Charge::knockback),
                BalanceData.WHOLE.fieldOf("daze_seconds").forGetter(Charge::dazeSeconds),
                BalanceData.WHOLE.listOf().fieldOf("every_seconds").forGetter(Charge::everySeconds)
        ).apply(instance, Charge::new)));
    }

    /** Every {@code everySeconds} it hides in its shell and rolls at the player for {@code durationSeconds} at {@code speed}, hurting on contact. */
    public record Roll(int everySeconds, int durationSeconds, double speed, double damage) {
        public Roll {
            check("roll.every_seconds", everySeconds, 1, MAX_SECONDS);
            check("roll.duration_seconds", durationSeconds, 1, 30);
            check("roll.speed", speed, 0.05, 2.0);
            check("roll.damage", damage, 0.0, MAX_DAMAGE);
        }

        static final Codec<Roll> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
                BalanceData.WHOLE.fieldOf("every_seconds").forGetter(Roll::everySeconds),
                BalanceData.WHOLE.fieldOf("duration_seconds").forGetter(Roll::durationSeconds),
                Codec.DOUBLE.fieldOf("speed").forGetter(Roll::speed),
                Codec.DOUBLE.fieldOf("damage").forGetter(Roll::damage)
        ).apply(instance, Roll::new)));
    }

    /** Players within {@code radius} blocks take {@code damage} and are slowed for {@code slowSeconds}. */
    public record Rubble(double radius, double damage, int slowSeconds) {
        public Rubble {
            check("rubble.radius", radius, 0.5, 16.0);
            check("rubble.damage", damage, 0.0, MAX_DAMAGE);
            check("rubble.slow_seconds", slowSeconds, 0, 30);
        }

        static final Codec<Rubble> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.fieldOf("radius").forGetter(Rubble::radius),
                Codec.DOUBLE.fieldOf("damage").forGetter(Rubble::damage),
                BalanceData.WHOLE.fieldOf("slow_seconds").forGetter(Rubble::slowSeconds)
        ).apply(instance, Rubble::new)));
    }

    /** La Tarasca as designed on 2026-12-11: Earth, any time of day, never below level 25. */
    public static final TarascaBalance DEFAULT = new TarascaBalance(Mitofus.id("earth"), 0.66, 0.33,
            new Charge(20, 16.0, 0.6, 12.0, 1.5, 3, List.of(10, 8, 6)), new Roll(12, 3, 0.45, 10.0), new Rubble(3.0, 6.0, 2),
            1.5, 0.2, 2.0, 10.0, new BossBalance.Rising(10.0, 3, 1200, 30, 25, 2));

    public TarascaBalance {
        if (!(phaseThreeHealth > 0.0 && phaseThreeHealth < phaseTwoHealth && phaseTwoHealth < 1.0)) {
            throw new IllegalArgumentException("need 0 < phase_three_health < phase_two_health < 1: " + phaseTwoHealth + ", " + phaseThreeHealth);
        }
        check("dazed_damage_taken", dazedDamageTaken, 1.0, 5.0);
        check("phase_three_speed_bonus", phaseThreeSpeedBonus, 0.0, 2.0);
        check("regen_percent", regenPercent, 0.0, 100.0);
        check("out_of_combat_seconds", outOfCombatSeconds, 0.0, MAX_SECONDS);
    }

    private static void check(String name, double value, double min, double max) {
        if (!(value >= min && value <= max)) {
            throw new IllegalArgumentException(name + " must be between " + min + " and " + max + ": " + value);
        }
    }

    /** Health is a float: a boss left at exactly 66 % of its max must not read as a hair above it. */
    private static final double THRESHOLD_TOLERANCE = 1.0E-6;

    /** The phase (1 to 3) at a health fraction. */
    public int phaseAt(double healthFraction) {
        return healthFraction <= phaseThreeHealth + THRESHOLD_TOLERANCE ? 3 : healthFraction <= phaseTwoHealth + THRESHOLD_TOLERANCE ? 2 : 1;
    }

    public int outOfCombatTicks() {
        return (int) Math.round(outOfCombatSeconds * 20);
    }

    /** The shape of {@code data/mitofus/mitofus/tarasca/default.json}. */
    public static final Codec<TarascaBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("element").forGetter(TarascaBalance::element),
            Codec.DOUBLE.fieldOf("phase_two_health").forGetter(TarascaBalance::phaseTwoHealth),
            Codec.DOUBLE.fieldOf("phase_three_health").forGetter(TarascaBalance::phaseThreeHealth),
            Charge.CODEC.fieldOf("charge").forGetter(TarascaBalance::charge),
            Roll.CODEC.fieldOf("roll").forGetter(TarascaBalance::roll),
            Rubble.CODEC.fieldOf("rubble").forGetter(TarascaBalance::rubble),
            Codec.DOUBLE.fieldOf("dazed_damage_taken").forGetter(TarascaBalance::dazedDamageTaken),
            Codec.DOUBLE.fieldOf("phase_three_speed_bonus").forGetter(TarascaBalance::phaseThreeSpeedBonus),
            Codec.DOUBLE.fieldOf("regen_percent").forGetter(TarascaBalance::regenPercent),
            Codec.DOUBLE.fieldOf("out_of_combat_seconds").forGetter(TarascaBalance::outOfCombatSeconds),
            BossBalance.Rising.CODEC.fieldOf("rising").forGetter(TarascaBalance::rising)
    ).apply(instance, TarascaBalance::new)));

    /** Set only inside {@link #withOverride}; read by {@link #current()} before the data. */
    private static volatile TarascaBalance override;

    public static TarascaBalance current() {
        if (override != null) {
            return override;
        }
        return BalanceData.current(ModDatapackRegistries.TARASCA, DEFAULT);
    }

    /** For game tests: {@link #current()} returns {@code balance} while {@code action} runs. */
    public static void withOverride(TarascaBalance balance, Runnable action) {
        TarascaBalance previous = override;
        override = balance;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }
}
