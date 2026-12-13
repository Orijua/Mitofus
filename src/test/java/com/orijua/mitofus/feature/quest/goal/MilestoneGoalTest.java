package com.orijua.mitofus.feature.quest.goal;

import com.orijua.mitofus.feature.progression.PlayerStats;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MilestoneGoalTest {
    private static final ResourceLocation READ = ResourceLocation.fromNamespaceAndPath("mitofus", "read_orbe");

    @Test
    void countsOnlyItsOwnMilestone() {
        MilestoneGoal goal = new MilestoneGoal(READ, 1);
        PlayerCounters counters = PlayerCounters.EMPTY.increment(MilestoneGoal.counterKey(
                ResourceLocation.fromNamespaceAndPath("mitofus", "nuno_secret")));
        assertEquals(0, goal.progress(counters, PlayerStats.DEFAULT), "another milestone doesn't count");
        assertEquals(1, goal.progress(counters.increment(MilestoneGoal.counterKey(READ)), PlayerStats.DEFAULT));
    }

    @Test
    void aDroppedRunKeepsItsCountAndGoesOnFromIt() {
        MilestoneGoal goal = new MilestoneGoal(READ, 5);
        String key = MilestoneGoal.counterKey(READ);
        PlayerCounters counters = PlayerCounters.EMPTY.increment(key);
        int stored = goal.startingValue(counters, PlayerStats.DEFAULT);
        counters = counters.increment(key).increment(key);
        int kept = goal.keptValue(stored, counters, PlayerStats.DEFAULT);
        assertEquals(2, kept);
        counters = counters.increment(key);
        assertEquals(2, goal.questProgress(goal.resumeValue(kept, counters, PlayerStats.DEFAULT), counters, PlayerStats.DEFAULT),
                "back at 2: what happened while it was dropped doesn't count");
    }

    @Test
    void aQuestOnlyCountsWhatHappensAfterItIsAccepted() {
        MilestoneGoal goal = new MilestoneGoal(READ, 1);
        PlayerCounters before = PlayerCounters.EMPTY.increment(MilestoneGoal.counterKey(READ));
        assertTrue(goal.cumulative());
        int stored = goal.startingValue(before, PlayerStats.DEFAULT);
        assertEquals(0, goal.questProgress(stored, before, PlayerStats.DEFAULT));
        assertEquals(1, goal.questProgress(stored, before.increment(MilestoneGoal.counterKey(READ)), PlayerStats.DEFAULT));
    }

    @Test
    void itsTextComesFromTheMilestonesName() {
        assertEquals("goal.mitofus.milestone.read_orbe",
                ((TranslatableContents) new MilestoneGoal(READ, 1).describe().getContents()).getKey());
    }
}
