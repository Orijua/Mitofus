package com.orijua.mitofus.feature.skill.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SkillBarsLayoutTest {
    /** Scaled screen sizes of an 856 x 512 window at GUI scales 1 to 4. */
    private static final int[][] SCREENS = {{856, 512}, {428, 256}, {285, 170}, {214, 128}, {1920, 1080}, {640, 360}, {285, 512}, {250, 512}, {257, 600}, {258, 162}};

    private static void assertSeparated(SkillBarsLayout l, int lines) {
        int listEnd = l.listTop() + l.rows() * SkillBarsLayout.ROW;
        int gridEnd = l.gridTop() + SkillBarsLayout.GRID * l.cell() + (SkillBarsLayout.GRID - 1) * SkillBarsLayout.CELL_GAP;
        assertTrue(l.hintY() >= Math.max(listEnd - 2, gridEnd), "hint under list and grid");
        assertTrue(l.hintBottom() <= l.doneY(), "hint ends before Done: " + l + " lines " + lines);
        assertTrue(l.doneY() + SkillBarsLayout.DONE_HEIGHT <= l.height());
    }

    @Test
    void hintNeverOverlapsDoneForAnyLineCount() {
        for (int[] screen : SCREENS) {
            for (int lines = 0; lines <= 6; lines++) {
                SkillBarsLayout l = SkillBarsLayout.compute(screen[0], screen[1], lines);
                assertSeparated(l, lines);
            }
        }
    }

    @Test
    void reproducedWindowKeepsEveryHintLineAndFits() {
        // 856 x 512 at GUI scale 2 is 428 x 256; Spanish wraps to the most lines.
        for (int lines = 1; lines <= 4; lines++) {
            SkillBarsLayout l = SkillBarsLayout.compute(428, 256, lines);
            assertEquals(lines, l.hintLines());
            assertTrue(l.height() <= 256 - 8, "fits: " + l);
        }
    }

    @Test
    void roomyScreenKeepsTheOriginalSizes() {
        SkillBarsLayout l = SkillBarsLayout.compute(1920, 1080, 3);
        assertEquals(320, l.width());
        assertEquals(7, l.rows());
        assertEquals(36, l.cell());
    }

    @Test
    void smallScreenShrinksListAndSlotsBeforeDroppingTheHint() {
        SkillBarsLayout l = SkillBarsLayout.compute(285, 170, 3);
        assertTrue(l.height() <= 170 - 8 || (l.hintLines() == 0 && l.cell() == SkillBarsLayout.MIN_CELL));
        assertTrue(l.width() <= 285 - 8);
        assertTrue(l.rows() >= SkillBarsLayout.MIN_ROWS);
    }

    @Test
    void columnsNeverTouch() {
        for (int[] screen : SCREENS) {
            SkillBarsLayout l = SkillBarsLayout.compute(screen[0], screen[1], 3);
            int listRight = SkillBarsLayout.PADDING + 150 + 6;
            int gridLeft = l.width() - SkillBarsLayout.PADDING - l.gridWidth();
            assertTrue(listRight <= gridLeft, "columns: " + l);
        }
    }

    @Test
    void narrowTallScreensKeepTheColumnsApart() {
        for (int w = SkillBarsLayout.MIN_WIDTH; w <= 400; w++) {
            for (int h : new int[] {162, 170, 256, 512, 1080}) {
                for (int lines = 0; lines <= 5; lines++) {
                    SkillBarsLayout l = SkillBarsLayout.compute(w, h, lines);
                    int listRight = SkillBarsLayout.PADDING + SkillBarsLayout.LIST_WIDTH + SkillBarsLayout.LIST_GAP;
                    int gridLeft = l.width() - SkillBarsLayout.PADDING - l.gridWidth();
                    assertTrue(listRight <= gridLeft, w + "x" + h + " " + l);
                    assertTrue(l.width() <= Math.max(SkillBarsLayout.MIN_WIDTH, w - 8), "panel fits " + w + " " + l);
                    assertSeparated(l, lines);
                }
            }
        }
    }

    @Test
    void cellFollowsWidthAtTheBoundaries() {
        assertEquals(SkillBarsLayout.MIN_CELL, SkillBarsLayout.cellForWidth(SkillBarsLayout.MIN_WIDTH));
        assertEquals(31, SkillBarsLayout.cellForWidth(277));
        assertEquals(SkillBarsLayout.CELL, SkillBarsLayout.cellForWidth(320));
        assertEquals(31, SkillBarsLayout.compute(285, 512, 3).cell());
    }

    @Test
    void panelWidthNeverUnderTheMinimum() {
        assertEquals(SkillBarsLayout.MIN_WIDTH, SkillBarsLayout.panelWidth(100));
        assertEquals(SkillBarsLayout.MIN_WIDTH, SkillBarsLayout.panelWidth(258));
        assertEquals(278, SkillBarsLayout.panelWidth(286));
        assertEquals(320, SkillBarsLayout.panelWidth(2000));
    }

    @Test
    void hintIsWholeOrAbsentNeverCut() {
        for (int[] screen : SCREENS) {
            for (int lines = 1; lines <= 6; lines++) {
                int shown = SkillBarsLayout.compute(screen[0], screen[1], lines).hintLines();
                assertTrue(shown == lines || shown == 0, screen[0] + "x" + screen[1] + " lines " + lines + " shown " + shown);
            }
        }
        assertEquals(0, SkillBarsLayout.compute(285, 170, 4).hintLines());
    }

    @Test
    void smallestSupportedScreenFitsWithoutHint() {
        SkillBarsLayout l = SkillBarsLayout.compute(SkillBarsLayout.MIN_WIDTH + 8, 162, 4);
        assertTrue(l.height() <= 162 - 8, l.toString());
        assertEquals(0, l.hintLines());
    }

    @Test
    void emptyPromptLinesStayInsideTheListArea() {
        for (int[] screen : SCREENS) {
            SkillBarsLayout l = SkillBarsLayout.compute(screen[0], screen[1], 3);
            assertTrue(l.emptyLines() >= 1);
            int promptBottom = l.listTop() + l.emptyLines() * SkillBarsLayout.HINT_LINE;
            assertTrue(promptBottom <= l.listTop() + l.rows() * SkillBarsLayout.ROW, "prompt inside list: " + l);
            assertTrue(promptBottom <= l.hintY() || l.hintLines() == 0 || promptBottom <= l.doneY(), "prompt above hint: " + l);
        }
    }

    @Test
    void spanishEmptyPromptWrapsAtTheMinimumWindow() {
        // 5 px per character stands in for the font; the Spanish prompt is 60 characters, wider than the 150 px column.
        String prompt = "Aún no conoces ninguna habilidad. Lee un libro de habilidad.";
        SkillBarsLayout l = SkillBarsLayout.compute(250, 162, 4);
        java.util.List<String> lines = new java.util.ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : prompt.split(" ")) {
            if (line.length() > 0 && (line.length() + 1 + word.length()) * 5 > SkillBarsLayout.LIST_WIDTH) {
                lines.add(line.toString());
                line.setLength(0);
            }
            line.append(line.length() > 0 ? " " : "").append(word);
        }
        lines.add(line.toString());
        java.util.List<String> shown = com.orijua.mitofus.core.client.TextFit.clampLines(lines, l.emptyLines(), SkillBarsLayout.LIST_WIDTH, str -> str.length() * 5);
        assertEquals(lines, shown, "the whole prompt is kept, not cut");
        assertTrue(lines.size() > 1);
        for (String s : shown) {
            assertTrue(s.length() * 5 <= SkillBarsLayout.LIST_WIDTH);
        }
    }
}
