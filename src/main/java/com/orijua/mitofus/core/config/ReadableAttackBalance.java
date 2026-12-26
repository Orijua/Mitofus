package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import net.minecraft.resources.ResourceLocation;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The readable attacks of common mobs (feature.mob.ReadableAttacks): which vanilla mobs warn before they strike, how long the
 * warning and the recovery after it last, and the one sound at the start of each warning. Every value is a trial, tuned in
 * {@code data/mitofus/mitofus/readable_attack/default.json}. Times are server ticks (20 = 1 s).
 *
 * @param dimensions the worlds where the attacks warn; empty means every world
 * @param melee      the melee profiles, each with its own mobs; a mob is in at most one, and one in none keeps its vanilla attack.
 *                   Only zombies and wolves can warn (a wolf only while it is untamed and after a player)
 * @param archer     the skeletons' drawn shot: only the sound, the vanilla draw is already the warning
 */
public record ReadableAttackBalance(List<ResourceLocation> dimensions, List<Melee> melee, Draw archer) {
    public static final int MIN_WINDUP = 4;
    public static final int MAX_WINDUP = 60;
    public static final int MAX_RECOVERY = 60;
    public static final double MAX_START_DISTANCE = 4.0;
    public static final double MAX_LUNGE = 3.0;
    public static final double MIN_ADVANCE_SPEED = 0.5;
    public static final double MAX_ADVANCE_SPEED = 2.0;
    public static final int MAX_STRIKE_TICKS = 10;
    public static final int MIN_ARC = 10;
    public static final int ALL_ROUND = 360;
    public static final float MAX_VOLUME = 2.0f;
    public static final float MIN_PITCH = 0.5f;
    public static final float MAX_PITCH = 2.0f;

    public static final ReadableAttackBalance DEFAULT = new ReadableAttackBalance(List.of(),
            List.of(new Melee(List.of(mc("zombie"), mc("husk"), mc("zombie_villager")), 13, 10, mc("entity.zombie.ambient"), 0.8f, 0.7f,
                            2.6, 9, 2.5, 4, 50, 1.0, 1.4, 1.0),
                    new Melee(List.of(mc("wolf")), 13, 8, mc("entity.wolf.growl"), 0.8f, 1.0f, 0, 8, 0, 1, 50, 0, 1.3, 1.0)),
            new Draw(List.of(mc("skeleton"), mc("stray")), mc("item.crossbow.loading_start"), 0.6f, 1.2f));

    public ReadableAttackBalance {
        if (dimensions == null || melee == null || archer == null) {
            throw new IllegalArgumentException("dimensions, melee and archer are required");
        }
        dimensions = List.copyOf(dimensions);
        melee = List.copyOf(melee);
        Set<ResourceLocation> listed = new HashSet<>();
        for (Melee profile : melee) {
            for (ResourceLocation entity : profile.entities()) {
                if (!listed.add(entity)) {
                    throw new IllegalArgumentException(entity + " is listed twice in melee");
                }
            }
        }
    }

    /** The melee profile that lists the entity type {@code entity}, if one does. */
    public Optional<Melee> meleeFor(ResourceLocation entity) {
        return melee.stream().filter(profile -> profile.entities().contains(entity)).findFirst();
    }

    /** Whether the attacks warn in the world {@code dimension}: every world when the list is empty. */
    public boolean appliesIn(ResourceLocation dimension) {
        return dimensions.isEmpty() || dimensions.contains(dimension);
    }

    private static ResourceLocation mc(String path) {
        return ResourceLocation.withDefaultNamespace(path);
    }

    private static void checkRange(String field, double value, double min, double max) {
        if (!(value >= min && value <= max)) {
            throw new IllegalArgumentException(field + " must be between " + min + " and " + max + ": " + value);
        }
    }

    private static void checkSound(float volume, float pitch) {
        if (!(volume > 0.0f && volume <= MAX_VOLUME)) {
            throw new IllegalArgumentException("volume must be above 0 and at most " + MAX_VOLUME + ": " + volume);
        }
        if (!(pitch >= MIN_PITCH && pitch <= MAX_PITCH)) {
            throw new IllegalArgumentException("pitch must be between " + MIN_PITCH + " and " + MAX_PITCH + ": " + pitch);
        }
    }

