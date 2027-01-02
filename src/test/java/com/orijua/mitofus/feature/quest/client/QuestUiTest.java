package com.orijua.mitofus.feature.quest.client;

import com.google.gson.JsonObject;
import com.orijua.mitofus.core.client.UiStyle;
import com.orijua.mitofus.feature.quest.QuestTurnIn.Status;
import com.orijua.mitofus.lang.LangFiles;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuestUiTest {
    @Test
    void notActiveIsMuted() {
        assertEquals(UiStyle.MUTED, QuestUi.accent(false, false));
    }

    @Test
    void activeIsGold() {
        assertEquals(UiStyle.GOLD, QuestUi.accent(true, false));
    }

    @Test
    void doneIsGood() {
        assertEquals(UiStyle.GOOD, QuestUi.accent(true, true));
    }

    @Test
    void barIsAmberWhileAdvancingAndXpGreenWhenDone() {
        assertEquals(UiStyle.COOLDOWN, QuestUi.barColor(false));
        assertEquals(UiStyle.XP, QuestUi.barColor(true));
    }

    /** The keys are built from the status, so the check for literal keys does not see them. */
    @ParameterizedTest
    @ValueSource(strings = {"en_us.json", "es_es.json"})
    void everyStatusHasItsTexts(String file) {
        JsonObject lang = LangFiles.load(file);
        for (Status status : Status.values()) {
            assertTrue(lang.has(QuestUi.statusKey(status)), QuestUi.statusKey(status) + " in " + file);
        }
        for (Status finished : EnumSet.complementOf(EnumSet.of(Status.IN_PROGRESS, Status.CARRYING))) {
            assertTrue(lang.has(QuestUi.cueKey(finished)), QuestUi.cueKey(finished) + " in " + file);
        }
    }

    @Test
    void theHudCueIsLeftOutWhenItWouldWidenThePanelPastHalfTheScreen() {
        assertTrue(QuestUi.cueFits(150, 120, 10, 320));
        assertFalse(QuestUi.cueFits(151, 120, 10, 320));
        // Another quest already makes the panel that wide.
        assertTrue(QuestUi.cueFits(200, 200, 10, 320));
        assertFalse(QuestUi.cueFits(201, 200, 10, 320));
    }

    @Test
    void theStoryGivesUpLinesOnAShortWindowButNeverAllOfThem() {
        assertEquals(2, QuestUi.storyLines(2, 100, 80, 10));
        assertEquals(1, QuestUi.storyLines(2, 100, 81, 10));
        assertEquals(1, QuestUi.storyLines(2, 100, 140, 10));
        assertEquals(2, QuestUi.storyLines(2, 300, 80, 10));
    }
}
