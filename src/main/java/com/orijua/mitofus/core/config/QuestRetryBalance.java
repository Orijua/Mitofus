package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;

/**
 * What failing or abandoning a quest costs by default: a short wait before it can be taken again and a small fee in
 * copper. A quest can set its own numbers ({@code retry_penalty} in its file). No quest has a deadline or costs levels.
 * The mod's own design.
 *
 * @param waitMinutes minutes of play (game time: sleeping does not shorten them) before the quest can be taken again; 0 = none
 * @param copper      copper taken from the purse, only as much as it holds; 0 = free
 */
public record QuestRetryBalance(int waitMinutes, int copper) {
    /** One day of game time. */
    public static final int MAX_WAIT_MINUTES = 1440;
    /** One hundred iron. */
    public static final int MAX_COPPER = 10_000;

    public static final QuestRetryBalance DEFAULT = new QuestRetryBalance(5, 20);

    public QuestRetryBalance {
        if (waitMinutes < 0 || waitMinutes > MAX_WAIT_MINUTES) {
            throw new IllegalArgumentException("waitMinutes must be between 0 and " + MAX_WAIT_MINUTES + ": " + waitMinutes);
        }
        if (copper < 0 || copper > MAX_COPPER) {
            throw new IllegalArgumentException("copper must be between 0 and " + MAX_COPPER + ": " + copper);
        }
    }

    /** The shape of {@code data/mitofus/mitofus/quest_retry/default.json}. */
    public static final Codec<QuestRetryBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            BalanceData.WHOLE.fieldOf("wait_minutes").forGetter(QuestRetryBalance::waitMinutes),
            BalanceData.WHOLE.fieldOf("copper").forGetter(QuestRetryBalance::copper)
    ).apply(instance, QuestRetryBalance::new)));

    /** Set only inside {@link #withOverride}; read by {@link #current()} before the data. */
    private static volatile QuestRetryBalance override;

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static QuestRetryBalance current() {
        if (override != null) {
            return override;
        }
        return BalanceData.current(ModDatapackRegistries.QUEST_RETRY, DEFAULT);
    }

    /** For game tests: {@link #current()} returns {@code balance} while {@code action} runs, then the data again. */
    public static void withOverride(QuestRetryBalance balance, Runnable action) {
        QuestRetryBalance previous = override;
        override = balance;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }

    /** The wait in game ticks. */
    public long waitTicks() {
        return waitMinutes * 1200L;
    }
}
