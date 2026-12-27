package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import net.minecraft.resources.ResourceLocation;

/**
 * The tunable numbers of the Cuélebre, the boss that sleeps on its gold: {@code data/mitofus/mitofus/cuelebre/default.json}.
 * It lunges at whoever robs its heap or shoots it from afar; led through a gap between two pillars its neck gets stuck and its throat is open.
 *
 * @param element            its fixed elemental type
 * @param health             its max health
 * @param armor              its armor
 * @param neckReach          how many blocks its head can get away from its heap
 * @param damageTaken        how much of a blow its scales let through (0.4 = 40 %)
 * @param openDamageTaken    the same while its throat is open: stuck or yawning (1.3 = 130 %)
 * @param theft              the piece of gold and who may hold it
 * @param lunge              its lunge after a theft or a shot, and its neck stuck in a gap
 * @param gaps               the four gaps around the heap
 * @param yawn               its yawn when nobody robs it
 * @param bite               its bite at whoever comes close
 * @param sweep              the sweep of its tail
 * @param phases             when its second and third phases begin and what they add
 * @param leftAlone          how it heals when nobody fights it
 * @param rising             how it wakes in its cave and rests after a defeat
 * @param defeat             its ending and the stone it leaves
 */
public record CuelebreBalance(ResourceLocation element, double health, double armor, double neckReach, double damageTaken,
                              double openDamageTaken, Theft theft, Lunge lunge, Gaps gaps, Yawn yawn, Blow bite, Blow sweep,
                              Phases phases, LeftAlone leftAlone, BossBalance.Rising rising, Defeat defeat) {
    private static final double MAX_DAMAGE = 40.0;
    private static final int MAX_SECONDS = 600;
    /** Health is a float and the thresholds are doubles: without it, exactly 66 % would miss by a rounding. */
    private static final double THRESHOLD_TOLERANCE = 1.0E-6;

    /**
     * Using the heap (within {@code heapRadius} blocks of its middle) takes one piece. {@code warningTicks} later the head
     * lunges. The piece goes back after {@code pieceSeconds}, or at once if the thief is {@code leaveRange} blocks away.
     */
    public record Theft(double heapRadius, int warningTicks, int pieceSeconds, double leaveRange) {
        public Theft {
            check("theft.heap_radius", heapRadius, 0.5, 6.0);
            check("theft.warning_ticks", warningTicks, 1, 200);
            check("theft.piece_seconds", pieceSeconds, 1, 60);
            check("theft.leave_range", leaveRange, 1.0, 64.0);
        }

        static final Codec<Theft> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.fieldOf("heap_radius").forGetter(Theft::heapRadius),
                BalanceData.WHOLE.fieldOf("warning_ticks").forGetter(Theft::warningTicks),
                BalanceData.WHOLE.fieldOf("piece_seconds").forGetter(Theft::pieceSeconds),
                Codec.DOUBLE.fieldOf("leave_range").forGetter(Theft::leaveRange)
        ).apply(instance, Theft::new)));
    }

    /**
     * The head moves {@code speed} blocks a tick, hits for {@code damage} and goes home at {@code returnSpeed}. A gap holds it for
     * {@code stuckSeconds}. A shield that stops it, or the wing beat, is down for {@code shieldDownSeconds}.
     */
    public record Lunge(double speed, double damage, double returnSpeed, int stuckSeconds, int shieldDownSeconds, Shots shots) {
        public Lunge {
            check("lunge.speed", speed, 0.05, 2.0);
            check("lunge.damage", damage, 0.0, MAX_DAMAGE);
            check("lunge.return_speed", returnSpeed, 0.05, 2.0);
            check("lunge.stuck_seconds", stuckSeconds, 1, 60);
            check("lunge.shield_down_seconds", shieldDownSeconds, 0, 60);
        }

        static final Codec<Lunge> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.fieldOf("speed").forGetter(Lunge::speed),
                Codec.DOUBLE.fieldOf("damage").forGetter(Lunge::damage),
                Codec.DOUBLE.fieldOf("return_speed").forGetter(Lunge::returnSpeed),
                BalanceData.WHOLE.fieldOf("stuck_seconds").forGetter(Lunge::stuckSeconds),
                BalanceData.WHOLE.fieldOf("shield_down_seconds").forGetter(Lunge::shieldDownSeconds),
                Shots.CODEC.fieldOf("shots").forGetter(Lunge::shots)
        ).apply(instance, Lunge::new)));
    }

    /**
     * It also lunges at whoever shoots it from more than {@code beyondBlows} blocks past the reach of its other blows, at most
     * once every {@code everySeconds}.
     */
    public record Shots(double beyondBlows, int everySeconds) {
        public Shots {
            check("lunge.shots.beyond_blows", beyondBlows, 0.0, 32.0);
            check("lunge.shots.every_seconds", everySeconds, 1, MAX_SECONDS);
        }

        static final Codec<Shots> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.fieldOf("beyond_blows").forGetter(Shots::beyondBlows),
                BalanceData.WHOLE.fieldOf("every_seconds").forGetter(Shots::everySeconds)
        ).apply(instance, Shots::new)));
    }

    /** Places, not blocks: north, east, south and west of the heap, {@code distance} blocks from its middle, {@code width} wide and {@code height} high. */
    public record Gaps(double distance, double width, double height) {
        public Gaps {
            check("gaps.distance", distance, 3.0, 32.0);
            check("gaps.width", width, 1.0, 6.0);
            check("gaps.height", height, 1.0, 16.0);
        }

        static final Codec<Gaps> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.fieldOf("distance").forGetter(Gaps::distance),
                Codec.DOUBLE.fieldOf("width").forGetter(Gaps::width),
                Codec.DOUBLE.fieldOf("height").forGetter(Gaps::height)
        ).apply(instance, Gaps::new)));
    }

    /** After {@code afterSeconds} without a theft it yawns for {@code seconds}. */
    public record Yawn(int afterSeconds, int seconds) {
        public Yawn {
            check("yawn.after_seconds", afterSeconds, 1, MAX_SECONDS);
            check("yawn.seconds", seconds, 1, 60);
        }

        static final Codec<Yawn> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
                BalanceData.WHOLE.fieldOf("after_seconds").forGetter(Yawn::afterSeconds),
                BalanceData.WHOLE.fieldOf("seconds").forGetter(Yawn::seconds)
        ).apply(instance, Yawn::new)));
    }

    /**
     * A bite or a tail sweep: it turns to a player within {@code range} blocks of the heap, warns for {@code warningTicks} and
     * then hits everyone in range within {@code arc} degrees of where it aimed, pushing them away by {@code push}.
     */
    public record Blow(int warningTicks, double range, double arc, double damage, double push, int everySeconds) {
        public Blow {
            check("warning_ticks", warningTicks, 1, 200);
            check("range", range, 1.0, 16.0);
            check("arc", arc, 1.0, 360.0);
            check("damage", damage, 0.0, MAX_DAMAGE);
            check("push", push, 0.0, 5.0);
            check("every_seconds", everySeconds, 1, MAX_SECONDS);
        }

        static final Codec<Blow> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
                BalanceData.WHOLE.fieldOf("warning_ticks").forGetter(Blow::warningTicks),
                Codec.DOUBLE.fieldOf("range").forGetter(Blow::range),
                Codec.DOUBLE.fieldOf("arc").forGetter(Blow::arc),
                Codec.DOUBLE.fieldOf("damage").forGetter(Blow::damage),
                Codec.DOUBLE.fieldOf("push").forGetter(Blow::push),
                BalanceData.WHOLE.fieldOf("every_seconds").forGetter(Blow::everySeconds)
        ).apply(instance, Blow::new)));
    }

    /**
     * A cone of bad breath: it warns for {@code warningTicks} and then lasts {@code seconds}, hurting for {@code damagePerSecond}
     * whoever stays within {@code range} blocks of the heap and {@code arc} degrees of where it aimed. It never kills.
     */
    public record Hiss(int warningTicks, double range, double arc, double damagePerSecond, int seconds, int everySeconds) {
        public Hiss {
            check("hiss.warning_ticks", warningTicks, 1, 200);
            check("hiss.range", range, 1.0, 16.0);
            check("hiss.arc", arc, 1.0, 360.0);
            check("hiss.damage_per_second", damagePerSecond, 0.0, MAX_DAMAGE);
            check("hiss.seconds", seconds, 1, 60);
            check("hiss.every_seconds", everySeconds, 1, MAX_SECONDS);
        }

        static final Codec<Hiss> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
                BalanceData.WHOLE.fieldOf("warning_ticks").forGetter(Hiss::warningTicks),
                Codec.DOUBLE.fieldOf("range").forGetter(Hiss::range),
                Codec.DOUBLE.fieldOf("arc").forGetter(Hiss::arc),
                Codec.DOUBLE.fieldOf("damage_per_second").forGetter(Hiss::damagePerSecond),
                BalanceData.WHOLE.fieldOf("seconds").forGetter(Hiss::seconds),
                BalanceData.WHOLE.fieldOf("every_seconds").forGetter(Hiss::everySeconds)
        ).apply(instance, Hiss::new)));
    }

    /**
     * From {@code twoHealth} of its health it hisses, and a gap that held it stays closed for {@code rubbleSeconds}. From
     * {@code threeHealth} its wings are open: the lunge goes at {@code lungeSpeed} blocks a tick and it beats them.
     */
    public record Phases(double twoHealth, double threeHealth, Hiss hiss, int rubbleSeconds, double lungeSpeed, Blow wingBeat) {
        public Phases {
            check("phases.two_health", twoHealth, 0.0, 1.0);
            check("phases.three_health", threeHealth, 0.0, 1.0);
            check("phases.rubble_seconds", rubbleSeconds, 0, MAX_SECONDS);
            check("phases.lunge_speed", lungeSpeed, 0.05, 2.0);
            if (threeHealth > twoHealth) {
                throw new IllegalArgumentException("phases.three_health must not be above two_health: " + threeHealth + ", " + twoHealth);
            }
        }

        static final Codec<Phases> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.fieldOf("two_health").forGetter(Phases::twoHealth),
                Codec.DOUBLE.fieldOf("three_health").forGetter(Phases::threeHealth),
                Hiss.CODEC.fieldOf("hiss").forGetter(Phases::hiss),
                BalanceData.WHOLE.fieldOf("rubble_seconds").forGetter(Phases::rubbleSeconds),
                Codec.DOUBLE.fieldOf("lunge_speed").forGetter(Phases::lungeSpeed),
                Blow.CODEC.fieldOf("wing_beat").forGetter(Phases::wingBeat)
        ).apply(instance, Phases::new)));

        /** The phase (1 to 3) at a health fraction. */
        public int at(double healthFraction) {
            return healthFraction <= threeHealth + THRESHOLD_TOLERANCE ? 3 : healthFraction <= twoHealth + THRESHOLD_TOLERANCE ? 2 : 1;
        }
    }

    /** Not hurt or robbed for {@code afterSeconds}, it heals {@code regenPercent} percent of its max health a second. */
    public record LeftAlone(double regenPercent, double afterSeconds) {
        public LeftAlone {
            check("left_alone.regen_percent", regenPercent, 0.0, 100.0);
            check("left_alone.after_seconds", afterSeconds, 0.0, MAX_SECONDS);
        }

        static final Codec<LeftAlone> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.fieldOf("regen_percent").forGetter(LeftAlone::regenPercent),
                Codec.DOUBLE.fieldOf("after_seconds").forGetter(LeftAlone::afterSeconds)
        ).apply(instance, LeftAlone::new)));
    }

    /** Its ending lasts {@code endingTicks}. Its stone heals {@code stoneHeal} health and then rests {@code stoneRestSeconds}. */
    public record Defeat(int endingTicks, double stoneHeal, int stoneRestSeconds) {
        public Defeat {
            check("defeat.ending_ticks", endingTicks, 20, 400);
            check("defeat.stone_heal", stoneHeal, 0.0, 1024.0);
            check("defeat.stone_rest_seconds", stoneRestSeconds, 0, 3600);
        }

        static final Codec<Defeat> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
                BalanceData.WHOLE.fieldOf("ending_ticks").forGetter(Defeat::endingTicks),
                Codec.DOUBLE.fieldOf("stone_heal").forGetter(Defeat::stoneHeal),
                BalanceData.WHOLE.fieldOf("stone_rest_seconds").forGetter(Defeat::stoneRestSeconds)
        ).apply(instance, Defeat::new)));
    }

    /** The Cuélebre as designed on 2026-12-26 and changed after Orijua played it on 2026-12-27; every number is a trial value. */
    public static final CuelebreBalance DEFAULT = new CuelebreBalance(Mitofus.id("lightning"), 200.0, 10.0, 13.0, 0.4, 1.3,
            new Theft(2.5, 20, 10, 24.0), new Lunge(0.55, 7.0, 0.4, 5, 3, new Shots(0.0, 8)), new Gaps(8.0, 2.0, 4.0), new Yawn(25, 3),
            new Blow(18, 4.5, 100.0, 7.0, 0.0, 4), new Blow(20, 5.5, 180.0, 5.0, 0.7, 9),
            new Phases(0.66, 0.33, new Hiss(26, 9.0, 70.0, 2.0, 3, 14), 20, 0.7, new Blow(24, 6.5, 120.0, 6.0, 1.2, 8)),
            new LeftAlone(2.0, 30.0), new BossBalance.Rising(10.0, 3, 1200, 30, 24, 2), new Defeat(80, 6.0, 120));

    public CuelebreBalance {
        check("health", health, 1.0, 1024.0);
        check("armor", armor, 0.0, 30.0);
        check("neck_reach", neckReach, 1.0, 32.0);
        check("damage_taken", damageTaken, 0.0, 1.0);
        check("open_damage_taken", openDamageTaken, 1.0, 5.0);
        if (gaps.distance() >= neckReach) {
            throw new IllegalArgumentException("gaps.distance must be below neck_reach: " + gaps.distance() + ", " + neckReach);
        }
    }

    private static void check(String name, double value, double min, double max) {
        if (!(value >= min && value <= max)) {
            throw new IllegalArgumentException(name + " must be between " + min + " and " + max + ": " + value);
        }
    }

    public int outOfCombatTicks() {
        return (int) Math.round(leftAlone.afterSeconds() * 20);
    }

    /** The shape of {@code data/mitofus/mitofus/cuelebre/default.json}. */
    public static final Codec<CuelebreBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("element").forGetter(CuelebreBalance::element),
            Codec.DOUBLE.fieldOf("health").forGetter(CuelebreBalance::health),
            Codec.DOUBLE.fieldOf("armor").forGetter(CuelebreBalance::armor),
            Codec.DOUBLE.fieldOf("neck_reach").forGetter(CuelebreBalance::neckReach),
            Codec.DOUBLE.fieldOf("damage_taken").forGetter(CuelebreBalance::damageTaken),
            Codec.DOUBLE.fieldOf("open_damage_taken").forGetter(CuelebreBalance::openDamageTaken),
            Theft.CODEC.fieldOf("theft").forGetter(CuelebreBalance::theft),
            Lunge.CODEC.fieldOf("lunge").forGetter(CuelebreBalance::lunge),
            Gaps.CODEC.fieldOf("gaps").forGetter(CuelebreBalance::gaps),
            Yawn.CODEC.fieldOf("yawn").forGetter(CuelebreBalance::yawn),
            Blow.CODEC.fieldOf("bite").forGetter(CuelebreBalance::bite),
            Blow.CODEC.fieldOf("sweep").forGetter(CuelebreBalance::sweep),
            Phases.CODEC.fieldOf("phases").forGetter(CuelebreBalance::phases),
            LeftAlone.CODEC.fieldOf("left_alone").forGetter(CuelebreBalance::leftAlone),
            BossBalance.Rising.CODEC.fieldOf("rising").forGetter(CuelebreBalance::rising),
            Defeat.CODEC.fieldOf("defeat").forGetter(CuelebreBalance::defeat)
    ).apply(instance, CuelebreBalance::new)));

    /** Set only inside {@link #withOverride}; read by {@link #current()} before the data. */
    private static volatile CuelebreBalance override;

    public static CuelebreBalance current() {
        if (override != null) {
            return override;
        }
        return BalanceData.current(ModDatapackRegistries.CUELEBRE, DEFAULT);
    }

    /** For game tests: {@link #current()} returns {@code balance} while {@code action} runs. */
    public static void withOverride(CuelebreBalance balance, Runnable action) {
        CuelebreBalance previous = override;
        override = balance;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }
}
