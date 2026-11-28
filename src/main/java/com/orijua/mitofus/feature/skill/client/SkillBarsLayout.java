package com.orijua.mitofus.feature.skill.client;

import com.orijua.mitofus.core.client.PanelFit;
import com.orijua.mitofus.core.client.UiStyle;

/**
 * Vertical layout of the skill bars window. The hint text (any number of lines) sits under the skill list and the slot grid,
 * and the Done button under the hint, so they never overlap. On a small screen the list shows fewer rows and the slots
 * shrink first; the hint is dropped only when nothing else gives. All offsets are relative to the window top.
 */
record SkillBarsLayout(int width, int height, int rows, int cell, int hintLines, int listTop, int gridTop, int hintY, int doneY) {
    static final int WIDTH = 320;
    /** Skill list (150) plus the smallest slot grid, with padding: under this the two columns would touch. */
    static final int MIN_WIDTH = 250;
    static final int PADDING = 10;
    static final int ROW = 20;
    static final int MAX_ROWS = 7;
    static final int MIN_ROWS = 3;
    static final int CELL = 36;
    static final int MIN_CELL = 22;
    static final int CELL_GAP = 4;
    static final int GRID = 3;
    static final int LIST_WIDTH = 150;
    /** Room the list scrollbar takes beside the list. */
    static final int LIST_GAP = 6;
    static final int GRID_OFFSET = 18;
    static final int HINT_LINE = 10;
    static final int DONE_HEIGHT = 18;
    static final int DONE_GAP = 4;

    /** The window width on this screen; the hint wraps to it, so it is known before the layout. */
    static int panelWidth(int screenWidth) {
        return PanelFit.fit(WIDTH, 0, screenWidth, 0, MIN_WIDTH, 0).width();
    }

    /** The widest slot that keeps the grid clear of the list and its scrollbar at this window width. */
    static int cellForWidth(int width) {
        int gridMax = width - 2 * PADDING - LIST_WIDTH - LIST_GAP;
        return Math.clamp((gridMax - (GRID - 1) * CELL_GAP) / GRID, MIN_CELL, CELL);
    }

    /**
     * The hint is shown whole or not at all, never cut: with no room for every line it is left out and the screen offers
     * it as a tooltip on the title. Smallest supported scaled screen: {@value #MIN_WIDTH} wide and 162 high; under that
     * the window keeps its minimum size and may touch the screen edge.
     */
    static SkillBarsLayout compute(int screenWidth, int screenHeight, int wantedHintLines) {
        int width = panelWidth(screenWidth);
        int listTop = PADDING + UiStyle.LINE + 8;
        int bottom = DONE_GAP + DONE_HEIGHT + PADDING;
        int available = Math.max(0, screenHeight - 2 * PanelFit.MARGIN);
        int widest = cellForWidth(width);
        for (int hint : wantedHintLines > 0 ? new int[] {wantedHintLines, 0} : new int[] {0}) {
            int hintBlock = hint == 0 ? 0 : 2 + hint * HINT_LINE;
            for (int cell = widest; cell >= MIN_CELL; cell--) {
                int grid = GRID_OFFSET + GRID * cell + (GRID - 1) * CELL_GAP;
                for (int rows = MAX_ROWS; rows >= MIN_ROWS; rows--) {
                    int body = Math.max(grid, rows * ROW);
                    int height = listTop + body + hintBlock + bottom;
                    if (height <= available || (hint == 0 && cell == MIN_CELL && rows == MIN_ROWS)) {
                        return build(width, height, rows, cell, hint, listTop, body);
                    }
                }
            }
        }
        throw new IllegalStateException("unreachable");
    }

    private static SkillBarsLayout build(int width, int height, int rows, int cell, int hint, int listTop, int body) {
        int hintY = listTop + body + 2;
        return new SkillBarsLayout(width, height, rows, cell, hint, listTop, listTop + GRID_OFFSET, hintY, height - PADDING - DONE_HEIGHT);
    }

    int gridWidth() {
        return GRID * cell + (GRID - 1) * CELL_GAP;
    }

    /** Lines of the empty-list prompt that fit in the list area; the prompt wraps to {@link #LIST_WIDTH} and is cut with "…". */
    int emptyLines() {
        return Math.max(1, (rows * ROW - 2) / HINT_LINE);
    }

    int hintBottom() {
        return hintLines == 0 ? hintY : hintY + hintLines * HINT_LINE;
    }
}
