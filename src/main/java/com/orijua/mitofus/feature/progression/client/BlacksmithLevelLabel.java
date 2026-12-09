package com.orijua.mitofus.feature.progression.client;

import com.orijua.mitofus.core.client.UiStyle;
import com.orijua.mitofus.feature.progression.BlacksmithLevel;
import com.orijua.mitofus.feature.progression.ProgressionService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * The blacksmith level on the inventory row of the forge and the smelter, right-aligned, with its breakdown as a tooltip.
 * One per screen: it remembers where it was drawn so the tooltip follows it.
 */
public final class BlacksmithLevelLabel {
    private int left = Integer.MIN_VALUE;
    private int top;
    private int right;

    /** Draws it in label coordinates (relative to {@code originX}, {@code originY}, the screen's top-left corner). */
    public void draw(GuiGraphics graphics, Font font, int rightX, int y, int originX, int originY) {
        Component line = level().line();
        int width = font.width(line);
        graphics.drawString(font, line, rightX - width, y, UiStyle.MUTED);
        left = originX + rightX - width;
        right = originX + rightX;
        top = originY + y;
    }

    /** Its tooltip when the pointer is over it. */
    public void renderTooltip(GuiGraphics graphics, Font font, int mouseX, int mouseY) {
        if (left != Integer.MIN_VALUE && mouseX >= left && mouseX < right && mouseY >= top - 1 && mouseY < top + 9) {
            graphics.renderComponentTooltip(font, level().tooltip(), mouseX, mouseY);
        }
    }

    private static BlacksmithLevel level() {
        return ProgressionService.blacksmith(Minecraft.getInstance().player);
    }
}
