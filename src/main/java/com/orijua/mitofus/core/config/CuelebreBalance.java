package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import net.minecraft.resources.ResourceLocation;

/**
 * The tunable numbers of the Cuélebre, the boss that sleeps on its gold: {@code data/mitofus/mitofus/cuelebre/default.json}.
 * It lunges at whoever robs its heap; led through a gap between two pillars its neck gets stuck and its throat is open.
 *
 * @param element            its fixed elemental type
 * @param health             its max health
 * @param armor              its armor
 * @param neckReach          how many blocks its head can get away from its heap
 * @param damageTaken        how much of a blow its scales let through (0.4 = 40 %)
 * @param openDamageTaken    the same while its throat is open: stuck or yawning (1.3 = 130 %)
 * @param theft              the piece of gold and who may hold it
 * @param lunge              its lunge after a theft, and its neck stuck in a gap
 * @param gaps               the four gaps around the heap
 * @param yawn               its yawn when nobody robs it
 * @param bite               its bite at whoever comes close
 * @param sweep              the sweep of its tail
 * @param regenPercent       percent of its max health it heals per second when left alone
 * @param outOfCombatSeconds seconds without being hurt or robbed before it heals
 */
public record CuelebreBalance(ResourceLocation element, double health, double armor, double neckReach, double damageTaken,
                              double openDamageTaken, Theft theft, Lunge lunge, Gaps gaps, Yawn yawn, Blow bite, Blow sweep,
                              double regenPercent, double outOfCombatSeconds) {
    private static final double MAX_DAMAGE = 40.0;
    private static final int MAX_SECONDS = 600;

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

    /** The head moves {@code speed} blocks a tick, hits for {@code damage} and goes home at {@code returnSpeed}. A gap holds it for {@code stuckSeconds}. */
    public record Lunge(double speed, double damage, double returnSpeed, int stuckSeconds) {
        public Lunge {
            check("lunge.speed", speed, 0.05, 2.0);
            check("lunge.damage", damage, 0.0, MAX_DAMAGE);
            check("lunge.return_speed", returnSpeed, 0.05, 2.0);
            check("lunge.stuck_seconds", stuckSeconds, 1, 60);
        }

        static final Codec<Lunge> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.fieldOf("speed").forGetter(Lunge::speed),
                Codec.DOUBLE.fieldOf("damage").forGetter(Lunge::damage),
                Codec.DOUBLE.fieldOf("return_speed").forGetter(Lunge::returnSpeed),
                BalanceData.WHOLE.fieldOf("stuck_seconds").forGetter(Lunge::stuckSeconds)
        ).apply(instance, Lunge::new)));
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

    /** The Cuélebre as designed on 2026-12-26; every number is a trial value. */
    public static final CuelebreBalance DEFAULT = new CuelebreBalance(Mitofus.id("lightning"), 200.0, 10.0, 13.0, 0.4, 1.3,
            new Theft(2.5, 20, 10, 24.0), new Lunge(0.55, 7.0, 0.4, 5), new Gaps(8.0, 2.0, 4.0), new Yawn(25, 3),
            new Blow(18, 4.5, 100.0, 7.0, 0.0, 4), new Blow(20, 5.5, 180.0, 5.0, 0.7, 9), 2.0, 30.0);

    public CuelebreBalance {
        check("health", health, 1.0, 1024.0);
        check("armor", armor, 0.0, 30.0);
        check("neck_reach", neckReach, 1.0, 32.0);
        check("damage_taken", damageTaken, 0.0, 1.0);
        check("open_damage_taken", openDamageTaken, 1.0, 5.0);
        check("regen_percent", regenPercent, 0.0, 100.0);
        check("out_of_combat_seconds", outOfCombatSeconds, 0.0, MAX_SECONDS);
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
        return (int) Math.round(outOfCombatSeconds * 20);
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
            Codec.DOUBLE.fieldOf("regen_percent").forGetter(CuelebreBalance::regenPercent),
            Codec.DOUBLE.fieldOf("out_of_combat_seconds").forGetter(CuelebreBalance::outOfCombatSeconds)
    ).apply(instance, CuelebreBalance::new)));

    public static CuelebreBalance current() {
        return BalanceData.current(ModDatapackRegistries.CUELEBRE, DEFAULT);
    }
}
