package com.orijua.mitofus.core.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JournalLayoutTest {
    @Test
    void groupsHoldTheElevenViewsInOrder() {
        int[] expected = {0, 0, 0, 0, 1, 1, 1, 2, 3, 3, 3};
        for (int view = 0; view < JournalLayout.VIEW_COUNT; view++) {
            assertEquals(expected[view], JournalLayout.groupOf(view), "view " + view);
        }
        assertArrayEquals(new int[]{0, 4, 7, 8}, new int[]{JournalLayout.firstView(0), JournalLayout.firstView(1),
                JournalLayout.firstView(2), JournalLayout.firstView(3)});
        int total = 0;
        for (int group = 0; group < JournalLayout.GROUP_NAMES.length; group++) {
            total += JournalLayout.viewsIn(group);
        }
        assertEquals(JournalLayout.VIEW_COUNT, total);
        assertThrows(IllegalArgumentException.class, () -> JournalLayout.groupOf(JournalLayout.VIEW_COUNT));
    }

    @Test
    void ctrlTabWalksEveryViewAndWraps() {
        assertEquals(1, JournalLayout.step(0, 1));
        assertEquals(0, JournalLayout.step(10, 1));
        assertEquals(10, JournalLayout.step(0, -1));
        int view = 0;
        boolean[] seen = new boolean[JournalLayout.VIEW_COUNT];
        for (int i = 0; i < JournalLayout.VIEW_COUNT; i++) {
            seen[view] = true;
            view = JournalLayout.step(view, 1);
        }
        for (boolean each : seen) {
            assertTrue(each);
        }
    }

    @Test
    void roomyScreenGetsTheWantedWindow() {
        JournalLayout.Geometry g = JournalLayout.fit(0, 854, 480);
        assertEquals(JournalLayout.WANTED_WIDTH, g.width());
        assertEquals(JournalLayout.WANTED_HEIGHT, g.height());
        assertEquals(180, g.bodyBottom() - g.bodyTop());
        assertEquals(408, g.contentWidth());
    }

    /** The smallest supported screen (250 x 162 at GUI scale 1): every part still has its own room. */
    @Test
    void smallestScreenKeepsEveryPartReachable() {
        JournalLayout.Geometry g = JournalLayout.fit(0, 250, 162);
        assertTrue(g.left() >= 0 && g.right() <= 250 && g.top() >= 0 && g.bottom() <= 162);
        int lastIcon = g.iconY(JournalLayout.GROUP_NAMES.length - 1) + JournalLayout.ICON_SIZE;
        assertTrue(lastIcon <= g.barTop(), "group icons stay above the bottom bar");
        assertTrue(g.bodyBottom() - g.bodyTop() >= 60, "the body keeps room to scroll through");
        assertTrue(g.contentWidth() >= 180);
        assertTrue(g.top() + JournalLayout.TABS_Y + JournalLayout.TAB_HEIGHT <= g.bodyTop());
    }

    @Test
    void viewTabsKeepTheirWidthWhenTheyFitAndShareTheRoomWhenNot() {
        assertArrayEquals(new int[]{40, 50}, JournalLayout.tabWidths(new int[]{40, 50}, 100));
        int[] shared = JournalLayout.tabWidths(new int[]{60, 60, 60}, 120);
        assertArrayEquals(new int[]{38, 38, 38}, shared);
        assertTrue(shared[0] * 3 + 2 * JournalLayout.TAB_GAP <= 120);
    }

    @Test
    void focusScrollsAHiddenControlIntoSight() {
        // Body from 44 to 132; a button at 150-166 (at scroll 0) needs the body scrolled by 34.
        assertEquals(34, JournalLayout.scrollToShow(0, 150, 166, 44, 132, 200));
        // Scrolled past a button at the top: back up to show it.
        assertEquals(6, JournalLayout.scrollToShow(80, 50, 66, 44, 132, 200));
        // Already in sight: no change; never beyond the limits.
        assertEquals(10, JournalLayout.scrollToShow(10, 60, 76, 44, 132, 200));
        assertEquals(20, JournalLayout.scrollToShow(0, 300, 316, 44, 132, 20));
    }
}
