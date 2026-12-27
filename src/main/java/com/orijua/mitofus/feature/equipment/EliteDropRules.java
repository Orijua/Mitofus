package com.orijua.mitofus.feature.equipment;

import com.mojang.serialization.Codec;
import com.orijua.mitofus.core.config.EliteGearBalance;
import com.orijua.mitofus.core.config.MobBalance;
import net.minecraft.util.StringRepresentable;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Pure game rule (no Minecraft state): what material and quality an elite's drop has, from the elite's level.
 * The numbers are data ({@link EliteGearBalance}). Each material has a weight at some anchor levels; between two anchors the
 * weights are interpolated, so there are no jumps when levelling.
 */
public final class EliteDropRules {
    /** Materials of the gear an elite can drop, from worst to best. Wood and leather share a weight, and so do stone and chainmail. */
    public enum Material implements StringRepresentable {
        WOOD_LEATHER, STONE_CHAIN, IRON, GOLD, DIAMOND, NETHERITE;

        public static final Codec<Material> CODEC = StringRepresentable.fromEnum(Material::values);

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        /** The material of a vanilla gear piece from the path of its id ({@code iron_sword}), empty if it is none of them. */
        public static Optional<Material> ofItemPath(String path) {
            if (path.startsWith("wooden_") || path.startsWith("leather_")) {
                return Optional.of(WOOD_LEATHER);
            }
            if (path.startsWith("stone_") || path.startsWith("chainmail_")) {
                return Optional.of(STONE_CHAIN);
            }
            if (path.startsWith("iron_")) {
                return Optional.of(IRON);
            }
            if (path.startsWith("golden_")) {
                return Optional.of(GOLD);
            }
            if (path.startsWith("diamond_")) {
                return Optional.of(DIAMOND);
            }
            if (path.startsWith("netherite_")) {
                return Optional.of(NETHERITE);
            }
            return Optional.empty();
        }
    }

    private EliteDropRules() {
    }

    /** The weight of {@code material} for an elite of {@code level}, interpolated between the anchor levels (flat outside them). */
    public static double weight(Material material, int level) {
        List<EliteGearBalance.Anchor> anchors = gear().materials();
        if (level <= anchors.getFirst().level()) {
            return anchors.getFirst().weights().get(material);
        }
        for (int i = 1; i < anchors.size(); i++) {
            EliteGearBalance.Anchor below = anchors.get(i - 1);
            EliteGearBalance.Anchor above = anchors.get(i);
            if (level <= above.level()) {
                double t = (double) (level - below.level()) / (above.level() - below.level());
                double from = below.weights().get(material);
                return from + (above.weights().get(material) - from) * t;
            }
        }
        return anchors.getLast().weights().get(material);
    }

    private static EliteGearBalance gear() {
        return MobBalance.current().eliteGear();
    }

    /** All the weights for an elite of {@code level}. */
    public static Map<Material, Double> weights(int level) {
        Map<Material, Double> weights = new EnumMap<>(Material.class);
        for (Material material : Material.values()) {
            weights.put(material, weight(material, level));
        }
        return weights;
    }

    /**
     * Picks a material among {@code available} by the weights of {@code level}. A material with weight 0 never comes out
     * unless it is all there is.
     *
     * @param random01 a uniform random number in [0, 1)
     */
    public static Optional<Material> pickMaterial(int level, java.util.Set<Material> available, double random01) {
        double total = 0;
        for (Material material : available) {
            total += weight(material, level);
        }
        if (available.isEmpty()) {
            return Optional.empty();
        }
        if (total <= 0) {
            return available.stream().min(java.util.Comparator.naturalOrder());
        }
        double target = random01 * total;
        Material last = null;
        for (Material material : Material.values()) {
            double weight = available.contains(material) ? weight(material, level) : 0;
            if (weight <= 0) {
                continue;
            }
            last = material;
            if (target < weight) {
                return Optional.of(material);
            }
            target -= weight;
        }
        return Optional.ofNullable(last);
    }

    /** The lowest rating an elite of {@code level} can drop: the higher the level, the harder it is to get something bad. */
    public static ItemRating minimumRating(int level) {
        EliteGearBalance gear = gear();
        if (level >= gear.epicFromLevel()) {
            return ItemRating.EPIC;
        }
        return level >= gear.rareFromLevel() ? ItemRating.RARE : ItemRating.COMMON;
    }

    /**
     * The chance that an elite of {@code level} drops a piece: it starts at {@code baseChance} at level 1 and falls with
     * every level, without a level cap, tending to {@code floorChance} but never going below it. The stronger the elite,
     * the rarer the piece (the user's decision of 2026-11-17). The floor is never above the base chance, so a base of 0 stays 0.
     *
     * @param decay what is left of the excess over the floor gets multiplied by for each level above 1 (0 to 1)
     */
    public static double chance(double baseChance, double floorChance, double decay, int level) {
        double floor = Math.min(floorChance, baseChance);
        return floor + (baseChance - floor) * Math.pow(decay, Math.max(0, level - 1));
    }

    /** The loot luck for the rating roll of an elite of {@code level} (the rating odds double every 40 points, see {@link RatingRoller}). */
    public static int luck(int level) {
        return Math.max(0, Math.min(gear().maxLuck(), level));
    }
}
