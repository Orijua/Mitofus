package com.orijua.mitofus.feature.combination;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LegendRulesTest {
    private static final ResourceLocation DUELIST = ResourceLocation.parse("mitofus:arcane_duelist");
    private static final ResourceLocation PAIR = ResourceLocation.parse("mitofus:spellsword");
    private static final LegendRules.Facts GOOD = new LegendRules.Facts(3, List.of("a", "b", "c"), Optional.of("c"));

    @Test
    void aWellWrittenFinalClassAndItsRewardsPass() {
        List<String> problems = LegendRules.validate(Map.of(DUELIST, GOOD, PAIR, new LegendRules.Facts(2, List.of(), Optional.empty())),
                List.of(new LegendRules.Reward("quest one", DUELIST, Optional.of("a")), new LegendRules.Reward("quest orb", DUELIST, Optional.empty())));
        assertEquals(List.of(), problems);
    }

    @Test
    void badCombinationsAreReported() {
        List<String> problems = LegendRules.validate(Map.of(
                PAIR, new LegendRules.Facts(2, List.of("a"), Optional.empty()),
                DUELIST, new LegendRules.Facts(3, List.of("a", "a"), Optional.of("z"))), List.of());
        assertEquals(3, problems.size(), problems.toString());
        assertTrue(problems.stream().anyMatch(p -> p.contains("only a final class")));
        assertTrue(problems.stream().anyMatch(p -> p.contains("written twice")));
        assertTrue(problems.stream().anyMatch(p -> p.contains("does not have")));
    }

    @Test
    void rewardsMustNameSomethingThatExists() {
        List<String> problems = LegendRules.validate(Map.of(DUELIST, GOOD, PAIR, new LegendRules.Facts(2, List.of(), Optional.empty())), List.of(
                new LegendRules.Reward("quest ghost", ResourceLocation.parse("mitofus:ghost"), Optional.of("a")),
                new LegendRules.Reward("quest missing", DUELIST, Optional.of("z")),
                new LegendRules.Reward("quest orb", PAIR, Optional.empty())));
        assertEquals(3, problems.size(), problems.toString());
    }

    @Test
    void earnedTalentsAddUpAndNeverRepeat() {
        PlayerLegends legends = PlayerLegends.EMPTY.withTalent(DUELIST, "a").withTalent(DUELIST, "b");
        assertSame(legends, legends.withTalent(DUELIST, "a"), "owning it again changes nothing");
        assertEquals(List.of("a", "b"), legends.talentsOf(DUELIST));
        assertFalse(legends.isLegendary(DUELIST));
        PlayerLegends legendary = legends.withLegendary(DUELIST);
        assertTrue(legendary.isLegendary(DUELIST));
        assertSame(legendary, legendary.withLegendary(DUELIST));
        assertEquals(legendary, PlayerLegends.CODEC.parse(com.mojang.serialization.JsonOps.INSTANCE,
                PlayerLegends.CODEC.encodeStart(com.mojang.serialization.JsonOps.INSTANCE, legendary).getOrThrow()).getOrThrow());
    }
}
