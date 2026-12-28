package com.orijua.mitofus.feature.cooking.client;

import com.orijua.mitofus.core.client.MitofusButton;
import com.orijua.mitofus.core.client.MitofusStyledScreen;
import com.orijua.mitofus.core.client.UiStyle;
import com.orijua.mitofus.core.config.CookingBalance;
import com.orijua.mitofus.core.config.MaterialRank;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.cooking.Cooking;
import com.orijua.mitofus.feature.cooking.CookingMenu;
import com.orijua.mitofus.feature.equipment.EquipmentRules;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.progression.ProfessionLevel;
import com.orijua.mitofus.feature.progression.ProfessionService;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;

/**
 * The cooking pot as a Mitofus window. On top, always, the dish with its name. Below, before cooking: what it takes, the potato to choose
 * from a list or by putting one there, and the two ways to cook it. While the pot works alone, how long is left. By hand, the heat and the
 * moment, each with a bar, a band to be in and its state in words, so the color is never needed. At its right, the stews made in this game
 * session. The server decides everything; this only shows it.
 */
public class CookingScreen extends AbstractContainerScreen<CookingMenu> implements MitofusStyledScreen {
    private static final int SLOT_BACKGROUND = 0xC01B2A40;
    private static final int LEFT = 12;
    private static final int WIDTH = 176;
    private static final int DISH_Y = 33;
    private static final int DISH_TEXT_X = LEFT + 24;
    /** From here down to the buttons: the ingredients, or how the cooking goes. */
    private static final int MIDDLE_Y = 63;
    private static final int ICONS_Y = 76;
    private static final int ICON_STEP = 21;
    private static final int POTATO_X = 103;
    private static final int POTATO_WIDTH = LEFT + WIDTH - POTATO_X;
    private static final int MISSING_Y = 97;
    private static final int BUTTONS_Y = 109;
    private static final int BUTTON_HEIGHT = 16;
    private static final int BUTTON_WIDTH = 84;
    private static final int BAR_HEIGHT = 6;
    private static final int HEAT_BAR_Y = 74;
    private static final int TIME_TEXT_Y = 86;
    private static final int TIME_BAR_Y = 97;
    private static final int ROW = 18;
    /** Over the items of the inventory and their numbers. */
    private static final int LIST_DEPTH = 300;
    private static final int LIST_BACKGROUND = 0xFF1B2A40;
    private static final int LIST_HOVER = 0xFF35506B;
    private static final int HISTORY_GAP = 6;
    private static final int HISTORY_WIDTH = 96;
    private static final int HISTORY_ROW = 25;
    private static final int HISTORY_ROWS = 7;
    private static final int BAND = 0x90FFD700;
    private static final int HEAT_COLOR = 0xFFE07A2B;

    /** One stew of the history. @param precision in percent, empty if the pot did it alone */
    private record Made(@Nullable MaterialRank rank, int xp, boolean limit, Optional<Integer> precision) {
    }

    /** Newest first. Kept while the game stays connected to the same world, so that closing the window does not empty it. */
    private static final Deque<Made> HISTORY = new ArrayDeque<>();
    private static @Nullable Object historyOf;

    private Button automaticButton;
    private Button byHandButton;
    private Button lessFireButton;
    private Button moreFireButton;
    private Button takeOffButton;
    /** What the stew takes, the potato last, in a fixed order; read again every tick. */
    private List<Map.Entry<Item, Integer>> ingredients = List.of();
    private boolean choosing;
    /** The kinds of potato in the list, read again every tick. */
    private List<Integer> potatoes = List.of();
    private int seen;

    public CookingScreen(CookingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 2 * LEFT + WIDTH;
        imageHeight = CookingMenu.INVENTORY_Y + 82;
        titleLabelX = LEFT;
        inventoryLabelX = CookingMenu.INVENTORY_X;
        inventoryLabelY = CookingMenu.INVENTORY_Y - 11;
    }

