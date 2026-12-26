package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.feature.equipment.EliteDropRules.Material;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * What the piece an elite drops is like, by the elite's level: the {@code elite_gear} group of {@link MobBalance}. How often
 * it drops is in that file too. The mod's own design.
 *
 * @param rareFromLevel from this elite level the drop is Rare at least
 * @param epicFromLevel from this elite level the drop is Epic at least (not below the one for Rare)
 * @param maxLuck       the loot luck is the elite's level, up to this much
 * @param materials     the weight of each material at some levels, by rising level; between two of them it is interpolated
 */
public record EliteGearBalance(int rareFromLevel, int epicFromLevel, int maxLuck, List<Anchor> materials) {
    public static final int MAX_LEVEL = 10_000;
    public static final int MAX_LUCK = 1000;
    public static final double MAX_WEIGHT = 1000;

    public static final EliteGearBalance DEFAULT = new EliteGearBalance(35, 50, 100, List.of(
            Anchor.of(5, 59.5, 30, 9, 1, 0.5, 0),
            Anchor.of(15, 30, 35, 28, 5, 2, 0),
            Anchor.of(27, 10, 20, 40, 12, 15, 3),
            Anchor.of(42, 3, 7, 25, 10, 40, 15),
            Anchor.of(55, 1, 2, 10, 5, 40, 42)));

    /**
     * The weights at one elite level.
     *
     * @param weights the weight of every material; only their proportion counts, the shipped ones add up to 100
     */
    public record Anchor(int level, Map<Material, Double> weights) {
        public Anchor {
            RarityBalance.check("elite_gear.materials.level", level, 1, MAX_LEVEL);
            for (Material material : Material.values()) {
                if (!weights.containsKey(material)) {
                    throw new IllegalArgumentException("elite_gear.materials.weights has no " + material.getSerializedName() + " at level " + level);
                }
            }
            weights.values().forEach(weight -> RarityBalance.check("an elite_gear material weight", weight, 0, MAX_WEIGHT));
            if (weights.values().stream().allMatch(weight -> weight == 0)) {
                throw new IllegalArgumentException("elite_gear.materials needs a weight above 0 at level " + level);
            }
            weights = Map.copyOf(weights);
        }

        /** The weights in {@link Material} order. */
        private static Anchor of(int level, double... inOrder) {
            Map<Material, Double> weights = new EnumMap<>(Material.class);
            for (Material material : Material.values()) {
                weights.put(material, inOrder[material.ordinal()]);
            }
            return new Anchor(level, weights);
        }

        static final Codec<Anchor> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BalanceData.WHOLE.fieldOf("level").forGetter(Anchor::level),
                Codec.unboundedMap(Material.CODEC, Codec.DOUBLE).fieldOf("weights").forGetter(Anchor::weights)
        ).apply(instance, Anchor::new));
    }

    public EliteGearBalance {
        RarityBalance.check("elite_gear.rare_from_level", rareFromLevel, 1, MAX_LEVEL);
        RarityBalance.check("elite_gear.epic_from_level", epicFromLevel, rareFromLevel, MAX_LEVEL);
        RarityBalance.check("elite_gear.max_luck", maxLuck, 0, MAX_LUCK);
        materials = List.copyOf(materials);
        if (materials.isEmpty()) {
            throw new IllegalArgumentException("elite_gear.materials needs at least one level");
        }
        for (int i = 1; i < materials.size(); i++) {
            if (materials.get(i).level() <= materials.get(i - 1).level()) {
                throw new IllegalArgumentException("elite_gear.materials must rise in level: " + materials.get(i).level());
            }
        }
    }

    static final Codec<EliteGearBalance> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BalanceData.WHOLE.fieldOf("rare_from_level").forGetter(EliteGearBalance::rareFromLevel),
            BalanceData.WHOLE.fieldOf("epic_from_level").forGetter(EliteGearBalance::epicFromLevel),
            BalanceData.WHOLE.fieldOf("max_luck").forGetter(EliteGearBalance::maxLuck),
            Anchor.CODEC.listOf().fieldOf("materials").forGetter(EliteGearBalance::materials)
    ).apply(instance, EliteGearBalance::new));
}
