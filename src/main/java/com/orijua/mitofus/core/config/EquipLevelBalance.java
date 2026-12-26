package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;

import com.orijua.mitofus.feature.equipment.ItemRating;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

/**
 * The numbers of the level a rated piece needs, apart from {@link Balance}. Rules take it as a parameter so they stay
 * pure; the game passes {@link #current()} (the data, see {@link BalanceData}), tests pass {@link #DEFAULT}. Own design.
 *
 * @param materialLevel      level of each material (vanilla tier name in lower case, or the path of an armor material); a material
 *                           not in the map uses {@code otherMaterialLevel}
 * @param otherMaterialLevel level of any material that is not in the map
 * @param ratingExtra        levels a rating adds on top of the material's; all six ratings present
 * @param itemLevel          level of single objects by item id; it replaces the one of the material (the rating still adds its extra)
 */
public record EquipLevelBalance(
        Map<String, Integer> materialLevel,
        int otherMaterialLevel,
        Map<ItemRating, Integer> ratingExtra,
        Map<ResourceLocation, Integer> itemLevel) {

    /** Highest level a single number can have; the sum of a material and a rating must fit the requirement codec (1000). */
    public static final int MAX_LEVEL = 500;

    /** What a material key may look like: the same characters as the path of a resource location. */
    private static final java.util.regex.Pattern MATERIAL_NAME = java.util.regex.Pattern.compile("[a-z0-9_/.-]+");

    public static final EquipLevelBalance DEFAULT = new EquipLevelBalance(
            Map.of("wood", 1, "gold", 1, "leather", 1, "cloth", 1, "stone", 3, "chainmail", 3, "iron", 5, "diamond", 15, "netherite", 25),
            5,
            Map.of(ItemRating.COMMON, 0, ItemRating.RARE, 2, ItemRating.EPIC, 5, ItemRating.EXCEPTIONAL, 7, ItemRating.UNIQUE, 10,
                    ItemRating.LEGENDARY, 20, ItemRating.ANCESTRAL, 40, ItemRating.MYTHIC, 60),
            Map.of(ResourceLocation.fromNamespaceAndPath("mitofus", "wolfram_sword"), 8,
                    ResourceLocation.fromNamespaceAndPath("mitofus", "wolfram_smithing_hammer"), 8,
                    ResourceLocation.fromNamespaceAndPath("mitofus", "mithril_smithing_hammer"), 20));

    public EquipLevelBalance {
        materialLevel = Map.copyOf(materialLevel);
        ratingExtra = Map.copyOf(ratingExtra);
        itemLevel = Map.copyOf(itemLevel);
        checkLevel(otherMaterialLevel, 1);
        for (String material : materialLevel.keySet()) {
            if (!MATERIAL_NAME.matcher(material).matches()) {
                throw new IllegalArgumentException("a material name must be lower case letters, digits and _ / . -: " + material);
            }
        }
        for (ItemRating rating : ItemRating.values()) {
            if (!ratingExtra.containsKey(rating)) {
                throw new IllegalArgumentException("ratingExtra is missing the rank " + rating);
            }
        }
        materialLevel.values().forEach(level -> checkLevel(level, 1));
        ratingExtra.values().forEach(level -> checkLevel(level, 0));
        itemLevel.values().forEach(level -> checkLevel(level, 1));
    }

    private static void checkLevel(int level, int min) {
        if (level < min || level > MAX_LEVEL) {
            throw new IllegalArgumentException("a level must be in [" + min + ", " + MAX_LEVEL + "]: " + level);
        }
    }

    /** The shape of {@code data/mitofus/mitofus/equip_level/default.json}; item ids must be valid resource locations. */
    public static final Codec<EquipLevelBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(Codec.STRING, BalanceData.WHOLE).fieldOf("material_level").forGetter(EquipLevelBalance::materialLevel),
            BalanceData.WHOLE.fieldOf("other_material_level").forGetter(EquipLevelBalance::otherMaterialLevel),
            Codec.unboundedMap(ItemRating.CODEC, BalanceData.WHOLE).fieldOf("rating_extra").forGetter(EquipLevelBalance::ratingExtra),
            Codec.unboundedMap(ResourceLocation.CODEC, BalanceData.WHOLE).fieldOf("item_level").forGetter(EquipLevelBalance::itemLevel)
    ).apply(instance, EquipLevelBalance::new)));

    /** Set only inside {@link #withOverride}; read by {@link #current()} before the data. */
    private static volatile EquipLevelBalance override;

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static EquipLevelBalance current() {
        if (override != null) {
            return override;
        }
        return BalanceData.current(ModDatapackRegistries.EQUIP_LEVEL, DEFAULT);
    }

    /** For game tests: {@link #current()} returns {@code balance} while {@code action} runs, then the data again. */
    public static void withOverride(EquipLevelBalance balance, Runnable action) {
        EquipLevelBalance previous = override;
        override = balance;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }
}
