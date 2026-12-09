package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.equipment.ItemRating;

import java.util.EnumMap;
import java.util.Map;

/**
 * The tunable numbers of each rating, apart from {@link Balance}: the base roll weight of each rating, the flat attack bonus
 * of a rated weapon, how many options a rated piece gets and the skill a rated smithing hammer adds; how much skill doubles
 * the odds of each step up; and the anti-bad-luck system (own design): after {@code pityStart} forges (or finds) in a row
 * without an Epic or better, each next one gets {@code pitySkillPerRoll} more virtual skill, up to {@code pityCap}; an Epic
 * or better resets it. Every per-rating map must name all the ratings.
 */
public record RarityBalance(Map<ItemRating, Double> weight, Map<ItemRating, Double> attackBonus, Map<ItemRating, Integer> optionCount,
                            Map<ItemRating, Double> hammerBonus, double skillScale, boolean pityEnabled, int pityStart,
                            double pitySkillPerRoll, double pityCap) {
    public static final double MAX_WEIGHT = 1000.0;
    /** The most options a rating can give. */
    public static final int MAX_OPTIONS = 5;

    /** In {@link ItemRating} order: Common 86 %, Rare 10.5 %, Epic 3 %, Exceptional 1.2 %, Unique 0.45 %, Legendary 0.045 %, Ancestral 0.005 %, Mythic 0.0005 %. */
    private static final double[] DEFAULT_WEIGHTS = {86.0, 10.5, 3.0, 1.2, 0.45, 0.045, 0.005, 0.0005};
    private static final double[] DEFAULT_ATTACK = {0, 0.5, 1.0, 1.5, 2.0, 3.5, 5.0, 7.0};
    private static final double[] DEFAULT_OPTIONS = {0, 1, 1, 2, 2, 3, 3, 3};
    private static final double[] DEFAULT_HAMMER = {0, 2, 4, 5, 7, 11, 16, 22};

    /** 60 skill points double each step up. */
    public static final RarityBalance DEFAULT = of(DEFAULT_WEIGHTS, 60.0, true, 30, 1.0, 20.0);

    public RarityBalance {
        weight = complete("weight", weight);
        attackBonus = complete("attack_bonus", attackBonus);
        optionCount = complete("option_count", optionCount);
        hammerBonus = complete("hammer_bonus", hammerBonus);
        double total = 0;
        for (double w : weight.values()) {
            check("a weight", w, 0.0, MAX_WEIGHT);
            total += w;
        }
        if (!(total > 0)) {
            throw new IllegalArgumentException("the weights must add up to more than 0");
        }
        attackBonus.values().forEach(bonus -> check("an attack bonus", bonus, 0.0, 100.0));
        optionCount.values().forEach(count -> check("an option count", count, 0.0, MAX_OPTIONS));
        hammerBonus.values().forEach(bonus -> check("a hammer bonus", bonus, 0.0, 1000.0));
        check("skillScale", skillScale, 1.0, 1000.0);
        check("pityStart", pityStart, 0.0, 10_000.0);
        check("pitySkillPerRoll", pitySkillPerRoll, 0.0, 1000.0);
        check("pityCap", pityCap, 0.0, 10_000.0);
    }

    /** The default attack, options and hammer maps with these weights (in {@link ItemRating} order) and pity numbers. */
    public static RarityBalance of(double[] weights, double skillScale, boolean pityEnabled, int pityStart, double pitySkillPerRoll,
                                   double pityCap) {
        return new RarityBalance(byRating(weights, w -> w), byRating(DEFAULT_ATTACK, w -> w), byRating(DEFAULT_OPTIONS, w -> (int) w),
                byRating(DEFAULT_HAMMER, w -> w), skillScale, pityEnabled, pityStart, pitySkillPerRoll, pityCap);
    }

    private static <V> Map<ItemRating, V> byRating(double[] values, java.util.function.DoubleFunction<V> convert) {
        ItemRating[] ratings = ItemRating.values();
        if (values.length != ratings.length) {
            throw new IllegalArgumentException("need one value per rating (" + ratings.length + "), got " + values.length);
        }
        Map<ItemRating, V> map = new EnumMap<>(ItemRating.class);
        for (ItemRating rating : ratings) {
            map.put(rating, convert.apply(values[rating.ordinal()]));
        }
        return map;
    }

    private static <V> Map<ItemRating, V> complete(String name, Map<ItemRating, V> map) {
        for (ItemRating rating : ItemRating.values()) {
            if (!map.containsKey(rating)) {
                throw new IllegalArgumentException(name + " has no value for " + rating.getSerializedName());
            }
        }
        return Map.copyOf(map);
    }

    private static void check(String name, double value, double min, double max) {
        // NaN fails both comparisons, so it is rejected too.
        if (!(value >= min && value <= max)) {
            throw new IllegalArgumentException(name + " must be between " + min + " and " + max + ": " + value);
        }
    }

    /** The shape of {@code data/mitofus/mitofus/rarity/default.json}. */
    public static final Codec<RarityBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(ItemRating.CODEC, Codec.DOUBLE).fieldOf("weight").forGetter(RarityBalance::weight),
            Codec.unboundedMap(ItemRating.CODEC, Codec.DOUBLE).fieldOf("attack_bonus").forGetter(RarityBalance::attackBonus),
            Codec.unboundedMap(ItemRating.CODEC, BalanceData.WHOLE).fieldOf("option_count").forGetter(RarityBalance::optionCount),
            Codec.unboundedMap(ItemRating.CODEC, Codec.DOUBLE).fieldOf("hammer_bonus").forGetter(RarityBalance::hammerBonus),
            Codec.DOUBLE.fieldOf("skill_scale").forGetter(RarityBalance::skillScale),
            Codec.BOOL.fieldOf("pity_enabled").forGetter(RarityBalance::pityEnabled),
            BalanceData.WHOLE.fieldOf("pity_start").forGetter(RarityBalance::pityStart),
            Codec.DOUBLE.fieldOf("pity_skill_per_roll").forGetter(RarityBalance::pitySkillPerRoll),
            Codec.DOUBLE.fieldOf("pity_cap").forGetter(RarityBalance::pityCap)
    ).apply(instance, RarityBalance::new)));

    /** The base weights in {@code ItemRating} order. */
    public double[] weights() {
        double[] weights = new double[ItemRating.values().length];
        for (ItemRating rating : ItemRating.values()) {
            weights[rating.ordinal()] = weight.get(rating);
        }
        return weights;
    }

    public double attackBonus(ItemRating rating) {
        return attackBonus.get(rating);
    }

    public int optionCount(ItemRating rating) {
        return optionCount.get(rating);
    }

    public double hammerBonus(ItemRating rating) {
        return hammerBonus.get(rating);
    }

    /** Set only inside {@link #withOverride}; read by {@link #current()} before the data. */
    private static volatile RarityBalance override;

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static RarityBalance current() {
        if (override != null) {
            return override;
        }
        return BalanceData.current(ModDatapackRegistries.RARITY, DEFAULT);
    }

    /** For game tests: {@link #current()} returns {@code balance} while {@code action} runs, then the data again. */
    public static void withOverride(RarityBalance balance, Runnable action) {
        RarityBalance previous = override;
        override = balance;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }
}
