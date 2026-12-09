package com.orijua.mitofus.core.client;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.economy.client.WalletRow;
import com.orijua.mitofus.feature.progression.client.StatusTab;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * The character journal (key K): four group icons on the left, the group's name and its view tabs on top, the open
 * view in the body and a bottom bar with the wallet (on Status) and the close button. Where everything sits is in
 * {@link JournalLayout}.
 */
public class MitofusScreen extends Screen implements MitofusStyledScreen {
    /** Width a view's content wanted in the old window; the journal adds its icon column ({@link MitofusTab#panelWidth}). */
    public static final int PANEL_WIDTH = 320;
    /** Room the old window kept around its content, replaced by the journal's own margins. */
    private static final int OLD_MARGINS = 16;
    private static final int SCROLL_STEP = 18;
    private static final int FRAME = 0xff80643e;
    private static final int SURFACE = 0xff141210;
    private static final int PANEL = 0xff241e18;
    private static final int GOLD = 0xffdfbd80;
    /** Placeholder icons until the journal's own art is drawn. */
    /** The group icons (16 x 16 GUI sprites, #353): bust, crossed swords, sealed scroll and coin stack. */
    private static final ResourceLocation[] ICONS = {sprite("character"), sprite("power"), sprite("quests"), sprite("economy")};

    private final List<MitofusTab> tabs;
    /** Widgets of a view taller than the body: they move with the scroll and are drawn clipped to the body. */
    private final List<AbstractWidget> bodyWidgets = new ArrayList<>();
    private int view;
    private int scroll;
    private int maxScroll;
    private JournalLayout.Geometry geometry = new JournalLayout.Geometry(0, 0, 0, 0);

    public MitofusScreen(List<Supplier<MitofusTab>> tabFactories) {
        super(Component.translatable("screen.mitofus.status"));
        this.tabs = tabFactories.stream().map(Supplier::get).toList();
        if (tabs.size() != JournalLayout.VIEW_COUNT) {
            throw new IllegalStateException("The journal groups expect " + JournalLayout.VIEW_COUNT + " views, got " + tabs.size());
        }
    }

    /** Opens on the first view of the given type, e.g. Quests when talking to an NPC. K always opens on Status. */
    public MitofusScreen showing(Class<? extends MitofusTab> type) {
        for (int i = tabs.size() - 1; i >= 0; i--) {
            if (type.isInstance(tabs.get(i))) {
                view = i;
            }
        }
        return this;
    }

    private MitofusTab current() {
        return tabs.get(view);
    }

    private static ResourceLocation sprite(String name) {
        return ResourceLocation.fromNamespaceAndPath(Mitofus.MODID, "journal/" + name);
    }

    private int group() {
        return JournalLayout.groupOf(view);
    }

    @Override
    protected void init() {
        bodyWidgets.clear();
        geometry = JournalLayout.fit(current().panelWidth() - OLD_MARGINS + JournalLayout.RAIL_WIDTH + 8, width, height);
        JournalLayout.Geometry g = geometry;
        int group = group();
        for (int i = 0; i < JournalLayout.GROUP_NAMES.length; i++) {
            int destination = JournalLayout.firstView(i);
            Component name = groupNeedsAttention(i)
                    ? Component.translatable("journal.mitofus.attention", groupName(i)) : groupName(i);
            MitofusButton button = (MitofusButton) Button.builder(Component.empty(), b -> select(destination))
                    .createNarration(unused -> name.copy())
                    .bounds(g.left() + 4, g.iconY(i), JournalLayout.ICON_SIZE, JournalLayout.ICON_SIZE)
                    .tooltip(Tooltip.create(name)).build(MitofusButton::new);
            if (group == i) {
                button.select();
            }
            addRenderableWidget(button);
        }
        addRenderableWidget(Button.builder(Component.literal("×"), b -> onClose())
                .bounds(g.right() - JournalLayout.CLOSE_SIZE - 4, g.top() + 3, JournalLayout.CLOSE_SIZE, 17)
                .tooltip(Tooltip.create(Component.translatable("journal.mitofus.close"))).build(MitofusButton::new));
        Component close = Component.translatable("journal.mitofus.close");
        int closeWidth = font.width(close) + 12;
        addRenderableWidget(Button.builder(close, b -> onClose())
                .bounds(g.right() - closeWidth - 4, g.barTop() + 2, closeWidth, 16).build(MitofusButton::new));
        addViewTabs(group);

        int visible = g.bodyBottom() - g.bodyTop();
        int contentHeight = Math.max(visible, current().contentHeight(g.contentWidth(), visible));
        maxScroll = contentHeight - visible;
        scroll = Math.clamp(scroll, 0, maxScroll);
        boolean clipped = maxScroll > 0;
        current().init(g.contentLeft(), g.bodyTop() - scroll, g.contentWidth(), clipped ? contentHeight : visible, widget -> {
            if (clipped) {
                bodyWidgets.add(widget);
                addWidget(widget);
            } else {
                addRenderableWidget(widget);
            }
        });
    }

