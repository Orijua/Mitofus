package com.orijua.mitofus.core.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/**
 * One page of the Mitofus window. A tab adds its widgets in {@link #init} and draws its text in
 * {@link #render}; data is always read fresh from the local player, which the server keeps synced.
 */
public abstract class MitofusTab {
    private final Component title;
    protected int left;
    protected int top;
    protected int width;
    protected int height;

    protected MitofusTab(Component title) {
        this.title = title;
    }

    public Component title() {
        return title;
    }

    public final void init(int left, int top, int width, int height, Consumer<AbstractWidget> addWidget) {
        this.left = left;
        this.top = top;
        this.width = width;
        this.height = height;
        addWidgets(addWidget);
    }

    protected void addWidgets(Consumer<AbstractWidget> addWidget) {
    }

    /** Width of the Mitofus window while this tab is open. */
    public int panelWidth() {
        return MitofusScreen.PANEL_WIDTH;
    }

    /**
     * Height of this view's content for a body of {@code width} x {@code visible} pixels. A taller content scrolls as a
     * whole inside the journal (its widgets move and are clipped to the body); views with their own lists keep
     * {@code visible}.
     */
    public int contentHeight(int width, int visible) {
        return visible;
    }

    public void tick() {
    }

    /** Mouse wheel over the window. Return true if the tab scrolled, so its widgets are rebuilt. */
    public boolean mouseScrolled(double wheel) {
        return false;
    }

    /** Left click on the window that no widget took. Return true if the tab changed, so its widgets are rebuilt. */
    public boolean mouseClicked(double mouseX, double mouseY) {
        return false;
    }

    /** Left button held and the mouse moved by ({@code dx}, {@code dy}); after a click that no widget took. */
    public void mouseDragged(double mouseX, double mouseY, double dx, double dy) {
    }

    /** Left button released. Return true if the tab changed, so its widgets are rebuilt. */
    public boolean mouseReleased(double mouseX, double mouseY) {
        return false;
    }

    /** A key pressed in the window that no widget took. Return true if the tab used it (its widgets are then rebuilt). */
    public boolean keyPressed(int keyCode, int modifiers) {
        return false;
    }

    /** Return true when the data behind the widgets changed (e.g. a class was chosen) so the window rebuilds them. */
    public boolean needsRebuild() {
        return false;
    }

    public abstract void render(GuiGraphics graphics, int mouseX, int mouseY);

    protected static LocalPlayer player() {
        return Minecraft.getInstance().player;
    }

    protected static Font font() {
        return Minecraft.getInstance().font;
    }
}
