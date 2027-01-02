package com.orijua.mitofus.feature.smithing.client;

import com.orijua.mitofus.core.client.ListNav;
import com.orijua.mitofus.core.client.MitofusButton;
import com.orijua.mitofus.core.client.MitofusEmptyState;
import com.orijua.mitofus.core.client.ScrollList;
import com.orijua.mitofus.core.client.UiStyle;
import com.orijua.mitofus.core.config.EquipLevelBalance;
import com.orijua.mitofus.feature.equipment.EquipRequirements;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.progression.StatType;
import com.orijua.mitofus.feature.smithing.AnvilBookRules;
import com.orijua.mitofus.feature.smithing.ForgingRecipe;
import com.orijua.mitofus.feature.smithing.SmithingAnvilMenu;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The recipe book of the smithing anvil: two views of the ordinary recipes, and what the selected one asks for and lacks.
 * It only informs: it never moves an item, sends a packet or changes what the anvil forges. Its state lasts as long as the
 * window. What it lists and counts is in {@link AnvilRecipeBook}.
 */
final class AnvilBookPanel {
    static final int MIN_WIDTH = 120;
    private static final int MAX_HEIGHT = 216;
    private static final int PADDING = 6;
    private static final int LINE = 10;
    private static final int CELL = 18;
    private static final int TAB_HEIGHT = 14;
    private static final int GRID_ROWS = 3;
    /** The scroll bar and the gap before it. */
    private static final int BAR = 5;
    private static final int SELECTED = 0x50FFFFFF;
    private static final int HOVERED = 0x30FFFFFF;
    /** How long each item of a tag ("any planks") is named before the next one. */
    private static final long KIND_MILLIS = 1500;

    private enum View {
        LEVEL("level"),
        MATERIALS("materials");

        private final String key;

        View(String name) {
            key = "screen.mitofus.anvil_book." + name;
        }
    }

    /** One line of the detail; {@code mark} goes at the right edge, or is empty. */
    private record DetailLine(FormattedCharSequence text, int color, String mark) {
    }

    private final SmithingAnvilMenu menu;
    private final Player player;
    private final Font font;
    private boolean open;
    private int x;
    private int y;
    private int width;
    private int height;

    private View view = View.LEVEL;
    private List<AnvilRecipeBook.Entry> recipes = List.of();
    private List<AnvilRecipeBook.Entry> shown = List.of();
    /** The recipe in the detail, or null. It stays when it leaves the view because its materials changed. */
    private AnvilRecipeBook.Entry selected;
    private AnvilRecipeBook.Check check;
    private final ScrollList gridRows = new ScrollList(GRID_ROWS);
    private final ScrollList detailRows = new ScrollList(1);

    // What the lists were made from, so they are only made again when something of it changes.
    private boolean stale = true;
    private int seenInventory;
    private int seenLevel;
    private ItemStack seenTop = ItemStack.EMPTY;
    private ItemStack seenBottom = ItemStack.EMPTY;
    private EquipLevelBalance seenBalance;

    AnvilBookPanel(SmithingAnvilMenu menu, Player player, Font font) {
        this.menu = menu;
        this.player = player;
        this.font = font;
    }

    boolean isOpen() {
        return open;
    }

    void toggle() {
        open = !open;
    }

    int right() {
        return x + width;
    }

