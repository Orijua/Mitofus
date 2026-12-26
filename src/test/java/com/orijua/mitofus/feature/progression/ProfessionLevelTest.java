package com.orijua.mitofus.feature.progression;

import com.mojang.serialization.JsonOps;
import com.google.gson.JsonParser;
import com.orijua.mitofus.core.config.JobXpBalance;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The level, milestones and stored XP of a job with a level of its own. */
class ProfessionLevelTest {
    private static final JobXpBalance BALANCE = new JobXpBalance(10, List.of(25, 50, 100), Map.of());
    private static final ResourceLocation FARMER = ResourceLocation.fromNamespaceAndPath("mitofus", "farmer");
    private static final ResourceLocation FISHER = ResourceLocation.fromNamespaceAndPath("mitofus", "fisher");

    private static ProfessionLevel at(int xp) {
        return ProfessionLevel.of(xp, 100, BALANCE);
    }

    @Test
    void eachLevelStartsExactlyAtItsXp() {
        for (int level : new int[]{1, 25, 50, 100}) {
            int start = 10 * level * level;
            assertEquals(level - 1, at(start - 1).level(), "one XP short of level " + level);
            assertEquals(level, at(start).level(), "level " + level);
        }
        assertEquals(0, at(0).level());
        assertEquals(625, 10 * 25 * 25 / 10, "ripe crops to level 25 at 10 XP each");
    }

    @Test
    void theXpInsideALevelCountsFromWhereItStarts() {
        assertEquals(0, at(0).xpInLevel());
        assertEquals(10, at(0).xpForLevel());
        assertEquals(20, at(60).xpInLevel());
        assertEquals(50, at(60).xpForLevel());
    }

    @Test
    void milestonesAreReachedAtTheirLevel() {
        assertEquals(List.of(), at(6249).reachedMilestones());
        assertEquals(25, at(6249).nextMilestone());
        assertEquals(List.of(25), at(6250).reachedMilestones());
        assertEquals(50, at(6250).nextMilestone());
        assertEquals(List.of(25, 50), at(25_000).reachedMilestones());
        assertEquals(List.of(25, 50, 100), at(100_000).reachedMilestones());
        assertEquals(0, at(100_000).nextMilestone());
        assertEquals(List.of(25), ProfessionLevel.of(100_000, 30, BALANCE).milestones(), "none past the job's cap");
    }

    @Test
    void theLevelStopsAtTheCapAndKeepsTheXp() {
        ProfessionLevel level = at(Integer.MAX_VALUE);
        assertEquals(100, level.level());
        assertEquals(Integer.MAX_VALUE, level.xp());
        assertTrue(level.maxed());
        assertEquals(0, level.xpInLevel());
        assertEquals(0, level.xpForLevel());
    }

    @Test
    void theSteepestCurveAndHighestCapFitAnInt() {
        JobXpBalance steep = new JobXpBalance(JobXpBalance.MAX_XP_PER_LEVEL_SQUARED, List.of(), Map.of());
        int start = ProgressionRules.quadraticXpFor(JobDefinition.MAX_LEVEL_LIMIT, steep.xpPerLevelSquared());
        assertEquals(2_000_000_000, start);
        ProfessionLevel below = ProfessionLevel.of(start - 1, JobDefinition.MAX_LEVEL_LIMIT, steep);
        assertEquals(999, below.level());
        assertEquals(below.xpForLevel() - 1, below.xpInLevel());
        assertEquals(1000, ProfessionLevel.of(start, JobDefinition.MAX_LEVEL_LIMIT, steep).level());
    }

    /** The shared formula gives the smithing curve exactly what its own one gave. */
    @Test
    void theSmithingCurveIsUnchanged() {
        for (int xp = -5; xp <= 120_000; xp++) {
            assertEquals((int) Math.floor(Math.sqrt(Math.max(0, xp) / 10.0)), ProgressionRules.smithingLevel(xp));
        }
        assertEquals((int) Math.floor(Math.sqrt(Integer.MAX_VALUE / 10.0)), ProgressionRules.smithingLevel(Integer.MAX_VALUE));
        for (int level = -1; level <= 1000; level++) {
            assertEquals(Math.max(0, level) * Math.max(0, level) * 10, ProgressionRules.smithingXpFor(level));
        }
    }

    @Test
    void aJobIsLearnedOnceAndOnlyLearnedJobsTakeXp() {
        PlayerProfessions none = PlayerProfessions.EMPTY;
        assertSame(none, none.addXp(FARMER, 10), "not learned: no XP");
        PlayerProfessions farmer = none.learn(FARMER).addXp(FARMER, 10);
        assertEquals(10, farmer.xp().get(FARMER));
        assertSame(farmer, farmer.learn(FARMER), "learning again keeps the XP");
        assertSame(farmer, farmer.addXp(FARMER, -5));
        assertFalse(farmer.learned(FISHER));
        assertEquals(Integer.MAX_VALUE, farmer.addXp(FARMER, Integer.MAX_VALUE).xp().get(FARMER), "XP never wraps around");
    }

    @Test
    void savedXpIsCheckedAndUnknownJobsAreKept() {
        PlayerProfessions saved = PlayerProfessions.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"xp\": {\"mitofus:farmer\": 0, \"gone:job\": 7}}")).getOrThrow();
        assertTrue(saved.learned(FARMER));
        assertEquals(7, saved.xp().get(ResourceLocation.parse("gone:job")));
        assertEquals(saved, PlayerProfessions.CODEC.parse(JsonOps.INSTANCE,
                PlayerProfessions.CODEC.encodeStart(JsonOps.INSTANCE, saved).getOrThrow()).getOrThrow());
        assertTrue(PlayerProfessions.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString("{\"xp\": {\"mitofus:farmer\": -1}}")).isError());
    }
}