    @Override
    protected void init() {
        super.init();
        leftPos = (width - imageWidth - HISTORY_GAP - HISTORY_WIDTH) / 2;
        if (historyOf != minecraft.getConnection()) {
            historyOf = minecraft.getConnection();
            HISTORY.clear();
        }
        automaticButton = button("automatic", CookingMenu.AUTOMATIC_BUTTON, LEFT, BUTTONS_Y, BUTTON_WIDTH);
        byHandButton = button("by_hand", CookingMenu.BY_HAND_BUTTON, LEFT + WIDTH - BUTTON_WIDTH, BUTTONS_Y, BUTTON_WIDTH);
        lessFireButton = button("less_fire", CookingMenu.LESS_FIRE_BUTTON, LEFT, BUTTONS_Y, 18);
        moreFireButton = button("more_fire", CookingMenu.MORE_FIRE_BUTTON, LEFT + 62, BUTTONS_Y, 18);
        takeOffButton = button("take_off", CookingMenu.TAKE_OFF_BUTTON, LEFT + WIDTH - BUTTON_WIDTH, BUTTONS_Y, BUTTON_WIDTH);
        containerTick();
    }

    private Button button(String name, int id, int x, int y, int width) {
        return addRenderableWidget(Button.builder(Component.translatable("screen.mitofus.cooking." + name), b -> press(id))
                .bounds(leftPos + x, topPos + y, width, BUTTON_HEIGHT)
                .tooltip(Tooltip.create(Component.translatable("screen.mitofus.cooking." + name + ".tooltip")))
                .build(MitofusButton::new));
    }

