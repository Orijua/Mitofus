package com.orijua.mitofus.core.client;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JournalLayoutTest {
    private static JournalLayout.Groups journal() {
        return new JournalLayout.Groups(MitofusTabs.GROUPS.stream().map(group -> group.views().size()).toList());
    }

    /** The journal the player opens: a view added to a group in {@link MitofusTabs} is counted with nothing else to change. */
    @Test
    void theJournalCountsItsOwnViews() {
        JournalLayout.Groups groups = journal();
        int listed = 0;
        for (int group = 0; group < MitofusTabs.GROUPS.size(); group++) {
            assertEquals(listed, groups.firstView(group));
            for (int i = 0; i < groups.viewsIn(group); i++) {
                assertEquals(group, groups.groupOf(listed++));
            }
            assertTrue(groups.viewsIn(group) > 0, "a group's icon needs a view to open");
        }
        assertEquals(listed, groups.viewCount());
    }

    /** Any number of views in any group: nothing expects a fixed total. */
    @Test
    void anotherViewInAnyGroupNeedsNoOtherChange() {
        for (int grown = 0; grown < 4; grown++) {
            List<Integer> sizes = new ArrayList<>(List.of(4, 3, 1, 3));
            sizes.set(grown, sizes.get(grown) + 1);
            JournalLayout.Groups groups = new JournalLayout.Groups(sizes);
            assertEquals(12, groups.viewCount());
            assertEquals(grown, groups.groupOf(groups.firstView(grown) + groups.viewsIn(grown) - 1));
            assertEquals(3, groups.groupOf(11));
            assertThrows(IllegalArgumentException.class, () -> groups.groupOf(12));
        }
    }

    @Test
    void ctrlTabWalksEveryViewAndWraps() {
        JournalLayout.Groups groups = journal();
        int last = groups.viewCount() - 1;
        assertEquals(1, groups.step(0, 1));
        assertEquals(0, groups.step(last, 1));
        assertEquals(last, groups.step(0, -1));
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
        int lastIcon = g.iconY(MitofusTabs.GROUPS.size() - 1) + JournalLayout.ICON_SIZE;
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