    /** The group's name, then a text tab per view; a group with a single view (Quests) shows only its name. */
    private void addViewTabs(int group) {
        JournalLayout.Geometry g = geometry;
        Component heading = groupName(group);
        int x = g.contentLeft() + font.width(heading) + 10;
        int count = JournalLayout.viewsIn(group);
        if (count < 2) {
            return;
        }
        int first = JournalLayout.firstView(group);
        int[] natural = new int[count];
        for (int i = 0; i < count; i++) {
            natural[i] = font.width(tabs.get(first + i).title()) + JournalLayout.TAB_PADDING;
        }
        int closeLeft = g.right() - JournalLayout.CLOSE_SIZE - 8;
        int[] widths = JournalLayout.tabWidths(natural, closeLeft - x);
        for (int i = 0; i < count; i++) {
            int index = first + i;
            Component title = tabs.get(index).title();
            MitofusButton button = (MitofusButton) Button.builder(UiStyle.ellipsize(font, title, widths[i] - 4), b -> select(index))
                    .bounds(x, g.top() + JournalLayout.TABS_Y, widths[i], JournalLayout.TAB_HEIGHT)
                    .tooltip(widths[i] < natural[i] ? Tooltip.create(title) : null)
                    .build(MitofusButton::new);
            if (index == view) {
                button.select();
            }
            addRenderableWidget(button);
            x += widths[i] + JournalLayout.TAB_GAP;
        }
    }

    private boolean groupNeedsAttention(int group) {
        int first = JournalLayout.firstView(group);
        for (int i = first; i < first + JournalLayout.viewsIn(group); i++) {
            if (tabs.get(i).needsAttention()) {
                return true;
            }
        }
        return false;
    }

    private static Component groupName(int group) {
        return Component.translatable("journal.mitofus." + JournalLayout.GROUP_NAMES[group]);
    }

    private void select(int index) {
        scroll = 0;
        view = index;
        rebuildWidgets();
    }

    /** Moves the scrolling body by {@code next - scroll}: the view's text and its widgets together. */
    private void scrollTo(int next) {
        next = Math.clamp(next, 0, maxScroll);
        int delta = scroll - next;
        current().top += delta;
        for (AbstractWidget widget : bodyWidgets) {
            widget.setY(widget.getY() + delta);
        }
        scroll = next;
    }

    /** A widget focused with the keyboard is scrolled into sight. */
    @Override
    public void setFocused(GuiEventListener focus) {
        super.setFocused(focus);
        if (focus instanceof AbstractWidget widget && bodyWidgets.contains(widget)) {
            scrollTo(JournalLayout.scrollToShow(scroll, widget.getY() + scroll, widget.getBottom() + scroll,
                    geometry.bodyTop(), geometry.bodyBottom(), maxScroll));
        }
    }

    @Override
    public void tick() {
        if (current().needsRebuild()) {
            rebuildWidgets();
        }
        current().tick();
    }

