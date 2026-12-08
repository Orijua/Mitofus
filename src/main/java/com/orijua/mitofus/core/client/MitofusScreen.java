package com.orijua.mitofus.core.client;

import com.orijua.mitofus.feature.progression.client.StatusTab;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.function.Supplier;

/** The Mitofus window (key K): a panel with one button per tab on top and the active tab below. */
public class MitofusScreen extends Screen implements MitofusStyledScreen {
    /** Width of the window unless the open tab asks for more ({@link MitofusTab#panelWidth}). */
    public static final int PANEL_WIDTH = 320;
    /** Height of the window unless the screen is smaller ({@link PanelFit}). */
    private static final int WANTED_HEIGHT = 210;
    private static final int TAB_BAR_HEIGHT = 26;
    /** Room around a tab title inside its button. */
    private static final int TAB_PADDING = 14;
    private int lastTab;
    private static final int[][] GROUPS = {{0, 4}, {1, 3, 2}, {5}, {7, 8, 6}};
    private static final String[] GROUP_NAMES = {"character", "power", "quests", "economy"};
    private static final net.minecraft.world.item.Item[] ICONS = {
            net.minecraft.world.item.Items.ARMOR_STAND, net.minecraft.world.item.Items.IRON_SWORD,
            net.minecraft.world.item.Items.PAPER, net.minecraft.world.item.Items.GOLD_INGOT};
    private final java.util.List<net.minecraft.client.gui.components.AbstractWidget> statusWidgets = new java.util.ArrayList<>();
    private int scroll;
    private int maxScroll;

    private int group() {
        for (int i = 0; i < GROUPS.length; i++)
            for (int view : GROUPS[i]) if (view == lastTab) return i;
        throw new IllegalStateException("Unknown journal view");
    }

    private int bodyTop() { return top + 44; }
    private int bodyBottom() { return top + panelHeight - 4; }
    private boolean inBody(double x, double y) {
        return x >= left + 32 && x < left + panelWidth - 4 && y >= bodyTop() && y < bodyBottom();
    }

    private void scrollTo(int value) {
        int next = Math.clamp(value, 0, maxScroll);
        int delta = scroll - next;
        current().top += delta;
        for (var widget : statusWidgets) widget.setY(widget.getY() + delta);
        scroll = next;
    }

    @Override
    public void setFocused(net.minecraft.client.gui.components.events.GuiEventListener focus) {
        super.setFocused(focus);
        if (focus instanceof net.minecraft.client.gui.components.AbstractWidget w && statusWidgets.contains(w)) {
            if (w.getY() < bodyTop()) scrollTo(scroll + w.getY() - bodyTop());
            else if (w.getBottom() > bodyBottom()) scrollTo(scroll + w.getBottom() - bodyBottom());
        }
    }

    private final List<MitofusTab> tabs;
    private int left;
    private int top;
    private int panelWidth;
    private int panelHeight;

    public MitofusScreen(List<Supplier<MitofusTab>> tabFactories) {
        super(Component.translatable("screen.mitofus.status"));
        this.tabs = tabFactories.stream().map(Supplier::get).toList();
        lastTab = Math.min(lastTab, tabs.size() - 1);
    }

    /** Opens on the first tab of the given type, e.g. the Quests tab when talking to an NPC. */
    public MitofusScreen showing(Class<? extends MitofusTab> type) {
        for (int i = 0; i < tabs.size(); i++) {
            if (type.isInstance(tabs.get(i))) {
                lastTab = i;
            }
        }
        return this;
    }

    private MitofusTab current() {
        return tabs.get(lastTab);
    }

    @Override
    protected void init() {
        statusWidgets.clear();
        PanelFit.Size size = PanelFit.fit(Math.max(448, current().panelWidth() + 38), 248, width, height);
        panelWidth = size.width();
        panelHeight = size.height();
        left = (width - panelWidth) / 2;
        top = (height - panelHeight) / 2;
        int group = group();
        for (int i = 0; i < GROUPS.length; i++) {
            int destination = GROUPS[i][0];
            Component name = Component.translatable("journal.mitofus." + GROUP_NAMES[i]);
            Button button = Button.builder(Component.empty(), b -> select(destination))
                    .createNarration(unused -> name.copy())
                    .bounds(left + 4, top + 24 + i * 24, 23, 23)
                    .tooltip(Tooltip.create(name)).build(MitofusButton::new);
            button.active = group != i;
            addRenderableWidget(button);
        }
        addRenderableWidget(Button.builder(Component.literal("×"), b -> onClose())
                .bounds(left + panelWidth - 22, top + 3, 18, 17)
                .tooltip(Tooltip.create(Component.translatable("journal.mitofus.close"))).build(MitofusButton::new));
        int x = left + 32;
        if (GROUPS[group].length > 1) {
            for (int index : GROUPS[group]) {
                Component label = tabs.get(index).title();
                int w = font.width(label) + 10;
                Button button = Button.builder(label, b -> select(index)).bounds(x, top + 23, w, 17)
                        .build(MitofusButton::new);
                button.active = index != lastTab;
                addRenderableWidget(button);
                x += w + 2;
            }
        }
        int visible = bodyBottom() - bodyTop();
        boolean status = current() instanceof StatusTab;
        int contentHeight = status ? Math.max(188, visible) : visible;
        maxScroll = contentHeight - visible;
        scroll = Math.min(scroll, maxScroll);
        current().init(left + 33, bodyTop() - scroll, panelWidth - 40, contentHeight, widget -> {
            if (status) {
                statusWidgets.add(widget);
                addWidget(widget);
            } else addRenderableWidget(widget);
        });
    }
    private void select(int index) {
        scroll = 0;
        lastTab = index;
        rebuildWidgets();
    }

