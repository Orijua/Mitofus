package com.orijua.mitofus.feature.quest;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlayerQuestsTest {
    private static final ResourceLocation SECRET = ResourceLocation.fromNamespaceAndPath("test", "secret");
    private static final ResourceLocation OTHER = ResourceLocation.fromNamespaceAndPath("test", "other");

    @Test
    void discoverAddsOnceAndKeepsTheRest() {
        PlayerQuests quests = PlayerQuests.EMPTY.accept(OTHER, 3).discover(SECRET);
        assertTrue(quests.isDiscovered(SECRET));
        assertTrue(quests.isActive(OTHER), "active quests are kept");
        assertSame(quests, quests.discover(SECRET), "discovering twice changes nothing");
        assertTrue(quests.complete(OTHER).isDiscovered(SECRET), "completing another quest keeps the discovery");
    }

    @Test
    void discoveriesAreNewUntilSeen() {
        PlayerQuests quests = PlayerQuests.EMPTY.discover(SECRET);
        assertTrue(quests.isNew(SECRET) && quests.hasNew());
        PlayerQuests seen = quests.seeAllDiscovered();
        assertFalse(seen.isNew(SECRET) || seen.hasNew(), "seen once the tab is opened");
        assertTrue(seen.isDiscovered(SECRET), "seeing it keeps it discovered");
        assertSame(seen, seen.seeAllDiscovered(), "nothing new, nothing changes");
        assertTrue(seen.discover(OTHER).isNew(OTHER), "a later discovery is new again");
        assertFalse(PlayerQuests.EMPTY.isNew(SECRET), "undiscovered quests are never new");
    }

    @Test
    void discoveringOneQuestDoesNotRevealAnother() {
        assertFalse(PlayerQuests.EMPTY.discover(OTHER).isDiscovered(SECRET));
    }

    @Test
    void deliveriesAddUpOnlyOnActiveQuests() {
        PlayerQuests quests = PlayerQuests.EMPTY.accept(OTHER, 0).deliver(OTHER, 40).deliver(OTHER, 24);
        assertEquals(64, quests.active().get(OTHER), "partial deliveries add up");
        assertSame(quests, quests.deliver(SECRET, 5), "a quest that isn't active takes nothing");
        assertSame(quests, quests.deliver(OTHER, 0), "nothing delivered, nothing changes");
    }

    @Test
    void completionsAreCounted() {
        PlayerQuests quests = PlayerQuests.EMPTY.accept(OTHER, 0).complete(OTHER).accept(OTHER, 0).complete(OTHER);
        assertEquals(2, quests.timesCompleted(OTHER));
        assertEquals(List.of(OTHER), quests.completed(), "listed as completed once");
        assertEquals(0, quests.timesCompleted(SECRET));
    }

    @Test
    void acceptedQuestsAreFollowedWhileThereIsRoom() {
        PlayerQuests quests = PlayerQuests.EMPTY;
        for (int i = 0; i < PlayerQuests.MAX_TRACKED + 1; i++) {
            quests = quests.accept(ResourceLocation.fromNamespaceAndPath("test", "q" + i), 0);
        }
        assertEquals(PlayerQuests.MAX_TRACKED, quests.tracked().size());
        assertFalse(quests.isTracked(ResourceLocation.fromNamespaceAndPath("test", "q" + PlayerQuests.MAX_TRACKED)), "no room for the last");
    }

    @Test
    void followingTogglesOnlyActiveQuestsAndStopsWhenTheyEnd() {
        PlayerQuests quests = PlayerQuests.EMPTY.accept(OTHER, 0);
        assertTrue(quests.isTracked(OTHER));
        assertFalse(quests.toggleTracked(OTHER).isTracked(OTHER), "unfollowed");
        assertTrue(quests.toggleTracked(OTHER).toggleTracked(OTHER).isTracked(OTHER), "followed again");
        assertSame(quests, quests.toggleTracked(SECRET), "a quest that isn't active can't be followed");
        assertFalse(quests.complete(OTHER).isTracked(OTHER), "a completed quest stops being followed");
        assertFalse(quests.abandon(OTHER, 0).isTracked(OTHER), "so does an abandoned one");
    }

    @Test
    void aFullHudFollowsNothingMore() {
        PlayerQuests quests = PlayerQuests.EMPTY;
        for (int i = 0; i < PlayerQuests.MAX_TRACKED; i++) {
            quests = quests.accept(ResourceLocation.fromNamespaceAndPath("test", "q" + i), 0);
        }
        quests = quests.accept(OTHER, 0);
        assertSame(quests, quests.toggleTracked(OTHER));
    }

    @Test
    void aFailedOrAbandonedQuestWaitsAndCanBeTakenAgain() {
        PlayerQuests failed = PlayerQuests.EMPTY.accept(OTHER, 0).fail(OTHER, 1000);
        assertFalse(failed.isActive(OTHER) || failed.isTracked(OTHER) || failed.isCompleted(OTHER), "closed");
        assertTrue(failed.isWaiting(OTHER, 999), "waits until the retry time");
        assertFalse(failed.isWaiting(OTHER, 1000), "then it can be taken again");
        assertEquals(1000L, failed.retryAt(OTHER).getAsLong());
        PlayerQuests again = failed.accept(OTHER, 0);
        assertTrue(again.isActive(OTHER) && again.retryAt(OTHER).isEmpty(), "taking it again clears the wait");
        PlayerQuests abandoned = PlayerQuests.EMPTY.accept(OTHER, 0).abandon(OTHER, 500);
        assertTrue(abandoned.isWaiting(OTHER, 0) && !abandoned.isActive(OTHER), "abandoning waits too");
        assertFalse(PlayerQuests.EMPTY.accept(OTHER, 0).complete(OTHER).isWaiting(OTHER, 0), "completing never waits");
    }

    @Test
    void theWaitSurvivesSavingAndOldFailuresCanBeTakenAgain() {
        PlayerQuests waiting = PlayerQuests.EMPTY.accept(OTHER, 0).fail(OTHER, 1000);
        PlayerQuests loaded = PlayerQuests.CODEC.parse(JsonOps.INSTANCE,
                PlayerQuests.CODEC.encodeStart(JsonOps.INSTANCE, waiting).getOrThrow()).getOrThrow();
        assertEquals(1000L, loaded.retryAt(OTHER).getAsLong());
        PlayerQuests old = PlayerQuests.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(
                "{\"failed\": [\"test:other\"], \"deadlines\": {\"test:secret\": 5}, \"warned\": [\"test:secret\"]}")).getOrThrow();
        assertFalse(old.isWaiting(OTHER, 0), "a quest failed for good in an old save can be taken again");
        assertTrue(old.retryAt().isEmpty(), "old deadlines are dropped");
    }

    @Test
    void aRunSavedBeforeTheCurrentGoalMarkKeepsItsValueAndStaysUnmarked() {
        PlayerQuests loaded = PlayerQuests.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString("{\"active\": {\"test:other\": 3}}")).getOrThrow();
        assertEquals(3, loaded.active().get(OTHER), "the stored delivery is kept exactly");
        assertFalse(loaded.isOnCurrentGoal(OTHER), "an old run is not on the current goal");
    }

    @Test
    void theCurrentGoalMarkSurvivesSavingAndGoesWithTheRun() {
        PlayerQuests marked = PlayerQuests.EMPTY.accept(OTHER, 7).onCurrentGoal(OTHER);
        PlayerQuests loaded = PlayerQuests.CODEC.parse(JsonOps.INSTANCE,
                PlayerQuests.CODEC.encodeStart(JsonOps.INSTANCE, marked).getOrThrow()).getOrThrow();
        assertTrue(loaded.isOnCurrentGoal(OTHER) && loaded.active().get(OTHER) == 7, "mark and baseline survive a reload");
        assertSame(PlayerQuests.EMPTY, PlayerQuests.EMPTY.onCurrentGoal(OTHER), "only an active run is marked");
        assertFalse(marked.complete(OTHER).isOnCurrentGoal(OTHER), "completing clears the mark");
        assertFalse(marked.abandon(OTHER, 0).isOnCurrentGoal(OTHER), "abandoning clears the mark");
    }
}
