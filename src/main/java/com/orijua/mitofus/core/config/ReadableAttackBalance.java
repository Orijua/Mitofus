package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * The readable attacks of common mobs (feature.mob.ReadableAttacks): which vanilla mobs warn before they strike, how long the
 * warning and the recovery after it last, and the one sound at the start of each warning. Every value is a trial, tuned in
 * {@code data/mitofus/mitofus/readable_attack/default.json}. Times are server ticks (20 = 1 s).
 *
 * @param dimensions the worlds where the attacks warn; empty means every world
 * @param zombie     the zombies' overhead swing
 * @param wolf       the hostile wolf's bite (only an untamed wolf that is after a player)
 * @param archer     the skeletons' drawn shot: only the sound, the vanilla draw is already the warning
 */
public record ReadableAttackBalance(List<ResourceLocation> dimensions, Melee zombie, Melee wolf, Draw archer) {
    public static final int MIN_WINDUP = 4;
    public static final int MAX_WINDUP = 60;
    public static final int MAX_RECOVERY = 60;
    public static final float MAX_VOLUME = 2.0f;
    public static final float MIN_PITCH = 0.5f;
    public static final float MAX_PITCH = 2.0f;

    public static final ReadableAttackBalance DEFAULT = new ReadableAttackBalance(List.of(),
            new Melee(List.of(mc("zombie"), mc("husk"), mc("zombie_villager")), 20, 16, mc("entity.zombie.ambient"), 0.8f, 0.7f),
            new Melee(List.of(mc("wolf")), 16, 12, mc("entity.wolf.growl"), 0.8f, 1.0f),
            new Draw(List.of(mc("skeleton"), mc("stray")), mc("item.crossbow.loading_start"), 0.6f, 1.2f));

    public ReadableAttackBalance {
        if (dimensions == null || zombie == null || wolf == null || archer == null) {
            throw new IllegalArgumentException("dimensions, zombie, wolf and archer are required");
        }
        dimensions = List.copyOf(dimensions);
    }

    /** Whether the attacks warn in the world {@code dimension}: every world when the list is empty. */
    public boolean appliesIn(ResourceLocation dimension) {
        return dimensions.isEmpty() || dimensions.contains(dimension);
    }

    private static ResourceLocation mc(String path) {
        return ResourceLocation.withDefaultNamespace(path);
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
     * A melee family: the existing hit lands once, {@code windupTicks} after the warning starts, on a target still in reach
     * and in sight; then the mob stands for {@code recoveryTicks}.
     *
     * @param entities      the entity type ids of the family (a type that does not fit the family is ignored)
     * @param windupTicks   from the warning to the hit
     * @param recoveryTicks the window to answer after the hit
     * @param sound         the one sound at the start of the warning
     */
    public record Melee(List<ResourceLocation> entities, int windupTicks, int recoveryTicks, ResourceLocation sound,
                        float volume, float pitch) {
        public Melee {
            if (entities == null || sound == null) {
                throw new IllegalArgumentException("entities and sound are required");
            }
            entities = List.copyOf(entities);
            if (windupTicks < MIN_WINDUP || windupTicks > MAX_WINDUP) {
                throw new IllegalArgumentException("windup_ticks must be between " + MIN_WINDUP + " and " + MAX_WINDUP + ": " + windupTicks);
            }
            if (recoveryTicks < 0 || recoveryTicks > MAX_RECOVERY) {
                throw new IllegalArgumentException("recovery_ticks must be between 0 and " + MAX_RECOVERY + ": " + recoveryTicks);
            }
            checkSound(volume, pitch);
        }

        static final Codec<Melee> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
                ResourceLocation.CODEC.listOf().fieldOf("entities").forGetter(Melee::entities),
                BalanceData.WHOLE.fieldOf("windup_ticks").forGetter(Melee::windupTicks),
                BalanceData.WHOLE.fieldOf("recovery_ticks").forGetter(Melee::recoveryTicks),
                ResourceLocation.CODEC.fieldOf("sound").forGetter(Melee::sound),
                Codec.FLOAT.fieldOf("volume").forGetter(Melee::volume),
                Codec.FLOAT.fieldOf("pitch").forGetter(Melee::pitch)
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
            Melee.CODEC.fieldOf("zombie").forGetter(ReadableAttackBalance::zombie),
            Melee.CODEC.fieldOf("wolf").forGetter(ReadableAttackBalance::wolf),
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
