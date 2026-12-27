package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.equipment.ItemRating;

import java.util.Map;

/**
 * What each rating gives the ordinary iron sword, instead of the shared numbers of {@link RarityBalance}: the flat attack
 * damage, and how many options it rolls. Both maps must name all the ratings.
 */
public record SwordRarityBalance(Map<ItemRating, Double> attackBonus, Map<ItemRating, Integer> optionCount) {
    private static final double[] DEFAULT_ATTACK = {0, 1, 2, 2, 2, 3.5, 5, 7};
    private static final double[] DEFAULT_OPTIONS = {0, 0, 0, 2, 2, 3, 3, 3};

    public static final SwordRarityBalance DEFAULT = new SwordRarityBalance(RarityBalance.byRating(DEFAULT_ATTACK, d -> d),
            RarityBalance.byRating(DEFAULT_OPTIONS, count -> (int) count));

    public SwordRarityBalance {
        attackBonus = RarityBalance.complete("attack_bonus", attackBonus);
        optionCount = RarityBalance.complete("option_count", optionCount);
        attackBonus.values().forEach(bonus -> RarityBalance.check("an attack bonus", bonus, 0.0, 100.0));
        optionCount.values().forEach(count -> RarityBalance.check("an option count", count, 0.0, RarityBalance.MAX_OPTIONS));
    }

    /** The shape of {@code data/mitofus/mitofus/sword_rarity/default.json}. */
    public static final Codec<SwordRarityBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(ItemRating.CODEC, Codec.DOUBLE).fieldOf("attack_bonus").forGetter(SwordRarityBalance::attackBonus),
            Codec.unboundedMap(ItemRating.CODEC, BalanceData.WHOLE).fieldOf("option_count").forGetter(SwordRarityBalance::optionCount)
    ).apply(instance, SwordRarityBalance::new)));

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static SwordRarityBalance current() {
        return BalanceData.current(ModDatapackRegistries.SWORD_RARITY, DEFAULT);
    }
}
