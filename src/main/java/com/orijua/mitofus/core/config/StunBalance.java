package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;

/**
 * The tunable numbers of stun, apart from {@link Balance}. A blow that takes 40% or more of the
 * victim's life at once stuns them. How long the stun lasts is the mod's own design.
 *
 * @param lifeFraction    fraction of the victim's maximum life one blow must take to stun (0.4 = 40%)
 * @param durationSeconds seconds the victim stays stunned; 0 = stun is off
 * @param immunitySeconds seconds after a stun ends in which the victim cannot be stunned again (so a stun cannot be chained); 0 = no immunity
 */
public record StunBalance(double lifeFraction, int durationSeconds, int immunitySeconds) {
    /** The longest a stun can last. */
    public static final int MAX_SECONDS = 60;
    /** The longest the immunity after a stun can last. */
    public static final int MAX_IMMUNITY_SECONDS = 600;
    public static final int DEFAULT_IMMUNITY_SECONDS = 10;
    /** The smallest blow that can stun, as a fraction of the victim's maximum life. */
    public static final double MIN_LIFE_FRACTION = 0.01;

    public static final StunBalance DEFAULT = new StunBalance(0.4, 2);

    public StunBalance(double lifeFraction, int durationSeconds) {
        this(lifeFraction, durationSeconds, DEFAULT_IMMUNITY_SECONDS);
    }

    public StunBalance {
        if (immunitySeconds < 0 || immunitySeconds > MAX_IMMUNITY_SECONDS) {
            throw new IllegalArgumentException("immunitySeconds must be between 0 and " + MAX_IMMUNITY_SECONDS + ": " + immunitySeconds);
        }
        if (!(lifeFraction >= MIN_LIFE_FRACTION && lifeFraction <= 1.0)) {
            throw new IllegalArgumentException("lifeFraction must be between " + MIN_LIFE_FRACTION + " and 1: " + lifeFraction);
        }
        if (durationSeconds < 0 || durationSeconds > MAX_SECONDS) {
            throw new IllegalArgumentException("durationSeconds must be between 0 and " + MAX_SECONDS + ": " + durationSeconds);
        }
    }

    /** The shape of {@code data/mitofus/mitofus/stun/default.json}. */
    public static final Codec<StunBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            Codec.DOUBLE.fieldOf("life_fraction").forGetter(StunBalance::lifeFraction),
            BalanceData.WHOLE.fieldOf("duration_seconds").forGetter(StunBalance::durationSeconds),
            BalanceData.WHOLE.fieldOf("immunity_seconds").forGetter(StunBalance::immunitySeconds)
    ).apply(instance, StunBalance::new)));

    /** Set only inside {@link #withOverride}; read by {@link #current()} before the data. */
    private static volatile StunBalance override;

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static StunBalance current() {
        if (override != null) {
            return override;
        }
        return BalanceData.current(ModDatapackRegistries.STUN, DEFAULT);
    }

    /** For game tests: {@link #current()} returns {@code balance} while {@code action} runs, then the data again. */
    public static void withOverride(StunBalance balance, Runnable action) {
        StunBalance previous = override;
        override = balance;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }

    public int durationTicks() {
        return durationSeconds * 20;
    }

    public int immunityTicks() {
        return immunitySeconds * 20;
    }
}
