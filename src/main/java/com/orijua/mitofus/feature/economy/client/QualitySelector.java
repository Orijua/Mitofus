package com.orijua.mitofus.feature.economy.client;

import com.orijua.mitofus.core.client.MitofusButton;
import com.orijua.mitofus.core.client.MitofusCheckbox;
import com.orijua.mitofus.core.client.UiStyle;
import com.orijua.mitofus.feature.economy.SaleSelection;
import com.orijua.mitofus.feature.economy.SaleSelection.Protection;
import com.orijua.mitofus.feature.equipment.ItemRating;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.EnumSet;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * The "Select by quality" part of the Trade tab: the highest rating to mark, a box per protection and the Select button.
 * It remembers whether the marked list was prepared with it, because such a list is never sold without a confirmation.
 * Nothing here is saved: a new window, another view or a sent order starts again from Common with no box ticked.
 */
final class QualitySelector {
    static final int ROW = 20;
    private static final int BUTTON_HEIGHT = 18;
    private static final int ARROW = 16;
    private static final int GAP = 4;
    private static final int TOGGLE_PADDING = 12;
    /** The sale button keeps at least this width; with less, the toggle goes on a line of its own. */
    private static final int SELL_ROOM = 140;
    private static final int NOTICE_HEIGHT = 12;

    private final TreeMap<Integer, ItemStack> chosen;
    private final Runnable rebuild;
    private final Set<Protection> included = EnumSet.noneOf(Protection.class);
    private ItemRating max = ItemRating.LOWEST;
    private boolean open;
    private boolean prepared;
    /** The hotbar slot that was in the main hand when the list was marked or last checked. */
    private int held;
    private Component notice;
    private int rankX;
    private int rankY;
    private int rankWidth;

    QualitySelector(TreeMap<Integer, ItemStack> chosen, Runnable rebuild) {
        this.chosen = chosen;
        this.rebuild = rebuild;
    }

    boolean prepared() {
        return prepared;
    }

    /** The marked list is the player's own again (All, None): the ordinary rules apply. */
    void forget() {
        prepared = false;
        notice = null;
    }

    /** Back to the start; a list prepared here goes with it, one marked by hand stays. */
    void reset() {
        if (prepared) {
            chosen.clear();
        }
        forget();
        included.clear();
        max = ItemRating.LOWEST;
        open = false;
    }

    /** Something the confirmation said changed: nothing was sent, and the list (with the panel out of its way) is shown again. */
    void warnChanged() {
        notice = Component.translatable("screen.mitofus.trade.quality.changed");
        open = false;
        rebuild.run();
    }

    /** Another piece came to the main hand: it leaves a prepared list unless its box is ticked. Returns whether one left. */
    boolean dropNewlyHeld(Inventory inventory) {
        if (!prepared || inventory.selected == held) {
            return false;
        }
        held = inventory.selected;
        return !included.contains(Protection.HELD) && chosen.remove(held) != null;
    }

    private void select() {
        Inventory inventory = Minecraft.getInstance().player.getInventory();
        chosen.clear();
        chosen.putAll(SaleSelection.select(inventory, max, included));
        prepared = true;
        held = inventory.selected;
        notice = chosen.isEmpty() ? Component.translatable("screen.mitofus.trade.quality.none") : null;
        rebuild.run();
    }

    /** A new maximum or box marks nothing: what was marked with the old ones is cleared until Select is pressed again. */
    private void filterChanged() {
        if (prepared || notice != null) {
            if (prepared) {
                chosen.clear();
            }
            forget();
            rebuild.run();
        }
    }

    private static Component toggleText() {
        return Component.translatable("screen.mitofus.trade.quality");
    }

    private static int toggleWidth(Font font) {
        return font.width(toggleText()) + TOGGLE_PADDING;
    }

    /** What the toggle takes from the button row: nothing when it has its own line. */
    int widthInButtonRow(Font font, int sellWidth) {
        int wanted = toggleWidth(font) + GAP;
        return sellWidth - wanted >= SELL_ROOM ? wanted : 0;
    }

    private static boolean oneLineOfBoxes(Font font, int width) {
        int widest = 0;
        for (Protection protection : Protection.values()) {
            widest = Math.max(widest, font.width(Component.translatable(protection.langKey())));
        }
        return (widest + 16) * Protection.values().length <= width;
    }

    /** Height over the button row: the panel, or the toggle's own line, and the notice. */
    int height(Font font, int width, boolean toggleInRow) {
        int panel = open ? ROW + (oneLineOfBoxes(font, width) ? 1 : 2) * MitofusCheckbox.HEIGHT + 2 : toggleInRow ? 0 : ROW;
        return panel + (notice == null ? 0 : NOTICE_HEIGHT);
    }

