package com.orijua.mitofus.feature.progression.client;

import com.orijua.mitofus.core.client.JournalLayout;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StatusLayoutTest {
    private static final int STATS = 5;

    @Test
    void roomyJournalShowsStatusWithoutScrolling() {
        JournalLayout.Geometry g = JournalLayout.fit(0, 854, 480);
        int width = g.contentWidth();
        assertTrue(StatusLayout.wide(width));
        assertTrue(StatusLayout.contentHeight(width, STATS) <= g.bodyBottom() - g.bodyTop());
        assertEquals(2, StatusLayout.columns(width));
    }

    @Test
    void wideLayoutPutsResourcesBesideTheModel() {
        int width = 408;
        assertEquals(0, StatusLayout.resourcesY(width));
        assertEquals(StatusLayout.EQUIPMENT_WIDTH + StatusLayout.GAP, StatusLayout.resourcesX(width));
        assertTrue(StatusLayout.resourcesWidth(width) >= 120);
    }

    /** At 427 x 240 the resources still fit beside the model, but two attribute columns would cut their names. */
    @Test
    void attributesKeepOneColumnUntilEachHasRoom() {
        int width = JournalLayout.fit(0, 427, 240).contentWidth();
        assertTrue(StatusLayout.wide(width));
        assertEquals(1, StatusLayout.columns(width));
        assertEquals(2, StatusLayout.columns(408));
    }

    @Test
    void narrowLayoutStacksInOneColumn() {
        int width = JournalLayout.fit(0, 250, 162).contentWidth();
        assertFalse(StatusLayout.wide(width));
        assertEquals(1, StatusLayout.columns(width));
        assertEquals(StatusLayout.BOX_HEIGHT + StatusLayout.GAP, StatusLayout.resourcesY(width));
        assertEquals(width, StatusLayout.columnWidth(width));
    }

    @Test
    void statRowsDoNotOverlapAndFitTheContent() {
        for (int width : new int[]{202, 408}) {
            int bottom = StatusLayout.contentHeight(width, STATS);
            for (int i = 0; i < STATS; i++) {
                int x = StatusLayout.statX(width, STATS, i);
                int y = StatusLayout.statY(width, STATS, i);
                assertTrue(x + StatusLayout.columnWidth(width) <= width, "stat " + i + " inside at width " + width);
                assertTrue(y - 4 >= StatusLayout.statsTop(width));
                assertTrue(y - 4 + StatusLayout.STAT_ROW <= bottom);
                for (int j = 0; j < i; j++) {
                    boolean same = StatusLayout.statX(width, STATS, j) == x && StatusLayout.statY(width, STATS, j) == y;
                    assertFalse(same, "stats " + j + " and " + i + " share a place");
                }
            }
        }
    }

    @Test
    void equipmentSlotsFitInTheirBox() {
        int lastSlotBottom = StatusLayout.SLOT_TOP + 3 * StatusLayout.SLOT_STEP + StatusLayout.SLOT;
        assertTrue(lastSlotBottom <= StatusLayout.BOX_HEIGHT);
        int barBottom = StatusLayout.RESOURCE_Y + 2 * StatusLayout.RESOURCE_STEP + StatusLayout.BAR_OFFSET + StatusLayout.BAR_HEIGHT;
        assertTrue(barBottom < StatusLayout.BOX_HEIGHT);
        assertTrue(StatusLayout.pointsY(408) >= StatusLayout.BOX_HEIGHT);
    }
}
