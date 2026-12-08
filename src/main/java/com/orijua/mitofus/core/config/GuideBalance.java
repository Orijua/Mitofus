package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;

/**
 * The first-steps guide (see guide.FirstStepsGuide): how often the "press K" hint shows in the action bar until the
 * player opens the character window for the first time.
 *
 * @param kHintIntervalSeconds seconds between two hints
 * @param kHintTimes           how many hints at most; 0 turns the hint off
 */
public record GuideBalance(int kHintIntervalSeconds, int kHintTimes) {
    public static final int MIN_INTERVAL = 5;
    public static final int MAX_INTERVAL = 600;
    public static final int MAX_TIMES = 100;

    public static final GuideBalance DEFAULT = new GuideBalance(30, 10);

    public GuideBalance {
        if (kHintIntervalSeconds < MIN_INTERVAL || kHintIntervalSeconds > MAX_INTERVAL) {
            throw new IllegalArgumentException("kHintIntervalSeconds must be between " + MIN_INTERVAL + " and " + MAX_INTERVAL + ": " + kHintIntervalSeconds);
        }
        if (kHintTimes < 0 || kHintTimes > MAX_TIMES) {
            throw new IllegalArgumentException("kHintTimes must be between 0 and " + MAX_TIMES + ": " + kHintTimes);
        }
    }

    /** The shape of {@code data/mitofus/mitofus/guide/default.json}. */
    public static final Codec<GuideBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            BalanceData.WHOLE.fieldOf("k_hint_interval_seconds").forGetter(GuideBalance::kHintIntervalSeconds),
            BalanceData.WHOLE.fieldOf("k_hint_times").forGetter(GuideBalance::kHintTimes)
    ).apply(instance, GuideBalance::new)));

    /** Set only inside {@link #withOverride}; read by {@link #current()} before the data. */
    private static volatile GuideBalance override;

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static GuideBalance current() {
        if (override != null) {
            return override;
        }
        return BalanceData.current(ModDatapackRegistries.GUIDE, DEFAULT);
    }

    /** For game tests: {@link #current()} returns {@code balance} while {@code action} runs, then the data again. */
    public static void withOverride(GuideBalance balance, Runnable action) {
        GuideBalance previous = override;
        override = balance;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }
}
