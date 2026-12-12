package com.orijua.mitofus.feature.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.config.QuestRetryBalance;

import java.util.Optional;

/**
 * A quest's own {@code retry_penalty}: the wait in minutes and the fee in copper that failing or abandoning it costs.
 * Each one left out takes the default of {@link QuestRetryBalance}.
 */
public record RetryPenalty(Optional<Integer> waitMinutes, Optional<Integer> copper) {
    public static final Codec<RetryPenalty> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(0, QuestRetryBalance.MAX_WAIT_MINUTES).optionalFieldOf("wait_minutes").forGetter(RetryPenalty::waitMinutes),
            Codec.intRange(0, QuestRetryBalance.MAX_COPPER).optionalFieldOf("copper").forGetter(RetryPenalty::copper)
    ).apply(instance, RetryPenalty::new));

    /** These numbers over {@code defaults}. */
    public QuestRetryBalance over(QuestRetryBalance defaults) {
        return new QuestRetryBalance(waitMinutes.orElse(defaults.waitMinutes()), copper.orElse(defaults.copper()));
    }
}
