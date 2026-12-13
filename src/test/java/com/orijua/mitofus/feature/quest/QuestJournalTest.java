package com.orijua.mitofus.feature.quest;

import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuestJournalTest {
    private static final ResourceLocation WOOD = id("wood");
    private static final ResourceLocation IRON = id("iron");
    private static final ResourceLocation PLAGUE = id("plague");
    private static final ResourceLocation SECRET = id("secret");
    private static final ResourceLocation UNLOCK = id("unlock");

    private static final List<QuestJournal.Entry> QUESTS = List.of(
            new QuestJournal.Entry(WOOD, "smith"),
            new QuestJournal.Entry(IRON, "smith"),
            new QuestJournal.Entry(PLAGUE, "board"),
            new QuestJournal.Entry(SECRET, "hidden"),
            new QuestJournal.Entry(UNLOCK, "class"));

    @Test
    void aNewPlayerSeesNothingAtAll() {
        QuestJournal.View view = QuestJournal.build(QUESTS, PlayerQuests.EMPTY);
        assertTrue(view.active().isEmpty(), "no quest offered in the tab");
        assertTrue(view.setAside().isEmpty());
        assertTrue(view.completed().isEmpty());
    }

    @Test
    void activeAndCompletedAreSeparateAndNothingElseIsListed() {
        PlayerQuests state = PlayerQuests.EMPTY.accept(WOOD, 0).complete(WOOD).accept(IRON, 0).accept(PLAGUE, 0)
                .discover(SECRET);
        QuestJournal.View view = QuestJournal.build(QUESTS, state);
        assertEquals(List.of(new QuestJournal.Group("smith", List.of(IRON)), new QuestJournal.Group("board", List.of(PLAGUE))),
                view.active());
        assertEquals(List.of(new QuestJournal.Group("smith", List.of(WOOD))), view.completed());
        assertTrue(view.setAside().isEmpty(), "a discovered quest not taken is not listed");
    }

    @Test
    void aRepeatableInProgressIsActiveNotCompleted() {
        PlayerQuests state = PlayerQuests.EMPTY.accept(PLAGUE, 0).complete(PLAGUE).accept(PLAGUE, 0);
        QuestJournal.View view = QuestJournal.build(QUESTS, state);
        assertEquals(List.of(new QuestJournal.Group("board", List.of(PLAGUE))), view.active());
        assertTrue(view.completed().isEmpty());
    }

    @Test
    void aDroppedQuestIsSetAsideUntilTakenUp() {
        PlayerQuests dropped = PlayerQuests.EMPTY.accept(SECRET, 0, false).abandon(SECRET, 0).setAside(SECRET);
        assertEquals(List.of(SECRET), QuestJournal.build(QUESTS, dropped).setAside());
        PlayerQuests takenUp = dropped.accept(SECRET, 0);
        assertTrue(QuestJournal.build(QUESTS, takenUp).setAside().isEmpty(), "taken up again");
        assertEquals(List.of(new QuestJournal.Group("hidden", List.of(SECRET))), QuestJournal.build(QUESTS, takenUp).active());
    }

    @Test
    void startingOnItsOwnKeepsTheFollowedQuests() {
        PlayerQuests state = PlayerQuests.EMPTY.accept(WOOD, 0).accept(UNLOCK, 0, false);
        assertEquals(List.of(WOOD), state.tracked());
        assertEquals(Map.of(WOOD, 0, UNLOCK, 0), state.active());
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("mitofus", path);
    }
}
