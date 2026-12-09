package com.orijua.mitofus.feature.progression.client;

/**
 * Where the pieces of the Status view sit, in pixels from the top left of the view. Kept apart so it can be tested.
 * <p>
 * On a wide body the equipment (model and slots) and the resources sit side by side, the points line under them and
 * the attributes in two columns when each has room. On a narrow one everything stacks in one column and the body scrolls.
 */
final class StatusLayout {
    /** Content width from which the resources sit beside the equipment. */
    static final int WIDE = 300;
    static final int GAP = 6;
    /** Narrowest attribute column; below it the attributes use one column so their names are not cut. */
    static final int MIN_COLUMN = 200;
    static final int BOX_HEIGHT = 96;
    static final int EQUIPMENT_WIDTH = 150;
    static final int SLOT = 18;
    static final int SLOT_STEP = 20;
    static final int SLOT_TOP = 8;
    static final int SLOT_INSET = 4;
    /** Lines inside the resources box: the level, then XP, health and mana, each a text line over a thin bar. */
    static final int LEVEL_Y = 6;
    static final int RESOURCE_Y = 20;
    static final int RESOURCE_STEP = 20;
    static final int BAR_OFFSET = 11;
    static final int BAR_HEIGHT = 3;
    static final int POINTS_HEIGHT = 18;
    static final int STAT_ROW = 18;
    /** Room a stat row keeps on its right for the value, the bonus and the − and + buttons. */
    static final int VALUE_FROM_RIGHT = 100;
    static final int BONUS_FROM_RIGHT = 61;
    static final int MINUS_FROM_RIGHT = 36;
    static final int PLUS_FROM_RIGHT = 18;

    private StatusLayout() {
    }

    static boolean wide(int width) {
        return width >= WIDE;
    }

    static int equipmentWidth(int width) {
        return wide(width) ? EQUIPMENT_WIDTH : width;
    }

    static int resourcesX(int width) {
        return wide(width) ? EQUIPMENT_WIDTH + GAP : 0;
    }

    static int resourcesY(int width) {
        return wide(width) ? 0 : BOX_HEIGHT + GAP;
    }

    static int resourcesWidth(int width) {
        return width - resourcesX(width);
    }

    static int pointsY(int width) {
        return resourcesY(width) + BOX_HEIGHT + 4;
    }

    static int statsTop(int width) {
        return pointsY(width) + POINTS_HEIGHT + 2;
    }

    static int columns(int width) {
        return (width - GAP) / 2 >= MIN_COLUMN ? 2 : 1;
    }

    static int rows(int width, int count) {
        return (count + columns(width) - 1) / columns(width);
    }

    static int columnWidth(int width) {
        return columns(width) == 2 ? (width - GAP) / 2 : width;
    }

    /** Left of the column that holds stat {@code index}; the first column fills first. */
    static int statX(int width, int count, int index) {
        return (index / rows(width, count)) * (columnWidth(width) + GAP);
    }

    /** Top of the text line of stat {@code index}. */
    static int statY(int width, int count, int index) {
        return statsTop(width) + 4 + (index % rows(width, count)) * STAT_ROW;
    }

    /** Height of the whole view; a taller one than the body scrolls. */
    static int contentHeight(int width, int count) {
        return statsTop(width) + rows(width, count) * STAT_ROW + 2;
    }
}
