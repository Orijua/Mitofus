package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import net.minecraft.resources.ResourceLocation;

/**
 * The tunable numbers of the explorer's wristband ({@code data/mitofus/mitofus/accessory/explorer_wristband.json}). Trial values
 * of the approved design: Speed II for 3 seconds on the first hit after separating an enemy from its group, 10 seconds of
 * cooldown on the wearer; an enemy is separated when it had a hostile ally within 6 blocks in the last 5 seconds and has none at the hit.
 *
 * @param speedLevel              level of the Speed effect it grants (2 = Speed II)
 * @param speedSeconds            how long the Speed lasts
 * @param cooldownSeconds         seconds after a burst in which the same wearer gets no other; 0 = no cooldown
 * @param allyRadius              blocks within which another hostile mob counts as the enemy's group
 * @param separationWindowSeconds how recently the enemy must have had an ally near it for the hit to count as a separation
 */
public record ExplorerWristbandBalance(int speedLevel, int speedSeconds, int cooldownSeconds, double allyRadius, int separationWindowSeconds) {
    public static final int MAX_SPEED_LEVEL = 5;
    public static final int MAX_SECONDS = 60;
    public static final int MAX_COOLDOWN_SECONDS = 600;
    public static final double MAX_ALLY_RADIUS = 32.0;
    /** The one entry of the {@code accessory} registry that this record reads. */
    public static final ResourceLocation ID = Mitofus.id("explorer_wristband");

    public static final ExplorerWristbandBalance DEFAULT = new ExplorerWristbandBalance(2, 3, 10, 6.0, 5);

    public ExplorerWristbandBalance {
        if (speedLevel < 1 || speedLevel > MAX_SPEED_LEVEL) {
            throw new IllegalArgumentException("speedLevel must be between 1 and " + MAX_SPEED_LEVEL + ": " + speedLevel);
        }
        if (speedSeconds < 1 || speedSeconds > MAX_SECONDS) {
            throw new IllegalArgumentException("speedSeconds must be between 1 and " + MAX_SECONDS + ": " + speedSeconds);
        }
        if (cooldownSeconds < 0 || cooldownSeconds > MAX_COOLDOWN_SECONDS) {
            throw new IllegalArgumentException("cooldownSeconds must be between 0 and " + MAX_COOLDOWN_SECONDS + ": " + cooldownSeconds);
        }
        if (!(allyRadius >= 1.0 && allyRadius <= MAX_ALLY_RADIUS)) {
            throw new IllegalArgumentException("allyRadius must be between 1 and " + MAX_ALLY_RADIUS + ": " + allyRadius);
        }
        if (separationWindowSeconds < 1 || separationWindowSeconds > MAX_SECONDS) {
            throw new IllegalArgumentException("separationWindowSeconds must be between 1 and " + MAX_SECONDS + ": " + separationWindowSeconds);
        }
    }

    public static final Codec<ExplorerWristbandBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            BalanceData.WHOLE.fieldOf("speed_level").forGetter(ExplorerWristbandBalance::speedLevel),
            BalanceData.WHOLE.fieldOf("speed_seconds").forGetter(ExplorerWristbandBalance::speedSeconds),
            BalanceData.WHOLE.fieldOf("cooldown_seconds").forGetter(ExplorerWristbandBalance::cooldownSeconds),
            Codec.DOUBLE.fieldOf("ally_radius").forGetter(ExplorerWristbandBalance::allyRadius),
            BalanceData.WHOLE.fieldOf("separation_window_seconds").forGetter(ExplorerWristbandBalance::separationWindowSeconds)
    ).apply(instance, ExplorerWristbandBalance::new)));

    /** Set only inside {@link #withOverride}; read by {@link #current()} before the data. */
    private static volatile ExplorerWristbandBalance override;

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static ExplorerWristbandBalance current() {
        if (override != null) {
            return override;
        }
        return BalanceData.current(ModDatapackRegistries.ACCESSORY, ID, DEFAULT);
    }

    /** For game tests: {@link #current()} returns {@code balance} while {@code action} runs, then the data again. */
    public static void withOverride(ExplorerWristbandBalance balance, Runnable action) {
        ExplorerWristbandBalance previous = override;
        override = balance;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }

    /** The amplifier of the Speed effect (Speed II = 1). */
    public int speedAmplifier() {
        return speedLevel - 1;
    }

    public int speedTicks() {
        return speedSeconds * 20;
    }

    public int cooldownTicks() {
        return cooldownSeconds * 20;
    }

    public int separationWindowTicks() {
        return separationWindowSeconds * 20;
    }
}
