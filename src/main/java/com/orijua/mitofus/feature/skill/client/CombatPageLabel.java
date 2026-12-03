package com.orijua.mitofus.feature.skill.client;

/**
 * Where the combat-mode page label goes: right of the nine-slot row and vertically centred on it, a spot the hidden
 * hotbar leaves free. Above the row it would sit on the vanilla XP bar, level number, hearts and food. When the full
 * label does not fit before the screen edge, the short form ({@code 2/2}) is used.
 */
record CombatPageLabel(int x, int y, boolean compact) {
    static final int SLOT = 20;
    static final int GAP = 6;
    static final int MARGIN = 2;
    static final int FONT_HEIGHT = 8;

    /** {@code rowTop}/{@code rowRight}: the combat row's top and right edge; {@code fullWidth}: the full label's width. */
    static CombatPageLabel place(int guiWidth, int rowTop, int rowRight, int fullWidth) {
        int x = rowRight + GAP;
        return new CombatPageLabel(x, rowTop + (SLOT - FONT_HEIGHT) / 2, x + fullWidth > guiWidth - MARGIN);
    }
}
