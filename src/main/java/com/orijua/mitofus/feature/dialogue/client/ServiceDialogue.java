package com.orijua.mitofus.feature.dialogue.client;

import com.orijua.mitofus.core.client.UiStyle;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;
import java.util.Optional;

/**
 * The NPC's line at the top of a service window (the storekeeper's and the coachman's, #457): a few wrapped lines under the
 * title and a small gap before the service text, or nothing when the NPC has no dialogue data. Client only.
 */
public final class ServiceDialogue {
    /** Like the quest window, a line never pushes the actions far down. */
    private static final int MAX_LINES = 3;
    private static final int GAP = 6;

    private ServiceDialogue() {
    }

    public static List<FormattedCharSequence> lines(Font font, Optional<Component> line, int width) {
        return line.map(text -> font.split(text, width))
                .map(lines -> lines.subList(0, Math.min(lines.size(), MAX_LINES)))
                .orElse(List.of());
    }

    public static int height(List<FormattedCharSequence> dialogue) {
        return dialogue.isEmpty() ? 0 : dialogue.size() * UiStyle.LINE + GAP;
    }

    /** Draws the lines centered from {@code y} and returns where the service text starts. */
    public static int render(GuiGraphics graphics, Font font, List<FormattedCharSequence> dialogue, int centerX, int y) {
        for (FormattedCharSequence line : dialogue) {
            graphics.drawCenteredString(font, line, centerX, y, UiStyle.TEXT);
            y += UiStyle.LINE;
        }
        return dialogue.isEmpty() ? y : y + GAP;
    }
}
