package com.orijua.mitofus.feature.combination;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CombinationRulesTest {
    private static final ResourceLocation ARCHER = ResourceLocation.parse("mitofus:archer");
    private static final ResourceLocation MAGE = ResourceLocation.parse("mitofus:mage");
    private static final ResourceLocation SWORD = ResourceLocation.parse("mitofus:swordsman");

    private static final ResourceLocation CLERIC = ResourceLocation.parse("mitofus:cleric");
    private static final Set<List<ResourceLocation>> NAMED = Set.of(CombinationRules.key(List.of(ARCHER, MAGE, SWORD)),
            CombinationRules.key(List.of(CLERIC, MAGE, SWORD)), CombinationRules.key(List.of(MAGE, SWORD)));

    @Test
    void aFinalClassFormsWhenANewNamedTrioIsHeld() {
        assertTrue(CombinationRules.formsFinalClass(List.of(SWORD, ARCHER), List.of(SWORD, ARCHER, MAGE), NAMED), "the third slot completes it");
        assertTrue(CombinationRules.formsFinalClass(List.of(SWORD, ARCHER, MAGE), List.of(SWORD, CLERIC, MAGE), NAMED), "a branch change to another trio");
    }

    @Test
    void noFinalClassFormsWithoutANewNamedTrio() {
        assertFalse(CombinationRules.formsFinalClass(List.of(SWORD), List.of(SWORD, MAGE), NAMED), "a named pair is no final class");
        assertFalse(CombinationRules.formsFinalClass(List.of(SWORD, ARCHER, MAGE), List.of(MAGE, SWORD, ARCHER), NAMED), "the same trio in another order");
        assertFalse(CombinationRules.formsFinalClass(List.of(SWORD, MAGE), List.of(SWORD, ARCHER, CLERIC), NAMED), "a trio with no name");
        assertFalse(CombinationRules.formsFinalClass(List.of(SWORD, ARCHER, MAGE), List.of(SWORD, MAGE), NAMED), "a slot emptied");
    }

    @Test
    void theSlotOrderDoesNotChangeTheKey() {
        assertEquals(CombinationRules.key(List.of(SWORD, MAGE, ARCHER)), CombinationRules.key(List.of(ARCHER, SWORD, MAGE)));
        assertEquals(List.of(ARCHER, MAGE, SWORD), CombinationRules.key(List.of(SWORD, MAGE, ARCHER)), "branches are always listed in the same order");
    }

    @Test
    void aRepeatedBranchCountsOnce() {
        assertEquals(List.of(MAGE), CombinationRules.key(List.of(MAGE, MAGE)));
    }

    @Test
    void aWrittenCombinationIsFoundWhateverTheOrder() {
        Map<List<ResourceLocation>, String> written = Map.of(CombinationRules.key(List.of(SWORD, MAGE)), "Spellsword");
        assertEquals(Optional.of("Spellsword"), CombinationRules.find(written, List.of(MAGE, SWORD)));
        assertEquals(Optional.of("Spellsword"), CombinationRules.find(written, List.of(SWORD, MAGE)));
        assertTrue(CombinationRules.find(written, List.of(SWORD, MAGE, ARCHER)).isEmpty(), "a triple is not the pair");
        assertTrue(CombinationRules.find(written, List.of()).isEmpty());
    }

    @Test
    void thereAreFourteenCombinationsOfFourBranches() {
        List<ResourceLocation> four = List.of("archer", "cleric", "mage", "swordsman").stream()
                .map(name -> ResourceLocation.parse("mitofus:" + name)).toList();
        assertEquals(14, CombinationRules.allKeys(four).size());
    }

    @Test
    void validatorFlagsUnknownBranchesBadSizesAndRepeatedSets() {
        Set<ResourceLocation> known = Set.of(ARCHER, MAGE, SWORD);
        var facts = List.of(
                new CombinationRules.Facts(ResourceLocation.parse("mitofus:ok"), List.of(SWORD, MAGE)),
                new CombinationRules.Facts(ResourceLocation.parse("mitofus:again"), List.of(MAGE, SWORD)),
                new CombinationRules.Facts(ResourceLocation.parse("mitofus:ghost"), List.of(ResourceLocation.parse("mitofus:ghost"))),
                new CombinationRules.Facts(ResourceLocation.parse("mitofus:four"), List.of(ARCHER, MAGE, SWORD, ResourceLocation.parse("mitofus:x"))),
                new CombinationRules.Facts(ResourceLocation.parse("mitofus:empty"), List.of()));
        assertEquals(4, CombinationRules.validate(known, facts).size(), CombinationRules.validate(known, facts).toString());
    }
}