    /**
     * One wheel turn moves one thing: a list of the view under the pointer, else the scrolling body when the view is
     * taller, else the view's own list.
     */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (maxScroll > 0) {
            if (current().scrollsAt(mouseX, mouseY) && current().mouseScrolled(scrollY)) {
                rebuildWidgets();
                return true;
            }
            if (geometry.inBody(mouseX, mouseY) && scrollY != 0) {
                scrollTo(scroll + (scrollY > 0 ? -SCROLL_STEP : SCROLL_STEP));
                return true;
            }
            return false;
        }
        if (current().mouseScrolled(scrollY)) {
            rebuildWidgets();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    /** Ctrl+Tab goes to the next view and Ctrl+Shift+Tab to the previous; any other key goes to the open view. */
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_TAB && hasControlDown()) {
            // Buttons click when pressed; moving by keyboard turns a quiet page instead. Never on a rebuild or resize.
            minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0f));
            select(JournalLayout.step(view, hasShiftDown() ? -1 : 1));
            return true;
        }
        // Enter belongs to the focused button, if any; the arrows and pages go to the view before vanilla moves the focus with them.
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
        // Body widgets scrolled out of sight are hidden: a click outside the body only reaches the frame's buttons.
        if (!bodyWidgets.isEmpty() && !geometry.inBody(mouseX, mouseY)) {
            for (GuiEventListener child : children()) {
                if (!bodyWidgets.contains(child) && child.mouseClicked(mouseX, mouseY, button)) {
                    setFocused(child);
                    return true;
                }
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

    /** An opaque dark surface (no world behind) and the journal's bronze frame, title and group heading. */
    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        JournalLayout.Geometry g = geometry;
        graphics.fill(0, 0, width, height, SURFACE);
        graphics.fill(g.left(), g.top(), g.right(), g.bottom(), FRAME);
        graphics.fill(g.left() + 1, g.top() + 1, g.right() - 1, g.bottom() - 1, PANEL);
        graphics.fill(g.left() + 3, g.top() + JournalLayout.RAIL_TOP - 2, g.left() + JournalLayout.RAIL_WIDTH - 2,
                g.barTop() - 2, SURFACE);
        graphics.fill(g.left() + 4, g.barTop(), g.right() - 4, g.barTop() + 1, FRAME);
        graphics.drawCenteredString(font, Component.translatable("journal.mitofus.title"), (g.left() + g.right()) / 2,
                g.top() + JournalLayout.TITLE_Y, GOLD);
        graphics.drawString(font, groupName(group()), g.contentLeft(), g.top() + JournalLayout.TABS_Y + 5, GOLD);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        JournalLayout.Geometry g = geometry;
        for (int i = 0; i < ICONS.length; i++) {
            graphics.blitSprite(ICONS[i], g.left() + 7, g.iconY(i) + 3, 16, 16);
        }
        int mark = g.iconY(group());
        graphics.fill(g.left() + 1, mark, g.left() + 3, mark + JournalLayout.ICON_SIZE, GOLD);
        for (int i = 0; i < ICONS.length; i++) {
            if (groupNeedsAttention(i)) {
                // A small diamond in the icon's corner: a shape, not only a colour.
                int x = g.left() + 4 + JournalLayout.ICON_SIZE - 5;
                int y = g.iconY(i) + 4;
                graphics.pose().pushPose();
                graphics.pose().translate(0, 0, 200);
                graphics.fill(x - 1, y - 3, x + 2, y + 4, SURFACE);
                graphics.fill(x - 3, y - 1, x + 4, y + 2, SURFACE);
                graphics.fill(x, y - 2, x + 1, y + 3, GOLD);
                graphics.fill(x - 2, y, x + 3, y + 1, GOLD);
                graphics.pose().popPose();
            }
        }
        {
            // The wallet always in the same place, on every view.
            Component walletTip = WalletRow.render(graphics, font, minecraft.player, g.contentLeft(), g.barTop() + 7,
                    g.contentWidth() / 2, mouseX, mouseY);
            if (walletTip != null) {
                setTooltipForNextRenderPass(font.split(walletTip, 200));
            }
        }
        if (maxScroll == 0) {
            current().render(graphics, mouseX, mouseY);
            return;
        }
        // Outside the body the pointer is off the view, so hidden widgets and text show no hover.
        int bodyMouseY = g.inBody(mouseX, mouseY) ? mouseY : -1000;
        graphics.enableScissor(g.contentLeft() - 1, g.bodyTop(), g.right() - 3, g.bodyBottom());
        for (AbstractWidget widget : bodyWidgets) {
            widget.render(graphics, mouseX, bodyMouseY, partialTick);
        }
        current().render(graphics, mouseX, bodyMouseY);
        graphics.disableScissor();
        int h = g.bodyBottom() - g.bodyTop();
        int thumb = Math.max(8, h * h / (h + maxScroll));
        int y = g.bodyTop() + scroll * (h - thumb) / maxScroll;
        graphics.fill(g.right() - 4, y, g.right() - 2, y + thumb, GOLD);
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