    private void press(int id) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        Item potato = menu.potato();
        ingredients = menu.ingredients().entrySet().stream()
                .sorted(Comparator.comparing((Map.Entry<Item, Integer> entry) -> entry.getKey() == potato).thenComparing(entry -> entry.getKey().toString()))
                .toList();
        boolean idle = !menu.cooking();
        boolean byHand = menu.cookingByHand();
        if (byHand) {
            // The button that started it would show its tooltip over the inventory as soon as the keys are used.
            clearFocus();
        }
        choosing &= idle;
        potatoes = IntStream.range(0, CookingMenu.POTATO_KINDS).filter(kind -> menu.carried(CookingMenu.potato(kind)) > 0).boxed().toList();
        if (menu.given() != seen) {
            seen = menu.given();
            boolean limit = menu.lastXp() == 0 && ProfessionService.level(minecraft.player, CookingMenu.COOK).filter(ProfessionLevel::maxed).isPresent();
            HISTORY.addFirst(new Made(menu.lastRank(), menu.lastXp(), limit, menu.lastPrecision()));
            if (HISTORY.size() > HISTORY_ROWS) {
                HISTORY.removeLast();
            }
        }
        automaticButton.visible = idle;
        byHandButton.visible = idle;
        automaticButton.active = menu.hasIngredients();
        byHandButton.active = automaticButton.active;
        lessFireButton.visible = byHand;
        lessFireButton.active = menu.fire() > 0;
        moreFireButton.visible = byHand;
        moreFireButton.active = menu.fire() < Cooking.MAX_FIRE;
        takeOffButton.visible = byHand;
        takeOffButton.active = byHand && menu.ticks() >= rules().opensAt();
    }

    private static CookingBalance.ByHand rules() {
        return CookingBalance.current().byHand();
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        UiStyle.panel(graphics, leftPos, topPos, imageWidth, imageHeight);
        UiStyle.panel(graphics, historyX(), topPos, HISTORY_WIDTH, imageHeight);
        for (Slot slot : menu.slots) {
            box(graphics, slot.x, slot.y);
        }
        box(graphics, LEFT, DISH_Y);
        icon(graphics, stew(), LEFT, DISH_Y);
        line(graphics, MIDDLE_Y - 7);
        line(graphics, BUTTONS_Y + 21);
        if (menu.cooking()) {
            return;
        }
        for (int i = 0; i < ingredients.size(); i++) {
            Map.Entry<Item, Integer> ingredient = ingredients.get(i);
            int x = ingredientX(i);
            if (x == POTATO_X) {
                potatoField(graphics, overPotato(mouseX, mouseY));
            } else {
                box(graphics, x, ICONS_Y);
            }
            icon(graphics, new ItemStack(ingredient.getKey(), ingredient.getValue()), x, ICONS_Y);
            // What is missing has a cross over it, not only another color.
            if (menu.carried(ingredient.getKey()) < ingredient.getValue()) {
                graphics.pose().pushPose();
                graphics.pose().translate(0, 0, 200);
                graphics.drawString(font, "✘", leftPos + x + 10, topPos + ICONS_Y - 2, UiStyle.BAD);
                graphics.pose().popPose();
            }
        }
    }

    /** A slot with the name of its rank and an arrow: it opens the list, or takes the potato on the cursor. */
    private void potatoField(GuiGraphics graphics, boolean hovered) {
        int x = leftPos + POTATO_X - 1;
        int y = topPos + ICONS_Y - 1;
        int right = x + POTATO_WIDTH + 1;
        graphics.fill(x, y, right, y + 18, hovered || choosing ? LIST_HOVER : SLOT_BACKGROUND);
        graphics.renderOutline(x, y, right - x, 18, UiStyle.LINE_BRIGHT);
        graphics.drawString(font, rankName(menu.potatoRank()), x + 20, y + 5, UiStyle.TEXT);
        for (int row = 0; row < 3; row++) {
            graphics.fill(right - 9 + row, y + 8 + row, right - 4 - row, y + 9 + row, UiStyle.LINE_BRIGHT);
        }
    }

    private boolean overPotato(double mouseX, double mouseY) {
        return !menu.cooking() && isHovering(POTATO_X, ICONS_Y, POTATO_WIDTH - 1, 16, mouseX, mouseY);
    }

    private int historyX() {
        return leftPos + imageWidth + HISTORY_GAP;
    }

    /** The potato is the last one and stands apart. */
    private int ingredientX(int index) {
        return index == ingredients.size() - 1 ? POTATO_X : LEFT + index * ICON_STEP;
    }

    private void line(GuiGraphics graphics, int y) {
        graphics.fill(leftPos + 7, topPos + y, leftPos + imageWidth - 7, topPos + y + 1, UiStyle.LINE_SOFT);
    }

    private void box(GuiGraphics graphics, int slotX, int slotY) {
        int x = leftPos + slotX - 1;
        int y = topPos + slotY - 1;
        graphics.fill(x, y, x + 18, y + 18, SLOT_BACKGROUND);
        graphics.renderOutline(x, y, 18, 18, UiStyle.LINE_SOFT);
    }

    private void icon(GuiGraphics graphics, ItemStack stack, int x, int y) {
        graphics.renderItem(stack, leftPos + x, topPos + y);
        graphics.renderItemDecorations(font, stack, leftPos + x, topPos + y);
    }

    private static ItemStack stew() {
        return new ItemStack(ModItems.FISH_AND_VEGETABLE_STEW.get());
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, UiStyle.HEADING);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, UiStyle.MUTED);
        text(graphics, words(menu.stewWaiting() ? "dish.waiting" : menu.cooking() ? "dish.cooking" : "dish.idle"), LEFT, 20, UiStyle.MUTED);
        boolean chance = !menu.cooking() && quality().eligible(level()).isPresent();
        text(graphics, UiStyle.ellipsize(font, stew().getHoverName(), LEFT + WIDTH - DISH_TEXT_X), DISH_TEXT_X, chance ? DISH_Y - 1 : DISH_Y + 4, UiStyle.TEXT);
        history(graphics);
        if (menu.cookingByHand()) {
            byHand(graphics);
        } else if (menu.stewWaiting()) {
            wrapped(graphics, words("waiting"), MIDDLE_Y);
        } else if (menu.cooking()) {
            int total = CookingBalance.current().automaticTicks();
            text(graphics, words("working", Math.max(1, Mth.positiveCeilDiv(total - menu.ticks(), 20))), LEFT, MIDDLE_Y, UiStyle.TEXT);
            UiStyle.bar(graphics, LEFT, HEAT_BAR_Y, WIDTH, BAR_HEIGHT, menu.ticks() / (float) total, UiStyle.XP);
            wrapped(graphics, words("working.hint"), TIME_TEXT_Y);
        } else {
            idle(graphics);
        }
    }

    private static MutableComponent words(String key, Object... args) {
        return Component.translatable("screen.mitofus.cooking." + key, args);
    }

    private void text(GuiGraphics graphics, Component text, int x, int y, int color) {
        graphics.drawString(font, text, x, y, color);
    }

    private void wrapped(GuiGraphics graphics, Component text, int y) {
        graphics.drawWordWrap(font, text, LEFT, y, WIDTH, 0xFF000000 | UiStyle.TEXT);
    }

    private int level() {
        return minecraft.player.isCreative() ? 0 : ProfessionService.workingLevel(minecraft.player, CookingMenu.COOK);
    }

    private static CookingBalance.Quality quality() {
        return CookingBalance.current().quality();
    }

    /** The chance of a better stew under its name, what it takes and what is missing. */
    private void idle(GuiGraphics graphics) {
        int level = level();
        quality().eligible(level).ifPresent(rank -> text(graphics, words("chance", rankName(rank), percent(quality().chance(level, menu.potatoRank(), 0)),
                percent(quality().chance(level, menu.potatoRank(), 1))), DISH_TEXT_X, DISH_Y + 10, UiStyle.MUTED));
        text(graphics, words("ingredients"), LEFT, MIDDLE_Y, UiStyle.MUTED);
        text(graphics, words("potato"), POTATO_X, MIDDLE_Y, UiStyle.MUTED);
        if (!menu.hasIngredients()) {
            text(graphics, words("missing"), LEFT, MISSING_Y, UiStyle.BAD);
        }
    }

    /** Newest on top: its icon, the rank that came out and, under it, what it paid and how well it was cooked. */
    private void history(GuiGraphics graphics) {
        int x = historyX() - leftPos + 8;
        text(graphics, words("history"), x, titleLabelY, UiStyle.HEADING);
        if (HISTORY.isEmpty()) {
            graphics.drawWordWrap(font, words("history.empty"), x, 20, HISTORY_WIDTH - 16, 0xFF000000 | UiStyle.MUTED);
        }
        int y = 22;
        for (Made made : HISTORY) {
            graphics.renderItem(CookingMenu.stew(Optional.ofNullable(made.rank())), x, y);
            text(graphics, rankName(made.rank()), x + 20, y, UiStyle.TEXT);
            MutableComponent rest = made.limit() && made.precision().isEmpty() ? words("history.limit") : words("history.xp", made.xp());
            made.precision().ifPresent(precision -> rest.append(words("history.precision", precision)));
            text(graphics, rest, x + 20, y + 10, UiStyle.MUTED);
            y += HISTORY_ROW;
        }
    }

    // ---- The list of potatoes ----

    private int listTop() {
        return topPos + ICONS_Y + 18;
    }

    /** The kind of potato under the mouse in the open list, or -1. */
    private int listed(double mouseX, double mouseY) {
        int x = leftPos + POTATO_X - 1;
        int row = Mth.floor((mouseY - listTop()) / ROW);
        return choosing && mouseX >= x && mouseX < x + POTATO_WIDTH + 1 && row >= 0 && row < potatoes.size() ? potatoes.get(row) : -1;
    }

    private void list(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = leftPos + POTATO_X - 1;
        int width = POTATO_WIDTH + 1;
        int rows = Math.max(1, potatoes.size());
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, LIST_DEPTH);
        graphics.fill(x, listTop(), x + width, listTop() + rows * ROW, LIST_BACKGROUND);
        if (potatoes.isEmpty()) {
            graphics.drawString(font, words("potato.none"), x + 4, listTop() + 5, UiStyle.TEXT);
        }
        int y = listTop();
        for (int kind : potatoes) {
            if (kind == listed(mouseX, mouseY)) {
                graphics.fill(x, y, x + width, y + ROW, LIST_HOVER);
            }
            ItemStack potato = new ItemStack(CookingMenu.potato(kind));
            graphics.renderItem(potato, x + 1, y + 1);
            graphics.renderItemDecorations(font, potato, x + 1, y + 1, String.valueOf(menu.carried(potato.getItem())));
            graphics.drawString(font, rankName(CookingMenu.rank(kind)), x + 20, y + 5, UiStyle.TEXT);
            y += ROW;
        }
        graphics.renderOutline(x, listTop() - 1, width, rows * ROW + 2, UiStyle.LINE_BRIGHT);
        graphics.pose().popPose();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int kind = listed(mouseX, mouseY);
        if (choosing) {
            choosing = false;
            if (kind >= 0) {
                press(CookingMenu.POTATO_BUTTONS + kind);
            }
            return true;
        }
        if (overPotato(mouseX, mouseY)) {
            if (menu.getCarried().isEmpty()) {
                choosing = true;
            } else if (CookingMenu.potatoKind(menu.getCarried()) >= 0) {
                press(CookingMenu.POTATO_IN_HAND_BUTTON);
            }
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    /** The history is part of the window: letting go of an item over it does not throw it away. */
    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top, int button) {
        return super.hasClickedOutside(mouseX, mouseY, left, top, button)
                && (mouseX < historyX() || mouseX >= historyX() + HISTORY_WIDTH || mouseY < top || mouseY >= top + imageHeight);
    }

    /** As everywhere else, the rank of a material has the name and the color of a rating. */
    private static Component rankName(@Nullable MaterialRank rank) {
        return ItemRating.values()[rank == null ? 0 : rank.ordinal() + 1].displayName();
    }

    private static String percent(double chance) {
        return EquipmentRules.formatPercent(chance / 100);
    }

    private void byHand(GuiGraphics graphics) {
        CookingBalance.ByHand rules = rules();
        String heat = menu.heat() < rules.heatFrom() ? "cold" : menu.heat() > rules.heatTo() ? "hot" : "right";
        state(graphics, "heat." + heat, heat.equals("right"), MIDDLE_Y);
        bandBar(graphics, HEAT_BAR_Y, menu.heat() / 100f, rules.heatFrom() / 100f, rules.heatTo() / 100f, HEAT_COLOR);
        String moment = menu.ticks() < rules.opensAt() ? "raw" : menu.ticks() < rules.readyFrom() ? "early" : menu.ticks() <= rules.readyTo() ? "ready" : "late";
        state(graphics, "time." + moment, moment.equals("ready"), TIME_TEXT_Y);
        float end = rules.endsAt();
        bandBar(graphics, TIME_BAR_Y, menu.ticks() / end, rules.readyFrom() / end, rules.readyTo() / end, UiStyle.XP);
        // The fire, one bar for each level, between its two buttons.
        for (int level = 0; level < Cooking.MAX_FIRE; level++) {
            int x = LEFT + 22 + level * 10;
            int top = BUTTONS_Y + 11 - level * 3;
            graphics.fill(x, top, x + 7, BUTTONS_Y + 15, level < menu.fire() ? HEAT_COLOR : SLOT_BACKGROUND);
            graphics.renderOutline(x, top, 7, BUTTONS_Y + 15 - top, UiStyle.LINE_SOFT);
        }
    }

    private void state(GuiGraphics graphics, String key, boolean good, int y) {
        Component text = Component.translatable("screen.mitofus.cooking." + key);
        graphics.drawString(font, good ? Component.literal("✔ ").append(text) : text, LEFT, y, good ? UiStyle.GOOD : UiStyle.TEXT);
    }

    /** A bar with a golden band to be in and a white mark where it is now. */
    private static void bandBar(GuiGraphics graphics, int y, float now, float from, float to, int color) {
        UiStyle.bar(graphics, LEFT, y, WIDTH, BAR_HEIGHT, now, color);
        graphics.fill(LEFT + Math.round(from * WIDTH), y, LEFT + Math.round(to * WIDTH), y + BAR_HEIGHT, BAND);
        int mark = LEFT + Math.round(Math.clamp(now, 0, 1) * WIDTH);
        graphics.fill(mark - 1, y - 2, mark + 1, y + BAR_HEIGHT + 2, 0xFFFFFFFF);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // With the list open, nothing under it answers to the mouse.
        super.render(graphics, choosing ? -1 : mouseX, choosing ? -1 : mouseY, partialTick);
        if (choosing) {
            list(graphics, mouseX, mouseY);
            return;
        }
        renderTooltip(graphics, mouseX, mouseY);
        if (overPotato(mouseX, mouseY) && menu.getCarried().isEmpty()) {
            graphics.renderTooltip(font, font.split(words("potato.tooltip"), 170), mouseX, mouseY);
            return;
        }
        for (int i = 0; i < ingredients.size() && !menu.cooking(); i++) {
            if (isHovering(ingredientX(i), ICONS_Y, 16, 16, mouseX, mouseY)) {
                graphics.renderTooltip(font, new ItemStack(ingredients.get(i).getKey()), mouseX, mouseY);
            }
        }
        if (isHovering(LEFT, DISH_Y, 16, 16, mouseX, mouseY)) {
            graphics.renderTooltip(font, stew(), mouseX, mouseY);
        }
    }

    /** While cooking by hand, the up and down arrows turn the fire and the space bar takes the pot off. */
    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (choosing && keyCode == GLFW.GLFW_KEY_ESCAPE) {
            choosing = false;
            return true;
        }
        int id = switch (keyCode) {
            case GLFW.GLFW_KEY_UP -> CookingMenu.MORE_FIRE_BUTTON;
            case GLFW.GLFW_KEY_DOWN -> CookingMenu.LESS_FIRE_BUTTON;
            case GLFW.GLFW_KEY_SPACE -> CookingMenu.TAKE_OFF_BUTTON;
            default -> -1;
        };
        if (id >= 0) {
            // Pressed too late, with the stew already done, they do nothing: they must not start another one.
            if (menu.cookingByHand()) {
                press(id);
            }
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
