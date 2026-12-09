package com.orijua.mitofus.core.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.util.Mth;

/**
 * A button drawn as a small Mitofus window instead of vanilla's grey one.
 * Use it with {@code Button.builder(...).build(MitofusButton::new)}; for another palette,
 * {@code build(builder -> new MitofusButton(builder, palette))}.
 */
public final class MitofusButton extends Button {
    private static final int HOVER = 0x40FFFFFF;
    private static final int SELECTED_EDGE = 0xFFDFBD80;

    private final UiStyle.Palette palette;
    /** The tab now shown: drawn lit with a gold edge, not greyed, though a click on it does nothing. */
    private boolean selected;

    public MitofusButton(Builder builder) {
        this(builder, UiStyle.MITOFUS);
    }

    public MitofusButton(Builder builder, UiStyle.Palette palette) {
        super(builder);
        this.palette = palette;
    }

    /** Marks this button as the tab now shown; it also stops reacting to clicks. */
    public MitofusButton select() {
        selected = true;
        active = false;
        return this;
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (selected) {
            UiStyle.frame(graphics, getX(), getY(), getWidth(), getHeight(), alpha, palette);
            int gold = UiStyle.withAlpha(SELECTED_EDGE, alpha);
            graphics.renderOutline(getX(), getY(), getWidth(), getHeight(), gold);
            graphics.fill(getX() + 1, getBottom() - 2, getRight() - 1, getBottom() - 1, gold);
            renderString(graphics, Minecraft.getInstance().font, UiStyle.HEADING | Mth.ceil(alpha * 255.0f) << 24);
            return;
        }
        UiStyle.frame(graphics, getX(), getY(), getWidth(), getHeight(), active ? alpha : alpha * 0.55f, palette);
        if (active && isHoveredOrFocused()) {
            graphics.fill(getX() + 1, getY() + 1, getRight() - 1, getBottom() - 1, UiStyle.withAlpha(HOVER, alpha));
        }
        int color = active ? UiStyle.TEXT : UiStyle.MUTED;
        renderString(graphics, Minecraft.getInstance().font, color | Mth.ceil(alpha * 255.0f) << 24);
    }
}
