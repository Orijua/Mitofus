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

import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * The cooking pot as a Mitofus window. On top, always, the dish with its name. Below, before cooking: what it takes, the potato with its
 * button, how the last one went and the two ways to cook it. While the pot works alone, how long is left. By hand, the heat and the moment,
 * each with a bar, a band to be in and its state in words, so the color is never needed. The server decides everything; this only shows it.
 */
public class CookingScreen extends AbstractContainerScreen<CookingMenu> implements MitofusStyledScreen {
    private static final int SLOT_BACKGROUND = 0xC01B2A40;
    private static final int LEFT = 8;
    private static final int WIDTH = 160;
    private static final int DISH_Y = 29;
    private static final int DISH_TEXT_X = 30;
    /** From here down to the buttons: the ingredients and the last dish, or how the cooking goes. */
    private static final int MIDDLE_Y = 63;
    private static final int ICONS_Y = 74;
    private static final int ICON_STEP = 20;
    private static final int POTATO_X = 98;
    private static final int LAST_Y = 92;
    private static final int BUTTONS_Y = 112;
    private static final int BUTTON_HEIGHT = 16;
    private static final int BAR_HEIGHT = 6;
    private static final int HEAT_BAR_Y = 74;
    private static final int TIME_TEXT_Y = 88;
    private static final int TIME_BAR_Y = 99;
    private static final int BAND = 0x90FFD700;
    private static final int HEAT_COLOR = 0xFFE07A2B;

    private Button potatoButton;
    private Button automaticButton;
    private Button byHandButton;
    private Button lessFireButton;
    private Button moreFireButton;
    private Button takeOffButton;
    /** What the stew takes, the potato last, in a fixed order; read again every tick. */
    private List<Map.Entry<Item, Integer>> ingredients = List.of();

    public CookingScreen(CookingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = CookingMenu.INVENTORY_Y + 82;
        inventoryLabelY = CookingMenu.INVENTORY_Y - 11;
    }

    @Override
    protected void init() {
        super.init();
        potatoButton = button("potato", CookingMenu.POTATO_BUTTON, POTATO_X + 21, ICONS_Y, 49);
        automaticButton = button("automatic", CookingMenu.AUTOMATIC_BUTTON, LEFT, BUTTONS_Y, 78);
        byHandButton = button("by_hand", CookingMenu.BY_HAND_BUTTON, LEFT + 82, BUTTONS_Y, 78);
        lessFireButton = button("less_fire", CookingMenu.LESS_FIRE_BUTTON, LEFT, BUTTONS_Y, 18);
        moreFireButton = button("more_fire", CookingMenu.MORE_FIRE_BUTTON, LEFT + 62, BUTTONS_Y, 18);
        takeOffButton = button("take_off", CookingMenu.TAKE_OFF_BUTTON, LEFT + 84, BUTTONS_Y, 76);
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
        potatoButton.visible = idle && menu.hasAnotherPotato();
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
        for (Slot slot : menu.slots) {
            box(graphics, slot.x, slot.y);
        }
        box(graphics, LEFT, DISH_Y);
        icon(graphics, stew(), LEFT, DISH_Y);
        line(graphics, MIDDLE_Y - 5);
        line(graphics, BUTTONS_Y + 19);
        if (menu.cooking()) {
            return;
        }
        for (int i = 0; i < ingredients.size(); i++) {
            Map.Entry<Item, Integer> ingredient = ingredients.get(i);
            int x = ingredientX(i);
            box(graphics, x, ICONS_Y);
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

    /** The potato is the last one and stands apart, by its button. */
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
        text(graphics, words(menu.stewWaiting() ? "dish.waiting" : menu.cooking() ? "dish.cooking" : "dish.idle"), LEFT, 18, UiStyle.MUTED);
        graphics.drawWordWrap(font, stew().getHoverName(), DISH_TEXT_X, DISH_Y, LEFT + WIDTH - DISH_TEXT_X, 0xFF000000 | UiStyle.TEXT);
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

    /** The chance of a better stew under its name, what it takes, and how the last one went or what is missing. */
    private void idle(GuiGraphics graphics) {
        int level = minecraft.player.isCreative() ? 0 : ProfessionService.workingLevel(minecraft.player, CookingMenu.COOK);
        CookingBalance.Quality quality = CookingBalance.current().quality();
        quality.eligible(level).ifPresent(rank -> text(graphics, words("chance", rankName(rank), percent(quality.chance(level, menu.potatoRank(), 0)),
                percent(quality.chance(level, menu.potatoRank(), 1))), LEFT, DISH_Y + 19, UiStyle.MUTED));
        text(graphics, words("ingredients"), LEFT, MIDDLE_Y, UiStyle.MUTED);
        // The longest rank takes the whole room, over the potato itself.
        Component potato = words("chosen_potato", rankName(menu.potatoRank()));
        text(graphics, font.width(potato) <= LEFT + WIDTH - POTATO_X + 2 ? potato : rankName(menu.potatoRank()), POTATO_X, MIDDLE_Y, UiStyle.MUTED);
        if (menu.lastStew().isPresent()) {
            last(graphics, menu.lastStew().get());
        } else if (!menu.hasIngredients()) {
            text(graphics, words("missing"), LEFT, LAST_Y, UiStyle.TEXT);
        }
    }

    /** What came out and, under it, what it paid and how well it was cooked. */
    private void last(GuiGraphics graphics, Item stew) {
        MaterialRank rank = null;
        for (MaterialRank one : MaterialRank.values()) {
            if (ModItems.RANKED_FISH_AND_VEGETABLE_STEWS.get(one).get() == stew) {
                rank = one;
            }
        }
        text(graphics, Component.literal("✔ ").append(words("last", rankName(rank))), LEFT, LAST_Y, UiStyle.GOOD);
        boolean limit = menu.lastXp() == 0 && ProfessionService.level(minecraft.player, CookingMenu.COOK).filter(ProfessionLevel::maxed).isPresent();
        MutableComponent rest = limit ? words("last.limit") : words("last.xp", menu.lastXp());
        menu.lastPrecision().filter(precision -> !limit).ifPresent(precision -> rest.append(words("last.precision", precision)));
        text(graphics, rest, LEFT, LAST_Y + 9, UiStyle.TEXT);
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
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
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
        if (menu.cookingByHand()) {
            int id = switch (keyCode) {
                case GLFW.GLFW_KEY_UP -> CookingMenu.MORE_FIRE_BUTTON;
                case GLFW.GLFW_KEY_DOWN -> CookingMenu.LESS_FIRE_BUTTON;
                case GLFW.GLFW_KEY_SPACE -> CookingMenu.TAKE_OFF_BUTTON;
                default -> -1;
            };
            if (id >= 0) {
                press(id);
                return true;
            }
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }
}
