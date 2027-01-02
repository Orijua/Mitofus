package com.orijua.mitofus.feature.skill.client;

import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SlotCuePlaceTest {
    /** Widths without the trailing gap: "1", "15", "99+" and the drop. */
    private static final int[] CUES = {5, 11, 17, 5};
    /** Scaled GUI widths: 320 is the game's minimum. */
    private static final int[] WIDTHS = {320, 340, 428, 590, 960, 1920};

    @Test
    void everyCueStaysInItsSlotUnderTheKeyLabel() {
        for (int width : CUES) {
            SlotCuePlace place = SlotCuePlace.place(428, 100, 200, width, SlotCuePlace.TEXT_HEIGHT).orElseThrow();
            assertTrue(place.x() - 1 >= 100 && place.x() + width + 1 <= 120, "inside the slot: " + place);
            assertTrue(place.y() - 1 >= 200 + SlotCuePlace.KEY_LABEL_BOTTOM, "under the key label: " + place);
            assertTrue(place.y() + SlotCuePlace.TEXT_HEIGHT + 1 <= 220, "above the bottom: " + place);
        }
    }

    @Test
    void combatRowFitsOnEveryScreen() {
        for (int width : WIDTHS) {
            int left = (width - 9 * SlotCuePlace.SLOT) / 2;
            for (int i = 0; i < 9; i++) {
                assertTrue(SlotCuePlace.place(width, left + i * SlotCuePlace.SLOT, 219, 17, 7).isPresent(), "slot " + i + " at " + width);
            }
        }
    }

    @Test
    void slotCutByTheScreenEdgeShowsNoCue() {
        // At the minimum width the third quick slot starts at 303 and ends past the edge.
        assertTrue(SlotCuePlace.place(320, 281, 219, 5, 7).isPresent());
        assertEquals(Optional.empty(), SlotCuePlace.place(320, 303, 219, 5, 7));
        assertTrue(SlotCuePlace.place(323, 303, 219, 5, 7).isPresent());
    }

    @Test
    void cueThatIsTooBigForTheSlotIsNotDrawn() {
        assertEquals(Optional.empty(), SlotCuePlace.place(428, 100, 200, 19, 7));
        assertEquals(Optional.empty(), SlotCuePlace.place(428, 100, 200, 5, 9));
    }
}
