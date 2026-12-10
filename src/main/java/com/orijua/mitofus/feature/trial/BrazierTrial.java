package com.orijua.mitofus.feature.trial;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * A quest's {@code braziers}: in the Altamira sanctum, the player lights {@code count} braziers (unlit campfires) with their
 * spells, and the Golden Guardian comes ({@link BrazierService}). It is {@code guardian_levels_above_player} above the player,
 * with {@code guardian_health_multiplier} times its health; defeating it is the quest's milestone {@link BrazierService#GUARDIAN_DEFEATED}.
 */
public record BrazierTrial(int count, int guardianLevelsAbovePlayer, double guardianHealthMultiplier) {
    public static final Codec<BrazierTrial> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(1, 8).optionalFieldOf("count", 3).forGetter(BrazierTrial::count),
            Codec.intRange(0, 50).optionalFieldOf("guardian_levels_above_player", 3).forGetter(BrazierTrial::guardianLevelsAbovePlayer),
            Codec.doubleRange(1, 50).optionalFieldOf("guardian_health_multiplier", 4.0).forGetter(BrazierTrial::guardianHealthMultiplier)
    ).apply(instance, BrazierTrial::new));
}
