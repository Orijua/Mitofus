package com.orijua.mitofus.feature.skill.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CombatPageLabelTest {
    /** Scaled GUI widths: 320 is the game's minimum; 590 is the reported 1180 x 812 window at GUI scale 2. */
    private static final int[] WIDTHS = {320, 340, 428, 480, 590, 640, 960, 1920};
    private static final int[] HEIGHTS = {240, 406, 1080};
    /** Widest full label ("Página 2 de 2") and the short one ("2/2"), with room to spare. */
    private static final int FULL = 70;
    private static final int SHORT = 20;
    /** The vanilla XP bar, level number, hearts and food start 22 px above the bottom, over the hotbar band. */
    private static final int HOTBAR_BAND = 22;

    @Test
    void labelStaysInTheHotbarBandRightOfTheRowAndOnScreen() {
        for (int width : WIDTHS) {
            for (int height : HEIGHTS) {
                int rowTop = height - CombatPageLabel.SLOT - 1;
                int rowRight = (width - 9 * CombatPageLabel.SLOT) / 2 + 9 * CombatPageLabel.SLOT;
                CombatPageLabel label = CombatPageLabel.place(width, rowTop, rowRight, FULL);
                int textWidth = label.compact() ? SHORT : FULL;
                assertTrue(label.x() > rowRight, "right of the row at " + width);
                assertTrue(label.x() + textWidth <= width, "on screen at " + width + ": " + label);
                assertTrue(label.y() >= height - HOTBAR_BAND, "below the vanilla bars at " + height);
                assertTrue(label.y() + CombatPageLabel.FONT_HEIGHT + 1 <= height, "above the bottom at " + height);
            }
        }
    }

    @Test
    void fullLabelOnCommonScreensShortOnlyWhenNarrow() {
        assertFalse(CombatPageLabel.place(590, 385, 385, FULL).compact());
        assertTrue(CombatPageLabel.place(320, 219, 250, FULL).compact());
    }
}
