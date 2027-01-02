package com.orijua.mitofus.feature.skill.client;

import java.util.Optional;

/**
 * Where a cue goes inside a skill slot: the bottom right corner, like the count of a stack, under the key label that
 * combat mode puts in the top left one. {@code x} and {@code y} are the top left pixel of the cue without its outline.
 */
record SlotCuePlace(int x, int y) {
    static final int SLOT = 20;
    /** Digits are this tall. */
    static final int TEXT_HEIGHT = 7;
    /** One dark pixel around the cue. */
    static final int OUTLINE = 1;
    /** First row of the slot that is free below a key label inside it (2 px margin, 7 px digit, 1 px shadow). */
    static final int KEY_LABEL_BOTTOM = 10;

    /**
     * Empty when the cue and its outline would leave the slot, touch the key label or fall off the screen; the slot then
     * looks as it does without cues.
     */
    static Optional<SlotCuePlace> place(int guiWidth, int slotLeft, int slotTop, int width, int height) {
        int x = slotLeft + SLOT - OUTLINE - width;
        int y = slotTop + SLOT - OUTLINE - height;
        boolean inSlot = x - OUTLINE >= slotLeft && y - OUTLINE >= slotTop + KEY_LABEL_BOTTOM;
        boolean onScreen = x - OUTLINE >= 0 && y - OUTLINE >= 0 && slotLeft + SLOT <= guiWidth;
        return inSlot && onScreen ? Optional.of(new SlotCuePlace(x, y)) : Optional.empty();
    }
}