    @Override
    public void tick() {
        if (current().needsRebuild()) {
            rebuildWidgets();
        }
        current().tick();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (!inBody(mouseX, mouseY)) return false;
        if (maxScroll > 0 && scrollY != 0) {
            scrollTo(scroll + (scrollY > 0 ? -18 : 18));
            return true;
        }
        if (current().mouseScrolled(scrollY)) {
            rebuildWidgets();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /** Ctrl+Tab goes to the next tab and Ctrl+Shift+Tab to the previous; any other key goes to the open tab. */
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_TAB && hasControlDown()) {
            select(Math.floorMod(lastTab + (hasShiftDown() ? -1 : 1), tabs.size()));
            return true;
        }
        // Enter belongs to the focused button, if any; the arrows and pages go to the tab before vanilla moves the focus with them.
        boolean enter = keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER;
        if (!enter && current().keyPressed(keyCode, modifiers)) {
            rebuildWidgets();
            return true;
        }
        if (super.keyPressed(keyCode, scanCode, modifiers)) {
            return true;
        }
        if (enter && current().keyPressed(keyCode, modifiers)) {
            rebuildWidgets();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!statusWidgets.isEmpty() && !inBody(mouseX, mouseY)) {
            for (var child : children()) {
                if (!statusWidgets.contains(child) && child.mouseClicked(mouseX, mouseY, button)) return true;
            }
            return false;
        }
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button == 0 && current().mouseClicked(mouseX, mouseY)) {
            rebuildWidgets();
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button == 0) {
            current().mouseDragged(mouseX, mouseY, dragX, dragY);
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        boolean changed = button == 0 && current().mouseReleased(mouseX, mouseY);
        if (changed) {
            rebuildWidgets();
        }
        return super.mouseReleased(mouseX, mouseY, button) || changed;
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fill(0, 0, width, height, 0xff141210);
        graphics.fill(left, top, left + panelWidth, top + panelHeight, 0xff866842);
        graphics.fill(left+1, top+1, left+panelWidth-1, top+panelHeight-1, 0xff241e18);
        graphics.drawString(font, Component.translatable("journal.mitofus." + GROUP_NAMES[group()]), left+6, top+8, 0xffdfbd80);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        for (int i = 0; i < ICONS.length; i++) {
            graphics.renderItem(ICONS[i].getDefaultInstance(), left + 7, top + 27 + i * 24);
        }
        int mark = top + 24 + group() * 24;
        graphics.fill(left+3, mark, left+5, mark+23, 0xffdfbd80);
        if (current() instanceof StatusTab) {
            graphics.enableScissor(left+32, bodyTop(), left+panelWidth-3, bodyBottom());
            for (var w : statusWidgets) w.render(graphics, mouseX, inBody(mouseX, mouseY) ? mouseY : -1000, partialTick);
            current().render(graphics, mouseX, inBody(mouseX, mouseY) ? mouseY : -1000);
            graphics.disableScissor();
            if (maxScroll > 0) {
                int h = bodyBottom() - bodyTop();
                int thumb = h*h/(h+maxScroll);
                int y = bodyTop() + scroll*(h-thumb)/maxScroll;
                graphics.fill(left+panelWidth-4,y,left+panelWidth-2,y+thumb,0xffdfbd80);
            }
        } else current().render(graphics, mouseX, mouseY);
    }

    @Override
    public void onClose() {
        for (MitofusTab tab : tabs) {
            if (tab instanceof StatusTab status && status.hasPendingAllocation()) {
                minecraft.setScreen(new MitofusConfirmScreen(this,
                        Component.translatable("screen.mitofus.discard_allocation"),
                        Component.translatable("screen.mitofus.discard_allocation_detail"), status::discardAllocation) {
                    @Override
                    public void onClose() {
                        minecraft.setScreen(status.hasPendingAllocation() ? MitofusScreen.this : null);
                    }
                });
                return;
            }
        }
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