    boolean contains(double mouseX, double mouseY) {
        return open && mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

    /** Places the open book and adds its buttons; {@code changed} rebuilds the window's widgets. */
    void init(int left, int panelWidth, int screenHeight, int windowTop, Consumer<AbstractWidget> addWidget, Runnable changed) {
        x = left;
        width = panelWidth;
        height = Math.min(MAX_HEIGHT, screenHeight - 8);
        y = Math.clamp(windowTop, 4, Math.max(4, screenHeight - 4 - height));
        refresh();
        int tabWidth = (width - 2 * PADDING - 2) / 2;
        for (View tab : View.values()) {
            Button button = Button.builder(Component.translatable(tab.key + ".tab"), b -> {
                        show(tab);
                        changed.run();
                    })
                    .bounds(x + PADDING + tab.ordinal() * (tabWidth + 2), y + PADDING, tabWidth, TAB_HEIGHT)
                    .tooltip(Tooltip.create(Component.translatable(tab.key + ".tooltip")))
                    .build(MitofusButton::new);
            if (tab == view) {
                ((MitofusButton) button).select();
            }
            addWidget.accept(button);
        }
        addWidget.accept(new RecipeList(x + PADDING, gridTop()));
    }

    private void show(View next) {
        view = next;
        gridRows.reveal(0, 0);
        stale = true;
        refresh();
        if (selected != null && !shown.contains(selected)) {
            select(null);
        }
    }

    /** The server sent its recipes again: the selected one may be gone or another. */
    void recipesChanged() {
        select(null);
        stale = true;
    }

    void tick() {
        if (open) {
            refresh();
        }
    }

    private void refresh() {
        int inventory = player.getInventory().getTimesChanged();
        int level = ProgressionService.effectiveStats(player).level();
        ItemStack top = menu.getSlot(SmithingAnvilMenu.TOP_SLOT).getItem();
        ItemStack bottom = menu.getSlot(SmithingAnvilMenu.BOTTOM_SLOT).getItem();
        EquipLevelBalance balance = EquipLevelBalance.current();
        boolean sameRecipes = !stale && balance == seenBalance;
        if (sameRecipes && inventory == seenInventory && level == seenLevel
                && ItemStack.matches(top, seenTop) && ItemStack.matches(bottom, seenBottom)) {
            return;
        }
        if (!sameRecipes) {
            recipes = AnvilRecipeBook.ordinary(player.level().getRecipeManager());
            selected = selected == null ? null : recipes.stream().filter(entry -> entry.id().equals(selected.id())).findFirst().orElse(null);
        }
        stale = false;
        seenBalance = balance;
        seenInventory = inventory;
        seenLevel = level;
        seenTop = top.copy();
        seenBottom = bottom.copy();
        AnvilRecipeBook.Stock stock = AnvilRecipeBook.Stock.of(menu);
        shown = view == View.LEVEL ? AnvilRecipeBook.atLevel(recipes, level) : AnvilRecipeBook.withMaterials(recipes, stock);
        check = selected == null ? null : AnvilRecipeBook.check(selected.recipe(), stock);
        gridRows.clamp(totalRows());
    }

    private void select(AnvilRecipeBook.Entry entry) {
        selected = entry;
        check = entry == null ? null : AnvilRecipeBook.check(entry.recipe(), AnvilRecipeBook.Stock.of(menu));
        detailRows.reveal(0, 0);
    }

    // ---- Layout ----

    private int columns() {
        return (width - 2 * PADDING - BAR) / CELL;
    }

    private int totalRows() {
        return Math.ceilDiv(shown.size(), Math.max(1, columns()));
    }

    private int gridTop() {
        return y + PADDING + TAB_HEIGHT + 3 + LINE + 2;
    }

    private int detailTop() {
        return gridTop() + GRID_ROWS * CELL + 7;
    }

    // ---- Drawing ----

    void render(GuiGraphics graphics) {
        UiStyle.frame(graphics, x, y, width, height, 1.0f);
        int left = x + PADDING;
        int inner = width - 2 * PADDING;
        graphics.drawString(font, UiStyle.ellipsize(font, Component.translatable(view.key), inner), left, gridTop() - LINE - 2, UiStyle.HEADING);
        graphics.fill(left, detailTop() - 4, left + inner, detailTop() - 3, UiStyle.LINE_SOFT);
        if (shown.isEmpty()) {
            MitofusEmptyState.draw(graphics, font, left, gridTop(), inner, GRID_ROWS * CELL,
                    Component.translatable(view.key + ".empty"), MitofusEmptyState.Kind.EMPTY);
        }
        List<DetailLine> lines = detail(inner - BAR);
        int detailHeight = y + height - PADDING - detailTop();
        detailRows.setVisibleRows(detailHeight / LINE);
        detailRows.clamp(lines.size());
        int row = detailTop();
        for (DetailLine line : lines.subList(detailRows.first(), detailRows.end(lines.size()))) {
            graphics.drawString(font, line.text(), left, row, line.color());
            graphics.drawString(font, line.mark(), left + inner - BAR - font.width(line.mark()), row, line.color());
            row += LINE;
        }
        detailRows.renderBar(graphics, left + inner - 3, detailTop(), detailHeight, lines.size());
    }

    /** What the selected recipe makes, asks for, has and lacks; ticks and crosses say the same as the colors. */
    private List<DetailLine> detail(int inner) {
        List<DetailLine> lines = new ArrayList<>();
        if (selected == null) {
            if (!shown.isEmpty()) {
                add(lines, Component.translatable("screen.mitofus.anvil_book.pick"), UiStyle.MUTED, "", inner);
            }
            return lines;
        }
        ForgingRecipe recipe = selected.recipe();
        add(lines, recipe.result().getHoverName(), UiStyle.HEADING, "", inner);
        PlayerStats stats = ProgressionService.effectiveStats(player);
        Component levels = ForgingRecipeText.levelText(selected.levels());
        if (stats.level() >= selected.levels().high()) {
            add(lines, levels, UiStyle.GOOD, "✔", inner);
        } else if (stats.level() < selected.levels().low()) {
            add(lines, levels, UiStyle.BAD, "✘", inner);
        } else {
            add(lines, levels, UiStyle.TEXT, "", inner);
            add(lines, Component.translatable("screen.mitofus.anvil_book.may_ask_more"), UiStyle.MUTED, "", inner);
        }
        for (Map.Entry<StatType, Integer> stat : recipe.requirements().map(EquipRequirements::stats).orElse(Map.of()).entrySet()) {
            boolean met = stats.get(stat.getKey()) >= stat.getValue();
            add(lines, ForgingRecipeText.statText(stat.getKey(), stat.getValue()), met ? UiStyle.GOOD : UiStyle.BAD, met ? "✔" : "✘", inner);
        }
        ingredient(lines, recipe.material(), check.amounts().material(), check.materialItem(), inner);
        if (recipe.handle().isEmpty()) {
            add(lines, Component.translatable("screen.mitofus.anvil_book.no_handle"), UiStyle.TEXT, "", inner);
        } else {
            ingredient(lines, recipe.handle(), check.amounts().handle(), check.handleItem(), inner);
        }
        if (!check.exact()) {
            add(lines, Component.translatable("screen.mitofus.anvil_book.check_materials"), UiStyle.TEXT, "", inner);
        }
        if (!check.wrongTop().isEmpty()) {
            add(lines, Component.translatable("screen.mitofus.anvil_book.wrong_top", check.wrongTop().getHoverName()), UiStyle.BAD, "", inner);
        }
        if (!check.wrongBottom().isEmpty()) {
            add(lines, Component.translatable("screen.mitofus.anvil_book.wrong_bottom", check.wrongBottom().getHoverName()), UiStyle.BAD, "", inner);
        }
        return lines;
    }

    private void ingredient(List<DetailLine> lines, Ingredient ingredient, AnvilBookRules.Amount amount, ItemStack counted, int inner) {
        Component name = counted.isEmpty() ? name(ingredient) : counted.getHoverName();
        Component needed = Component.translatable("screen.mitofus.anvil_book.needs", amount.needed(), name);
        if (!check.exact()) {
            add(lines, needed, UiStyle.TEXT, "", inner);
            return;
        }
        boolean enough = amount.missing() == 0;
        add(lines, needed, enough ? UiStyle.GOOD : UiStyle.BAD, enough ? "✔" : "✘", inner);
        add(lines, Component.translatable("screen.mitofus.anvil_book.have", amount.placed(), amount.carried()), UiStyle.TEXT, "", inner);
        if (!enough) {
            add(lines, Component.translatable("screen.mitofus.anvil_book.missing", amount.missing()), UiStyle.BAD, "", inner);
        }
    }

    /** The item an ingredient takes; when it takes several, each one in turn. */
    private static Component name(Ingredient ingredient) {
        ItemStack[] kinds = ingredient.getItems();
        if (kinds.length == 0 || ingredient.hasNoItems()) {
            return Component.literal("?");
        }
        Component name = kinds[(int) (Util.getMillis() / KIND_MILLIS % kinds.length)].getHoverName();
        return kinds.length == 1 ? name : Component.translatable("screen.mitofus.anvil_book.or_similar", name);
    }

    private void add(List<DetailLine> lines, Component text, int color, String mark, int inner) {
        String rightMark = mark;
        for (FormattedCharSequence line : font.split(text, inner - (mark.isEmpty() ? 0 : font.width(mark) + 3))) {
            lines.add(new DetailLine(line, color, rightMark));
            rightMark = ""; // only on the first line
        }
    }

    /** The name of the recipe under the pointer; drawn after the whole window. */
    void renderTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        int index = open ? entryAt(mouseX, mouseY) : -1;
        if (index >= 0) {
            AnvilRecipeBook.Entry entry = shown.get(index);
            graphics.renderComponentTooltip(font, List.of(entry.recipe().result().getHoverName(),
                    ForgingRecipeText.levelText(entry.levels())), mouseX, mouseY);
        }
    }

