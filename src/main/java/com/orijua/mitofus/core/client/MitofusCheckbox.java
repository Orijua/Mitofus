package com.orijua.mitofus.core.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.function.BooleanSupplier;

/** A {@link UiStyle#checkbox} with its text that the mouse and the keyboard can tick. The owner keeps the state. */
public final class MitofusCheckbox extends AbstractButton {
    public static final int HEIGHT = 12;
    private static final int TEXT_X = 12;
    private static final int HOVER = 0x28FFFFFF;

    private final BooleanSupplier checked;
    private final Runnable toggle;

    public MitofusCheckbox(int x, int y, int width, Component text, BooleanSupplier checked, Runnable toggle) {
        super(x, y, width, HEIGHT, text);
        this.checked = checked;
        this.toggle = toggle;
    }

    @Override
    public void onPress() {
        toggle.run();
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        if (isHoveredOrFocused()) {
            graphics.fill(getX(), getY(), getRight(), getBottom(), HOVER);
        }
        UiStyle.checkbox(graphics, getX() + 1, getY() + 1, checked.getAsBoolean());
        var font = Minecraft.getInstance().font;
        graphics.drawString(font, UiStyle.ellipsize(font, getMessage(), getWidth() - TEXT_X), getX() + TEXT_X, getY() + 2, UiStyle.TEXT);
    }

    @Override
    protected MutableComponent createNarrationMessage() {
        return CommonComponents.optionStatus(getMessage(), checked.getAsBoolean());
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
