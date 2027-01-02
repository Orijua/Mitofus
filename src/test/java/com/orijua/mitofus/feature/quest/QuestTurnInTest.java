package com.orijua.mitofus.feature.quest;

import com.orijua.mitofus.feature.quest.QuestTurnIn.Requirement;
import com.orijua.mitofus.feature.quest.QuestTurnIn.Route;
import com.orijua.mitofus.feature.quest.QuestTurnIn.Status;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class QuestTurnInTest {
    @ParameterizedTest
    @CsvSource({
            "MET, QUESTS_TAB, CLAIM",
            "MET, PLACE, RETURN",
            "MET, UNKNOWN, CHECK",
            "MISSING, QUESTS_TAB, REQUIREMENTS",
            "MISSING, PLACE, REQUIREMENTS",
            "MISSING, UNKNOWN, REQUIREMENTS",
            "UNKNOWN, QUESTS_TAB, CHECK",
            "UNKNOWN, PLACE, CHECK",
            "UNKNOWN, UNKNOWN, CHECK"})
    void aFinishedGoalSaysWhatIsNext(Requirement requirement, Route route, Status expected) {
        assertEquals(expected, QuestTurnIn.status(true, 0, 0, requirement, route));
    }

    @ParameterizedTest
    @EnumSource(Route.class)
    void anUnfinishedGoalIsNeverReadyWhereverItIsTurnedIn(Route route) {
        for (Requirement requirement : Requirement.values()) {
            assertEquals(Status.IN_PROGRESS, QuestTurnIn.status(false, 0, 0, requirement, route));
            assertEquals(Status.CARRYING, QuestTurnIn.status(false, 16, 64, requirement, route));
        }
    }

    @Test
    void carriedItemsCountOnlyWhenTheyCoverWhatIsMissing() {
        assertEquals(Status.IN_PROGRESS, QuestTurnIn.status(false, 12, 11, Requirement.MET, Route.PLACE));
        assertEquals(Status.CARRYING, QuestTurnIn.status(false, 12, 12, Requirement.MET, Route.PLACE));
    }
}
