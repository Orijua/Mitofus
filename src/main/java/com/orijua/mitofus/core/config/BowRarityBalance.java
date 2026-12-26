package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.equipment.ItemRating;

import java.util.Map;

/**
 * What each rating gives the ordinary bow, instead of the shared numbers of {@link RarityBalance}: the damage points added to
 * every hit of its arrows, and how many options it rolls. Both maps must name all the ratings.
 */
public record BowRarityBalance(Map<ItemRating, Double> arrowDamage, Map<ItemRating, Integer> optionCount) {
    private static final double[] DEFAULT_ARROW_DAMAGE = {0, 1, 2, 2, 2, 2, 2, 2};
    private static final double[] DEFAULT_OPTIONS = {0, 0, 0, 2, 2, 3, 3, 3};

    public static final BowRarityBalance DEFAULT = new BowRarityBalance(RarityBalance.byRating(DEFAULT_ARROW_DAMAGE, d -> d),
            RarityBalance.byRating(DEFAULT_OPTIONS, count -> (int) count));

    public BowRarityBalance {
        arrowDamage = RarityBalance.complete("arrow_damage", arrowDamage);
        optionCount = RarityBalance.complete("option_count", optionCount);
        arrowDamage.values().forEach(damage -> RarityBalance.check("an arrow damage", damage, 0.0, 100.0));
        optionCount.values().forEach(count -> RarityBalance.check("an option count", count, 0.0, RarityBalance.MAX_OPTIONS));
    }

    /** The shape of {@code data/mitofus/mitofus/bow_rarity/default.json}. */
    public static final Codec<BowRarityBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(ItemRating.CODEC, Codec.DOUBLE).fieldOf("arrow_damage").forGetter(BowRarityBalance::arrowDamage),
            Codec.unboundedMap(ItemRating.CODEC, BalanceData.WHOLE).fieldOf("option_count").forGetter(BowRarityBalance::optionCount)
    ).apply(instance, BowRarityBalance::new)));

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static BowRarityBalance current() {
        return BalanceData.current(ModDatapackRegistries.BOW_RARITY, DEFAULT);
    }
}