    /** The mouse wheel outside the list moves the detail. */
    boolean mouseScrolled(double mouseX, double mouseY, double wheel) {
        if (!contains(mouseX, mouseY)) {
            return false;
        }
        detailRows.scroll(wheel, detail(width - 2 * PADDING - BAR).size());
        return true;
    }

    private int entryAt(double mouseX, double mouseY) {
        int column = (int) Math.floor((mouseX - x - PADDING) / CELL);
        int row = (int) Math.floor((mouseY - gridTop()) / CELL);
        if (column < 0 || column >= columns() || row < 0 || row >= GRID_ROWS) {
            return -1;
        }
        int index = (gridRows.first() + row) * columns() + column;
        return index < shown.size() ? index : -1;
    }

    /** The list, as one widget: click or the arrow keys select, the wheel scrolls. */
    private final class RecipeList extends AbstractWidget {
        RecipeList(int left, int top) {
            super(left, top, AnvilBookPanel.this.width - 2 * PADDING, GRID_ROWS * CELL, Component.translatable("screen.mitofus.anvil_book"));
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int hovered = entryAt(mouseX, mouseY);
            int first = gridRows.first() * columns();
            for (int index = first; index < Math.min(shown.size(), first + GRID_ROWS * columns()); index++) {
                AnvilRecipeBook.Entry entry = shown.get(index);
                int cellX = getX() + (index - first) % columns() * CELL;
                int cellY = getY() + (index - first) / columns() * CELL;
                UiStyle.slot(graphics, cellX, cellY);
                boolean isSelected = selected != null && selected.id().equals(entry.id());
                if (isSelected || index == hovered) {
                    graphics.fill(cellX + 1, cellY + 1, cellX + CELL - 1, cellY + CELL - 1, isSelected ? SELECTED : HOVERED);
                }
                graphics.renderItem(entry.recipe().result(), cellX + 1, cellY + 1);
                graphics.renderItemDecorations(font, entry.recipe().result(), cellX + 1, cellY + 1);
                if (isSelected) {
                    graphics.renderOutline(cellX, cellY, CELL, CELL, UiStyle.LINE_BRIGHT);
                }
            }
            gridRows.renderBar(graphics, getRight() - 3, getY(), getHeight(), totalRows());
            if (isFocused() && Minecraft.getInstance().getLastInputType().isKeyboard()) {
                graphics.renderOutline(getX() - 1, getY() - 1, getWidth() + 2, getHeight() + 2, UiStyle.LINE_SOFT);
            }
        }

        @Override
        public void onClick(double mouseX, double mouseY) {
            int index = entryAt(mouseX, mouseY);
            if (index >= 0) {
                select(shown.get(index));
            }
        }

        @Override
        public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
            int step = switch (keyCode) {
                case GLFW.GLFW_KEY_LEFT -> -1;
                case GLFW.GLFW_KEY_RIGHT -> 1;
                case GLFW.GLFW_KEY_UP -> -columns();
                case GLFW.GLFW_KEY_DOWN -> columns();
                default -> 0;
            };
            if (step == 0 || shown.isEmpty()) {
                return false;
            }
            int next = ListNav.move(selected == null ? -1 : shown.indexOf(selected), step, shown.size());
            select(shown.get(next));
            gridRows.reveal(next / columns(), totalRows());
            return true;
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            gridRows.scroll(scrollY, totalRows());
            return true;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
            if (selected != null) {
                output.add(NarratedElementType.HINT, selected.recipe().result().getHoverName());
            }
        }
    }
}
