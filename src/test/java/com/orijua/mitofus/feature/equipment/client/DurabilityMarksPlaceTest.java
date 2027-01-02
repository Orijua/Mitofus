package com.orijua.mitofus.feature.equipment.client;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DurabilityMarksPlaceTest {
    /** The bottom of the chat is this far from the bottom of the screen. */
    private static final int CHAT = 40;

    private static DurabilityMarksPlace place(int width, int height, ScreenRectangle quests) {
        return DurabilityMarksPlace.place(width, height, quests).orElseThrow();
    }

    @Test
    void fitsLeftOfTheBarsAndUnderTheChatFromTheSmallestScreen() {
        for (int width : new int[]{320, 427, 480, 640, 960, 1920}) {
            DurabilityMarksPlace place = place(width, 240, null);
            assertEquals(DurabilityMarksPlace.MARGIN, place.x());
            assertTrue(place.x() + DurabilityMarksPlace.WIDTH < width / 2 - DurabilityMarksPlace.LEFT_TAKEN, "bars at " + width);
            assertTrue(place.y() > 240 - CHAT, "chat");
            assertTrue(place.y() + DurabilityMarksPlace.HEIGHT <= 240, "screen");
        }
    }

    @Test
    void hidesWhereThereIsNoRoom() {
        assertEquals(Optional.empty(), DurabilityMarksPlace.place(250, 162, null));
    }

    @Test
    void movesAwayFromTheQuestPanel() {
        ScreenRectangle usual = new ScreenRectangle(4, 4, 150, 60);
        assertEquals(DurabilityMarksPlace.MARGIN, place(480, 270, usual).x());

        ScreenRectangle corner = new ScreenRectangle(4, 206, 150, 60);
        DurabilityMarksPlace right = place(480, 270, corner);
        assertEquals(480 - DurabilityMarksPlace.MARGIN - DurabilityMarksPlace.WIDTH, right.x());
        assertTrue(right.x() > 240 + DurabilityMarksPlace.RIGHT_TAKEN, "clear of the skill slots");
        assertEquals(Optional.empty(), DurabilityMarksPlace.place(320, 240, new ScreenRectangle(4, 176, 150, 60)), "no room at the right");
    }
}
