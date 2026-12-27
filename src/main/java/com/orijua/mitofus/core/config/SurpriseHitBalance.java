package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;

/**
 * The private sign of a hit that got the bonus against the unaware. Trial value.
 *
 * @param repeatSeconds seconds before the sign shows again on the same creature; 0 = on every surprise hit
 */
public record SurpriseHitBalance(int repeatSeconds) {
    public static final int MAX_REPEAT_SECONDS = 3600;

    public static final SurpriseHitBalance DEFAULT = new SurpriseHitBalance(10);

    public SurpriseHitBalance {
        if (repeatSeconds < 0 || repeatSeconds > MAX_REPEAT_SECONDS) {
            throw new IllegalArgumentException("repeat_seconds must be between 0 and " + MAX_REPEAT_SECONDS + ": " + repeatSeconds);
        }
    }

    /** The shape of {@code data/mitofus/mitofus/surprise_hit/default.json}. */
    public static final Codec<SurpriseHitBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            BalanceData.WHOLE.fieldOf("repeat_seconds").forGetter(SurpriseHitBalance::repeatSeconds)
    ).apply(instance, SurpriseHitBalance::new)));

    /** Set only inside {@link #withOverride}; read by {@link #current()} before the data. */
    private static volatile SurpriseHitBalance override;

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static SurpriseHitBalance current() {
        if (override != null) {
            return override;
        }
        return BalanceData.current(ModDatapackRegistries.SURPRISE_HIT, DEFAULT);
    }

    /** For game tests: {@link #current()} returns {@code balance} while {@code action} runs, then the data again. */
    public static void withOverride(SurpriseHitBalance balance, Runnable action) {
        SurpriseHitBalance previous = override;
        override = balance;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }

    public int repeatTicks() {
        return repeatSeconds * 20;
    }
}
