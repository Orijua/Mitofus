package com.orijua.mitofus.feature.quest.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class QuestTrackerPositionTest {
    @Test
    void theDefaultIsTheOldTopLeftCorner() {
        assertEquals(4, QuestTrackerPosition.toPixels(0.0, 480, 120));
    }

    @Test
    void aSavedPositionComesBackAtTheSameScreenSize() {
        double fraction = QuestTrackerPosition.toFraction(200, 480, 120);
        assertEquals(200, QuestTrackerPosition.toPixels(fraction, 480, 120));
    }

    @Test
    void theRightEdgeStaysOnScreenWhenTheScreenShrinks() {
        double right = QuestTrackerPosition.toFraction(480 - 120 - 4, 480, 120);
        assertEquals(1.0, right);
        // A larger GUI scale gives fewer scaled pixels; the panel still ends inside the screen.
        assertEquals(320 - 120 - 4, QuestTrackerPosition.toPixels(right, 320, 120));
    }

    @Test
    void aPanelWiderThanTheScreenSitsAtTheMargin() {
        assertEquals(4, QuestTrackerPosition.toPixels(1.0, 100, 150));
        assertEquals(0.0, QuestTrackerPosition.toFraction(50, 100, 150));
    }
}