    /**
     * A melee profile: the mob's own hit lands once, {@code windupTicks} after the warning starts, on a target in reach and in
     * sight; then the mob stands for {@code recoveryTicks}. The other fields are optional; without them the mob warns in its
     * vanilla reach, stands still while it warns and hits all round.
     *
     * @param entities            the entity type ids of the profile (a type that cannot warn is ignored)
     * @param windupTicks         from the warning to the hit
     * @param recoveryTicks       the window to answer after the hit
     * @param sound               the one sound at the start of the warning
     * @param startDistance       how near the target must be for the warning to start, in blocks between centres; its vanilla reach
     *                            is always near enough (0 = only that), and a wolf also warns from where it can leap
     * @param advanceTicks        how much of the warning the mob keeps walking and turning
     * @param lungeBlocks         the longest push at the end of the warning, in blocks on flat ground (0 = none; a wolf leaps instead)
     * @param strikeTicks         for how many ticks from the end of the warning the hit can land
     * @param arcDegrees          the front the hit covers (360 = all round)
     * @param knockbackResistance the share of the knockback ignored from the warning until the strike ends (1 = all)
     * @param advanceSpeed        the mob's pace while it advances, against its walking pace (1 = the same; ground speed grows with its square)
     * @param lead                how much of the target's movement it aims ahead of (0 = strikes where the target is when it stops
     *                            turning; 1 = where it will be if it keeps walking the same way, so only a change of direction dodges)
     */
    public record Melee(List<ResourceLocation> entities, int windupTicks, int recoveryTicks, ResourceLocation sound,
                        float volume, float pitch, double startDistance, int advanceTicks, double lungeBlocks, int strikeTicks,
                        int arcDegrees, double knockbackResistance, double advanceSpeed, double lead) {
        public Melee {
            if (entities == null || sound == null) {
                throw new IllegalArgumentException("entities and sound are required");
            }
            entities = List.copyOf(entities);
            checkRange("windup_ticks", windupTicks, MIN_WINDUP, MAX_WINDUP);
            checkRange("recovery_ticks", recoveryTicks, 0, MAX_RECOVERY);
            checkRange("start_distance", startDistance, 0, MAX_START_DISTANCE);
            checkRange("advance_ticks", advanceTicks, 0, windupTicks);
            checkRange("lunge_blocks", lungeBlocks, 0, MAX_LUNGE);
            checkRange("strike_ticks", strikeTicks, 1, MAX_STRIKE_TICKS);
            checkRange("arc_degrees", arcDegrees, MIN_ARC, ALL_ROUND);
            checkRange("knockback_resistance", knockbackResistance, 0, 1);
            checkRange("advance_speed", advanceSpeed, MIN_ADVANCE_SPEED, MAX_ADVANCE_SPEED);
            checkRange("lead", lead, 0, 1);
            checkSound(volume, pitch);
        }

        /** Whether the mob stops turning after its advance: a lunge or a narrower front needs a fixed direction. */
        public boolean fixesDirection() {
            return lungeBlocks > 0 || arcDegrees < ALL_ROUND;
        }

        static final Codec<Melee> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
                ResourceLocation.CODEC.listOf().fieldOf("entities").forGetter(Melee::entities),
                BalanceData.WHOLE.fieldOf("windup_ticks").forGetter(Melee::windupTicks),
                BalanceData.WHOLE.fieldOf("recovery_ticks").forGetter(Melee::recoveryTicks),
                ResourceLocation.CODEC.fieldOf("sound").forGetter(Melee::sound),
                Codec.FLOAT.fieldOf("volume").forGetter(Melee::volume),
                Codec.FLOAT.fieldOf("pitch").forGetter(Melee::pitch),
                Codec.DOUBLE.optionalFieldOf("start_distance", 0.0).forGetter(Melee::startDistance),
                BalanceData.WHOLE.optionalFieldOf("advance_ticks", 0).forGetter(Melee::advanceTicks),
                Codec.DOUBLE.optionalFieldOf("lunge_blocks", 0.0).forGetter(Melee::lungeBlocks),
                BalanceData.WHOLE.optionalFieldOf("strike_ticks", 1).forGetter(Melee::strikeTicks),
                BalanceData.WHOLE.optionalFieldOf("arc_degrees", ALL_ROUND).forGetter(Melee::arcDegrees),
                Codec.DOUBLE.optionalFieldOf("knockback_resistance", 0.0).forGetter(Melee::knockbackResistance),
                Codec.DOUBLE.optionalFieldOf("advance_speed", 1.0).forGetter(Melee::advanceSpeed),
                Codec.DOUBLE.optionalFieldOf("lead", 0.0).forGetter(Melee::lead)
        ).apply(instance, Melee::new)));
    }

    /**
     * A bow family: one sound when the draw starts. The vanilla draw and release are kept as they are.
     *
     * @param entities the entity type ids of the family (a type that does not fit the family is ignored)
     * @param sound    the one sound at the start of each draw
     */
    public record Draw(List<ResourceLocation> entities, ResourceLocation sound, float volume, float pitch) {
        public Draw {
            if (entities == null || sound == null) {
                throw new IllegalArgumentException("entities and sound are required");
            }
            entities = List.copyOf(entities);
            checkSound(volume, pitch);
        }

        static final Codec<Draw> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
                ResourceLocation.CODEC.listOf().fieldOf("entities").forGetter(Draw::entities),
                ResourceLocation.CODEC.fieldOf("sound").forGetter(Draw::sound),
                Codec.FLOAT.fieldOf("volume").forGetter(Draw::volume),
                Codec.FLOAT.fieldOf("pitch").forGetter(Draw::pitch)
        ).apply(instance, Draw::new)));
    }

    /** The shape of {@code data/mitofus/mitofus/readable_attack/default.json}. */
    public static final Codec<ReadableAttackBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.listOf().optionalFieldOf("dimensions", List.of()).forGetter(ReadableAttackBalance::dimensions),
            Melee.CODEC.listOf().fieldOf("melee").forGetter(ReadableAttackBalance::melee),
            Draw.CODEC.fieldOf("archer").forGetter(ReadableAttackBalance::archer)
    ).apply(instance, ReadableAttackBalance::new)));

    /** Set only inside {@link #withOverride}; read by {@link #current()} before the data. */
    private static volatile ReadableAttackBalance override;

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static ReadableAttackBalance current() {
        if (override != null) {
            return override;
        }
        return BalanceData.current(ModDatapackRegistries.READABLE_ATTACK, DEFAULT);
    }

    /** For game tests: {@link #current()} returns {@code balance} while {@code action} runs, then the data again. */
    public static void withOverride(ReadableAttackBalance balance, Runnable action) {
        ReadableAttackBalance previous = override;
        override = balance;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }
}
