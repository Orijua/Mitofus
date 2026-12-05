package com.orijua.mitofus.feature.talent;

import com.orijua.mitofus.feature.progression.ClassGrade;
import com.orijua.mitofus.feature.progression.ClassSlot;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which skill variant a class slot uses: only a chosen node the slot still owns counts; anything else is the plain skill. */
class SkillVariantsTest {
    private static final ResourceLocation SWORD = ResourceLocation.parse("test:swordsman");
    private static final ResourceLocation MAGE = ResourceLocation.parse("test:mage");
    private static final ResourceLocation ROOT = ResourceLocation.parse("test:root");
    private static final ResourceLocation SWEEP = ResourceLocation.parse("test:sweep_node");
    private static final ResourceLocation COUNTER = ResourceLocation.parse("test:counter_node");
    private static final ResourceLocation BOOST = ResourceLocation.parse("test:boost_node");
    private static final ResourceLocation STRIKE = ResourceLocation.parse("test:strike");
    private static final ResourceLocation STRIKE_SWEEP = ResourceLocation.parse("test:strike_sweep");
    private static final ResourceLocation STRIKE_COUNTER = ResourceLocation.parse("test:strike_counter");
    private static final ResourceLocation OTHER = ResourceLocation.parse("test:other_skill");

    private static final Map<ResourceLocation, TalentNode> TREE = Map.of(
            ROOT, node(List.of(), List.of()),
            SWEEP, node(List.of(ROOT), List.of(new SkillVariantTalentEffect(STRIKE, STRIKE_SWEEP))),
            COUNTER, node(List.of(ROOT), List.of(new SkillVariantTalentEffect(STRIKE, STRIKE_COUNTER))),
            BOOST, node(List.of(ROOT), List.of(new SkillBoostTalentEffect(STRIKE, 1.1, 1.0, 1.0))));

    private record Node(ResourceLocation playerClass, int cost, List<ResourceLocation> requires, ClassGrade minGrade,
                        List<TalentEffect> effects) implements TalentNode {
    }

    private static TalentNode node(List<ResourceLocation> requires, List<TalentEffect> effects) {
        return new Node(SWORD, requires.isEmpty() ? 0 : 1, requires, ClassGrade.APPRENTICE, effects);
    }

    private static ClassSlot slot(Optional<ResourceLocation> variant, ResourceLocation... bought) {
        return new ClassSlot(0, SWORD, 10, 0, ClassGrade.APPRENTICE, List.of(bought), variant);
    }

    @Test
    void noChoiceMeansThePlainSkillEvenWithBothVariantsBought() {
        assertEquals(Optional.empty(), SkillVariants.variantSkill(TREE, slot(Optional.empty(), SWEEP, COUNTER), STRIKE));
    }

    @Test
    void theChosenOwnedVariantReplacesItsSkillOnly() {
        ClassSlot slot = slot(Optional.of(COUNTER), SWEEP, COUNTER);
        assertEquals(Optional.of(STRIKE_COUNTER), SkillVariants.variantSkill(TREE, slot, STRIKE));
        assertEquals(Optional.empty(), SkillVariants.variantSkill(TREE, slot, OTHER), "another skill is not touched");
    }

    @Test
    void onlyOneVariantIsActiveAtATime() {
        assertEquals(Optional.of(STRIKE_SWEEP), SkillVariants.variantSkill(TREE, slot(Optional.of(SWEEP), SWEEP, COUNTER), STRIKE));
        assertEquals(Optional.of(STRIKE_COUNTER), SkillVariants.variantSkill(TREE, slot(Optional.of(COUNTER), SWEEP, COUNTER), STRIKE));
    }

    @Test
    void aChoiceThatIsNotOwnedFallsBackToThePlainSkill() {
        assertEquals(Optional.empty(), SkillVariants.variantSkill(TREE, slot(Optional.of(COUNTER), SWEEP), STRIKE));
    }

    @Test
    void aRemovedOrNonVariantNodeFallsBackToThePlainSkill() {
        ResourceLocation gone = ResourceLocation.parse("test:removed_node");
        assertEquals(Optional.empty(), SkillVariants.variantSkill(TREE, slot(Optional.of(gone), gone), STRIKE));
        assertEquals(Optional.empty(), SkillVariants.variantSkill(TREE, slot(Optional.of(BOOST), BOOST), STRIKE));
    }

    @Test
    void anotherClassDoesNotUseTheVariant() {
        ClassSlot mage = new ClassSlot(0, MAGE, 10, 0, ClassGrade.APPRENTICE, List.of(SWEEP), Optional.of(SWEEP));
        assertEquals(Optional.empty(), SkillVariants.variantSkill(TREE, mage, STRIKE));
    }

    @Test
    void refundingTheChosenNodeClearsTheChoiceAndKeepsOtherUnlocks() {
        ClassSlot chosen = slot(Optional.of(SWEEP), SWEEP, COUNTER);
        assertEquals(Optional.empty(), chosen.withTalents(List.of()).variant(), "a full refund clears the choice");
        ClassSlot kept = chosen.withTalents(List.of(SWEEP));
        assertEquals(Optional.of(SWEEP), kept.variant(), "a choice still bought stays");
        assertTrue(chosen.withVariant(Optional.of(COUNTER)).talents().containsAll(List.of(SWEEP, COUNTER)), "switching keeps every unlock");
    }
}