    /** The button that opens and closes the panel, inside the button row. */
    void addToggle(Font font, int x, int y, Consumer<AbstractWidget> addWidget) {
        addWidget.accept(button(toggleText(), x, y, toggleWidth(font), this::toggle));
    }

    private void toggle() {
        open = !open;
        rebuild.run();
    }

    /** What goes over the button row, which starts at {@code bottom}. */
    void addPanel(Font font, int left, int bottom, int width, boolean toggleInRow, Consumer<AbstractWidget> addWidget) {
        if (!open) {
            if (!toggleInRow) {
                addToggle(font, left, bottom - ROW, addWidget);
            }
            return;
        }
        boolean oneLine = oneLineOfBoxes(font, width);
        // The boxes go over the maximum: a double click on the toggle or the close button then reaches no box and no list row.
        int y = bottom - ROW;
        int boxesY = y - 2 - (oneLine ? 1 : 2) * MitofusCheckbox.HEIGHT;
        Component selectText = Component.translatable("screen.mitofus.trade.quality.select");
        int selectWidth = font.width(selectText) + TOGGLE_PADDING;
        int widest = 0;
        for (ItemRating rating : ItemRating.values()) {
            widest = Math.max(widest, font.width(maxText(rating)));
        }
        int closeWidth = toggleInRow ? 0 : ARROW + GAP;
        rankX = left + ARROW + GAP;
        rankY = y + 5;
        rankWidth = Math.min(widest, width - 2 * (ARROW + GAP) - selectWidth - GAP - closeWidth);
        Button[] arrows = new Button[2];
        arrows[0] = arrow("<", left, y, -1, arrows);
        arrows[1] = arrow(">", rankX + rankWidth + GAP, y, 1, arrows);
        refresh(arrows);
        addWidget.accept(arrows[0]);
        addWidget.accept(arrows[1]);
        addWidget.accept(button(selectText, rankX + rankWidth + ARROW + 2 * GAP, y, selectWidth, this::select));
        if (!toggleInRow) {
            Button close = button(Component.literal("×"), left + width - ARROW, y, ARROW, this::toggle);
            close.setTooltip(Tooltip.create(Component.translatable("screen.mitofus.trade.quality.close")));
            addWidget.accept(close);
        }
        int columns = oneLine ? 4 : 2;
        int boxWidth = width / columns;
        int i = 0;
        for (Protection protection : Protection.values()) {
            MitofusCheckbox box = new MitofusCheckbox(left + i % columns * boxWidth, boxesY + i / columns * MitofusCheckbox.HEIGHT,
                    boxWidth - 2, Component.translatable(protection.langKey()), () -> included.contains(protection), () -> {
                if (!included.remove(protection)) {
                    included.add(protection);
                }
                filterChanged();
            });
            box.setTooltip(Tooltip.create(Component.translatable(protection.langKey() + ".tip")));
            addWidget.accept(box);
            i++;
        }
    }

    private static Component maxText(ItemRating rating) {
        return Component.translatable("screen.mitofus.trade.quality.max", rating.displayName());
    }

    /** One rating down or up. It stops at both ends, so a press too many never jumps from Common to Mythic. */
    private Button arrow(String sign, int x, int y, int step, Button[] arrows) {
        Button arrow = button(Component.literal(sign), x, y, ARROW, () -> {
            max = ItemRating.values()[Math.clamp(max.ordinal() + step, 0, ItemRating.HIGHEST.ordinal())];
            refresh(arrows);
            filterChanged();
        });
        arrow.setTooltip(Tooltip.create(Component.translatable(step < 0 ? "screen.mitofus.trade.quality.lower"
                : "screen.mitofus.trade.quality.higher")));
        return arrow;
    }

    private void refresh(Button[] arrows) {
        arrows[0].active = max != ItemRating.LOWEST;
        arrows[1].active = max != ItemRating.HIGHEST;
    }

    private static Button button(Component label, int x, int y, int width, Runnable action) {
        return Button.builder(label, b -> action.run()).bounds(x, y, width, BUTTON_HEIGHT).build(MitofusButton::new);
    }

    void render(GuiGraphics graphics, Font font, int left, int bottom, int width, boolean toggleInRow) {
        if (open) {
            Component text = UiStyle.ellipsize(font, maxText(max), rankWidth);
            graphics.drawString(font, text, rankX + (rankWidth - font.width(text)) / 2, rankY, UiStyle.TEXT);
        }
        if (notice != null) {
            int y = bottom - height(font, width, toggleInRow);
            graphics.drawString(font, UiStyle.ellipsize(font, notice, width), left, y + 1, UiStyle.HEADING);
        }
    }
}
