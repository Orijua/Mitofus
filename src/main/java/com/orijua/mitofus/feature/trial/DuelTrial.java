package com.orijua.mitofus.feature.trial;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * A quest's {@code duel}: accepting it calls a champion next to the player ({@link DuelService}). The player wins by defeating it
 * while taking at most {@code max_hits_taken} hits; one more ends the duel at no cost, and the quest can be taken again at once.
 * The champion is {@code levels_above_player} above the player, with {@code health_multiplier} times its health.
 */
public record DuelTrial(int maxHitsTaken, int levelsAbovePlayer, double healthMultiplier) {
    public static final Codec<DuelTrial> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(0, 20).optionalFieldOf("max_hits_taken", 3).forGetter(DuelTrial::maxHitsTaken),
            Codec.intRange(0, 50).optionalFieldOf("levels_above_player", 2).forGetter(DuelTrial::levelsAbovePlayer),
            Codec.doubleRange(0.1, 20).optionalFieldOf("health_multiplier", 1.0).forGetter(DuelTrial::healthMultiplier)
    ).apply(instance, DuelTrial::new));

    /** Whether {@code hitsTaken} hits still leave the duel going. */
    public boolean allows(int hitsTaken) {
        return hitsTaken <= maxHitsTaken;
    }
}
