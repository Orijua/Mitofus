package com.orijua.mitofus.feature.equipment;

import com.orijua.mitofus.core.config.EquipLevelBalance;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EquipLevelRulesTest {
    private static final EquipLevelBalance B = EquipLevelBalance.DEFAULT;

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("mitofus", path);
    }

    private static int level(String material, ItemRating rating) {
        return EquipLevelRules.derivedLevel(EquipLevelRules.materialLevel(ResourceLocation.withDefaultNamespace("some_item"), material, B), rating, B);
    }

    @Test
    void theDefaultsAreTheApprovedNumbers() {
        assertEquals(Map.of("wood", 1, "gold", 1, "leather", 1, "cloth", 1, "stone", 3, "chainmail", 3, "iron", 5, "diamond", 15, "netherite", 25),
                B.materialLevel());
        assertEquals(5, B.otherMaterialLevel());
        assertEquals(Map.of(ItemRating.COMMON, 0, ItemRating.RARE, 2, ItemRating.EPIC, 5, ItemRating.EXCEPTIONAL, 7, ItemRating.UNIQUE, 10,
                ItemRating.LEGENDARY, 20, ItemRating.ANCESTRAL, 40, ItemRating.MYTHIC, 60), B.ratingExtra());
        assertEquals(Map.of(id("wolfram_sword"), 8, id("wolfram_smithing_hammer"), 8, id("mithril_smithing_hammer"), 20), B.itemLevel());
    }

    @Test
    void theDerivedLevelIsTheMaterialPlusTheRatingExtra() {
        assertEquals(5, level("iron", ItemRating.COMMON));
        assertEquals(7, level("iron", ItemRating.RARE));
        assertEquals(10, level("iron", ItemRating.EPIC));
        assertEquals(15, level("iron", ItemRating.UNIQUE));
        assertEquals(35, level("diamond", ItemRating.LEGENDARY));
        assertEquals(65, level("netherite", ItemRating.ANCESTRAL));
        assertEquals(1, level("wood", ItemRating.COMMON));
        assertEquals(1, level("gold", ItemRating.COMMON));
        assertEquals(1, level("leather", ItemRating.COMMON));
        assertEquals(1, level("cloth", ItemRating.COMMON));
        assertEquals(3, level("stone", ItemRating.COMMON));
        assertEquals(3, level("chainmail", ItemRating.COMMON));
    }

    @Test
    void anUnknownMaterialOrNoMaterialUsesTheOtherMaterialLevel() {
        assertEquals(5, level("copper", ItemRating.COMMON));
        assertEquals(5, level(null, ItemRating.COMMON));
        assertEquals(15, level(null, ItemRating.UNIQUE));
    }

    @Test
    void aSingleObjectReplacesTheLevelOfItsMaterialAndStillGetsTheRatingExtra() {
        int wolfram = EquipLevelRules.materialLevel(id("wolfram_sword"), "iron", B);
        assertEquals(8, wolfram);
        assertEquals(10, EquipLevelRules.derivedLevel(wolfram, ItemRating.RARE, B));
        assertEquals(20, EquipLevelRules.materialLevel(id("mithril_smithing_hammer"), null, B));
        assertEquals(8, EquipLevelRules.materialLevel(id("wolfram_smithing_hammer"), null, B));
    }

    @Test
    void theEffectiveLevelIsTheLargerOfTheStoredAndTheDerivedOne() {
        assertEquals(15, EquipLevelRules.effectiveLevel(0, 15), "no recipe: the derived level");
        assertEquals(15, EquipLevelRules.effectiveLevel(3, 15), "a recipe below the derived level does not lower it");
        assertEquals(15, EquipLevelRules.effectiveLevel(15, 15));
        assertEquals(300, EquipLevelRules.effectiveLevel(300, 15), "a recipe above it is kept");
    }


    @Test
    void theLevelsOfAPieceComeTogether() {
        EquipLevelRules.Levels none = EquipLevelRules.Levels.of(0, 15);
        assertEquals(new EquipLevelRules.Levels(0, 15, 15), none);
        assertEquals(new EquipLevelRules.Levels(300, 35, 300), EquipLevelRules.Levels.of(300, 35));
        assertEquals(new EquipLevelRules.Levels(3, 15, 15), EquipLevelRules.Levels.of(3, 15));
    }

    @Test
    void theRangeOfLevelsGoesFromTheLowestToTheHighestPossibleRating() {
        // iron (5): normal 5 ... ancestral 45
        assertEquals(new EquipLevelRules.Range(5, 45), EquipLevelRules.effectiveRange(5, ItemRating.COMMON, ItemRating.ANCESTRAL, 0, B));
        // a single possible rating gives one number
        assertEquals(new EquipLevelRules.Range(15, 15), EquipLevelRules.effectiveRange(5, ItemRating.UNIQUE, ItemRating.UNIQUE, 0, B));
        // Guadalete-like: netherite 25, unique to legendary (35 to 45), recipe 300 wins on both ends
        assertEquals(new EquipLevelRules.Range(300, 300), EquipLevelRules.effectiveRange(25, ItemRating.UNIQUE, ItemRating.LEGENDARY, 300, B));
        // a recipe level in the middle only lifts the low end
        assertEquals(new EquipLevelRules.Range(20, 45), EquipLevelRules.effectiveRange(5, ItemRating.COMMON, ItemRating.ANCESTRAL, 20, B));
    }

    @Test
    void theBalanceRejectsLevelsOutOfRange() {
        Map<ItemRating, Integer> extra = B.ratingExtra();
        assertThrows(IllegalArgumentException.class, () -> new EquipLevelBalance(B.materialLevel(), 0, extra, B.itemLevel()));
        assertThrows(IllegalArgumentException.class, () -> new EquipLevelBalance(Map.of("iron", 0), 5, extra, B.itemLevel()));
        assertThrows(IllegalArgumentException.class, () -> new EquipLevelBalance(B.materialLevel(), 5, withExtra(ItemRating.RARE, -1), B.itemLevel()));
        assertThrows(IllegalArgumentException.class, () -> new EquipLevelBalance(B.materialLevel(), 5, Map.of(ItemRating.RARE, 2), B.itemLevel()),
                "every rank needs its extra");
        assertThrows(IllegalArgumentException.class, () -> new EquipLevelBalance(Map.of("Iron Ore", 5), 5, extra, B.itemLevel()),
                "a material name is checked");
        assertThrows(IllegalArgumentException.class, () -> new EquipLevelBalance(B.materialLevel(), 5, extra,
                Map.of(id("wolfram_sword"), EquipLevelBalance.MAX_LEVEL + 1)));
        assertEquals(0, new EquipLevelBalance(B.materialLevel(), 5, withExtra(ItemRating.RARE, 0), B.itemLevel()).ratingExtra().get(ItemRating.RARE));
    }

    private static Map<ItemRating, Integer> withExtra(ItemRating rating, int extra) {
        Map<ItemRating, Integer> copy = new java.util.EnumMap<>(B.ratingExtra());
        copy.put(rating, extra);
        return copy;
    }

    @Test
    void currentIsTheDefaultsBeforeTheConfigLoadsAndAnOverrideAppliesOnlyWhileTheActionRuns() {
        assertEquals(B, EquipLevelBalance.current());
        EquipLevelBalance changed = new EquipLevelBalance(B.materialLevel(), 7, B.ratingExtra(), B.itemLevel());
        EquipLevelBalance[] seen = new EquipLevelBalance[1];
        EquipLevelBalance.withOverride(changed, () -> seen[0] = EquipLevelBalance.current());
        assertEquals(changed, seen[0]);
        assertEquals(B, EquipLevelBalance.current());
        assertThrows(IllegalStateException.class, () -> EquipLevelBalance.withOverride(changed, () -> {
            throw new IllegalStateException("boom");
        }));
        assertEquals(B, EquipLevelBalance.current(), "the override did not leak");
    }
}
