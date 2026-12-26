package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;

/**
 * How far a profession rises and what a mastery costs (see {@code progression.ProfessionService}).
 *
 * @param capWithoutMastery the level every profession stops at until it is a mastery, and the one it needs to become one
 * @param masteries         how many a player can hold at a time
 * @param freeChanges       how many times a mastery can be changed for another at no cost
 * @param changeCost        gold coins each later change costs
 */
public record MasteryBalance(int capWithoutMastery, int masteries, int freeChanges, int changeCost) {
    public static final MasteryBalance DEFAULT = new MasteryBalance(50, 2, 1, 50);

    /** The shape of {@code data/mitofus/mitofus/profession_mastery/default.json}. */
    public static final Codec<MasteryBalance> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BalanceData.whole(1, 1000).fieldOf("cap_without_mastery").forGetter(MasteryBalance::capWithoutMastery),
            BalanceData.whole(0, 100).fieldOf("masteries").forGetter(MasteryBalance::masteries),
            BalanceData.whole(0, 1000).fieldOf("free_changes").forGetter(MasteryBalance::freeChanges),
            BalanceData.whole(0, 100_000).fieldOf("change_cost").forGetter(MasteryBalance::changeCost)
    ).apply(instance, MasteryBalance::new));

    /** The numbers in force (see {@link BalanceData}). */
    public static MasteryBalance current() {
        return BalanceData.current(ModDatapackRegistries.PROFESSION_MASTERY, DEFAULT);
    }
}
