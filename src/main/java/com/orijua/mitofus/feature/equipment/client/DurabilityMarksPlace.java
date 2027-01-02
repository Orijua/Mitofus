package com.orijua.mitofus.feature.equipment.client;

import net.minecraft.client.gui.navigation.ScreenRectangle;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Where the durability marks go: the bottom left corner, under the chat and left of the off hand slot, or the bottom right
 * one when the quest panel was dragged there. {@code x} and {@code y} are the top left pixel.
 */
record DurabilityMarksPlace(int x, int y) {
    static final int CELL = 11;
    static final int GAP = 1;
    static final int COLUMNS = 3;
    static final int WIDTH = COLUMNS * (CELL + GAP) - GAP;
    static final int HEIGHT = 2 * (CELL + GAP) - GAP;
    static final int MARGIN = 2;
    /** From the middle of the screen to the far side of the off hand slot; the sword of combat mode is nearer. */
    static final int LEFT_TAKEN = 120;
    /** From the middle of the screen to the end of the weapon skill slot; the page of combat mode is nearer. */
    static final int RIGHT_TAKEN = 191;

    /** Empty when neither corner has room, as in a very small window. {@code quests}: the quest panel, null if hidden. */
    static Optional<DurabilityMarksPlace> place(int guiWidth, int guiHeight, @Nullable ScreenRectangle quests) {
        int middle = guiWidth / 2;
        int top = guiHeight - MARGIN - HEIGHT;
        int right = guiWidth - MARGIN - WIDTH;
        if (MARGIN + WIDTH < middle - LEFT_TAKEN && isFree(MARGIN, top, quests)) {
            return Optional.of(new DurabilityMarksPlace(MARGIN, top));
        }
        if (right > middle + RIGHT_TAKEN && isFree(right, top, quests)) {
            return Optional.of(new DurabilityMarksPlace(right, top));
        }
        return Optional.empty();
    }

    private static boolean isFree(int x, int y, @Nullable ScreenRectangle quests) {
        return quests == null || new ScreenRectangle(x, y, WIDTH, HEIGHT).intersection(quests) == null;
    }
}
