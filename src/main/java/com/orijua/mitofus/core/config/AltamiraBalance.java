package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import net.minecraft.resources.ResourceLocation;

/**
 * The Keeper of Altamira, the guardian of the cave's sanctum (feature.mob.AltamiraKeeper): how strong it is and its frost
 * burst. Its reward is the loot table {@code mitofus:entities/altamira_keeper}.
 *
 * @param levelsAbovePlayer     the Keeper's level is the nearest player's plus this (at least 1); it is always an elite
 * @param healthMultiplier      its health after its level, multiplied by this (1 = as any elite of its level)
 * @param burstIntervalSeconds  seconds between two frost bursts while it has a target
 * @param burstRadius           players within this many blocks are caught by a burst
 * @param burstDamage           damage of a burst (2 = one heart)
 * @param burstSlowSeconds      how long a burst slows its targets
 * @param burstSlowAmplifier    the slowness amplifier (0 = Slowness I)
 * @param burstWindupTicks      the warning before each burst: a frost ring grows out to the radius, and nothing lands until it
 *                              ends (24 = 1.2 s); less than the interval between bursts
 * @param burstWindupSound      the one quiet sound at the start of each warning
 * @param keeperElement         the Keeper's fixed element (an element_type id), whatever the biome around it
 */
public record AltamiraBalance(int levelsAbovePlayer, double healthMultiplier, int burstIntervalSeconds, double burstRadius,
                              double burstDamage, int burstSlowSeconds, int burstSlowAmplifier, int burstWindupTicks,
                              ResourceLocation burstWindupSound, ResourceLocation keeperElement) {
    public static final int MAX_LEVELS_ABOVE = 100;
    public static final double MAX_HEALTH_MULTIPLIER = 20.0;
    public static final int MIN_INTERVAL = 2;
    public static final int MAX_INTERVAL = 120;
    public static final double MAX_RADIUS = 16.0;
    public static final double MAX_DAMAGE = 40.0;
    public static final int MAX_SLOW_SECONDS = 30;
    public static final int MAX_SLOW_AMPLIFIER = 4;
    public static final int MIN_WINDUP = 4;
    public static final int MAX_WINDUP = 60;

    public static final AltamiraBalance DEFAULT = new AltamiraBalance(2, 3.0, 8, 6.0, 2.0, 3, 1, 24,
            ResourceLocation.withDefaultNamespace("block.powder_snow.place"), ResourceLocation.fromNamespaceAndPath("mitofus", "water"));

    public AltamiraBalance {
        if (levelsAbovePlayer < 0 || levelsAbovePlayer > MAX_LEVELS_ABOVE) {
            throw new IllegalArgumentException("levels_above_player must be between 0 and " + MAX_LEVELS_ABOVE + ": " + levelsAbovePlayer);
        }
        if (!(healthMultiplier >= 1.0 && healthMultiplier <= MAX_HEALTH_MULTIPLIER)) {
            throw new IllegalArgumentException("health_multiplier must be between 1 and " + MAX_HEALTH_MULTIPLIER + ": " + healthMultiplier);
        }
        if (burstIntervalSeconds < MIN_INTERVAL || burstIntervalSeconds > MAX_INTERVAL) {
            throw new IllegalArgumentException("burst_interval_seconds must be between " + MIN_INTERVAL + " and " + MAX_INTERVAL + ": " + burstIntervalSeconds);
        }
        if (!(burstRadius > 0.0 && burstRadius <= MAX_RADIUS)) {
            throw new IllegalArgumentException("burst_radius must be above 0 and at most " + MAX_RADIUS + ": " + burstRadius);
        }
        if (!(burstDamage >= 0.0 && burstDamage <= MAX_DAMAGE)) {
            throw new IllegalArgumentException("burst_damage must be between 0 and " + MAX_DAMAGE + ": " + burstDamage);
        }
        if (burstSlowSeconds < 0 || burstSlowSeconds > MAX_SLOW_SECONDS) {
            throw new IllegalArgumentException("burst_slow_seconds must be between 0 and " + MAX_SLOW_SECONDS + ": " + burstSlowSeconds);
        }
        if (burstSlowAmplifier < 0 || burstSlowAmplifier > MAX_SLOW_AMPLIFIER) {
            throw new IllegalArgumentException("burst_slow_amplifier must be between 0 and " + MAX_SLOW_AMPLIFIER + ": " + burstSlowAmplifier);
        }
        if (burstWindupTicks < MIN_WINDUP || burstWindupTicks > MAX_WINDUP || burstWindupTicks >= burstIntervalSeconds * 20) {
            throw new IllegalArgumentException("burst_windup_ticks must be between " + MIN_WINDUP + " and " + MAX_WINDUP
                    + " and shorter than the interval: " + burstWindupTicks);
        }
        if (burstWindupSound == null || keeperElement == null) {
            throw new IllegalArgumentException("burst_windup_sound and keeper_element are required");
        }
    }

    /** Ticks from one burst's impact to the next one's: the whole interval, warning included. */
    public int burstIntervalTicks() {
        return burstIntervalSeconds * 20;
    }

    /** The Keeper's level when the nearest player is at {@code playerLevel} (0 if there is none). */
    public int keeperLevel(int playerLevel) {
        return Math.max(1, playerLevel + levelsAbovePlayer);
    }

    /** The shape of {@code data/mitofus/mitofus/altamira/default.json}. */
    public static final Codec<AltamiraBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            BalanceData.WHOLE.fieldOf("levels_above_player").forGetter(AltamiraBalance::levelsAbovePlayer),
            Codec.DOUBLE.fieldOf("health_multiplier").forGetter(AltamiraBalance::healthMultiplier),
            BalanceData.WHOLE.fieldOf("burst_interval_seconds").forGetter(AltamiraBalance::burstIntervalSeconds),
            Codec.DOUBLE.fieldOf("burst_radius").forGetter(AltamiraBalance::burstRadius),
            Codec.DOUBLE.fieldOf("burst_damage").forGetter(AltamiraBalance::burstDamage),
            BalanceData.WHOLE.fieldOf("burst_slow_seconds").forGetter(AltamiraBalance::burstSlowSeconds),
            BalanceData.WHOLE.fieldOf("burst_slow_amplifier").forGetter(AltamiraBalance::burstSlowAmplifier),
            BalanceData.WHOLE.fieldOf("burst_windup_ticks").forGetter(AltamiraBalance::burstWindupTicks),
            ResourceLocation.CODEC.fieldOf("burst_windup_sound").forGetter(AltamiraBalance::burstWindupSound),
            ResourceLocation.CODEC.fieldOf("keeper_element").forGetter(AltamiraBalance::keeperElement)
    ).apply(instance, AltamiraBalance::new)));

    /** Set only inside {@link #withOverride}; read by {@link #current()} before the data. */
    private static volatile AltamiraBalance override;

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static AltamiraBalance current() {
        if (override != null) {
            return override;
        }
        return BalanceData.current(ModDatapackRegistries.ALTAMIRA, DEFAULT);
    }

    /** For game tests: {@link #current()} returns {@code balance} while {@code action} runs, then the data again. */
    public static void withOverride(AltamiraBalance balance, Runnable action) {
        AltamiraBalance previous = override;
        override = balance;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }
}
