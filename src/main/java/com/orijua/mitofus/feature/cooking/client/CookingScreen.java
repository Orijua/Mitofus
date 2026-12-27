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
import com.orijua.mitofus.feature.progression.ProfessionService;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.lwjgl.glfw.GLFW;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The cooking pot as a Mitofus window. On top, what the stew takes, with the potato to choose, and the stew. Below, the two ways to cook it
 * and the chance of a better one; while it cooks by hand, the heat and the moment instead, each with a bar, a band to be in and its state
 * in words, so the color is never needed. The server decides everything; this only shows it.
 */
public class CookingScreen extends AbstractContainerScreen<CookingMenu> implements MitofusStyledScreen {
    private static final int SLOT_BACKGROUND = 0xC01B2A40;
    private static final int LEFT = 8;
    private static final int ICONS_Y = 18;
    private static final int ICON_STEP = 20;
    private static final int RESULT_X = 150;
    private static final int TEXT_Y = 42;
    private static final int BUTTONS_Y = 80;
    private static final int BUTTON_HEIGHT = 16;
    private static final int BAR_WIDTH = 160;
    private static final int BAR_HEIGHT = 6;
    private static final int HEAT_BAR_Y = 52;
    private static final int TIME_TEXT_Y = 61;
    private static final int TIME_BAR_Y = 71;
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
        potatoButton = button("potato", CookingMenu.POTATO_BUTTON, 108, ICONS_Y, 38);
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
        potatoButton.visible = idle;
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
        for (int i = 0; i < ingredients.size(); i++) {
            Map.Entry<Item, Integer> ingredient = ingredients.get(i);
            int x = LEFT + i * ICON_STEP;
            box(graphics, x, ICONS_Y);
            icon(graphics, new ItemStack(ingredient.getKey(), ingredient.getValue()), x);
            // What is missing has a cross over it, not only another color.
            if (menu.carried(ingredient.getKey()) < ingredient.getValue()) {
                graphics.pose().pushPose();
                graphics.pose().translate(0, 0, 200);
                graphics.drawString(font, "✘", leftPos + x + 10, topPos + ICONS_Y - 2, UiStyle.BAD);
                graphics.pose().popPose();
            }
        }
        box(graphics, RESULT_X, ICONS_Y);
        icon(graphics, stew(), RESULT_X);
        graphics.fill(leftPos + 7, topPos + BUTTONS_Y + 20, leftPos + imageWidth - 7, topPos + BUTTONS_Y + 21, UiStyle.LINE_SOFT);
    }

    private void box(GuiGraphics graphics, int slotX, int slotY) {
        int x = leftPos + slotX - 1;
        int y = topPos + slotY - 1;
        graphics.fill(x, y, x + 18, y + 18, SLOT_BACKGROUND);
        graphics.renderOutline(x, y, 18, 18, UiStyle.LINE_SOFT);
    }

    private void icon(GuiGraphics graphics, ItemStack stack, int x) {
        graphics.renderItem(stack, leftPos + x, topPos + ICONS_Y);
        graphics.renderItemDecorations(font, stack, leftPos + x, topPos + ICONS_Y);
    }

    private static ItemStack stew() {
        return new ItemStack(ModItems.FISH_AND_VEGETABLE_STEW.get());
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, UiStyle.HEADING);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, UiStyle.MUTED);
        if (menu.cookingByHand()) {
            byHand(graphics);
        } else if (menu.cooking()) {
            int total = CookingBalance.current().automaticTicks();
            graphics.drawString(font, Component.translatable("screen.mitofus.cooking.working"), LEFT, TEXT_Y, UiStyle.TEXT);
            UiStyle.bar(graphics, LEFT, HEAT_BAR_Y, BAR_WIDTH, BAR_HEIGHT, menu.ticks() / (float) total, UiStyle.XP);
        } else {
            idle(graphics);
        }
    }

    /** The chance of a better stew, or how the last one went, or what is missing. */
    private void idle(GuiGraphics graphics) {
        MutableComponent text = Component.empty();
        menu.lastPrecision().ifPresent(precision -> text.append(Component.translatable("screen.mitofus.cooking.last", precision)).append(" "));
        int level = minecraft.player.isCreative() ? 0 : ProfessionService.workingLevel(minecraft.player, CookingMenu.COOK);
        CookingBalance.Quality quality = CookingBalance.current().quality();
        Optional<MaterialRank> rank = quality.eligible(level);
        if (!menu.hasIngredients()) {
            text.append(Component.translatable("screen.mitofus.cooking.missing"));
        } else if (rank.isEmpty()) {
            text.append(Component.translatable("screen.mitofus.cooking.ordinary"));
        } else {
            text.append(Component.translatable("screen.mitofus.cooking.chance", ModItems.RANKED_FISH_AND_VEGETABLE_STEWS.get(rank.get()).get().getDescription(),
                    EquipmentRules.formatPercent(quality.chance(level, menu.potatoRank(), 0) / 100),
                    EquipmentRules.formatPercent(quality.chance(level, menu.potatoRank(), 1) / 100)));
        }
        graphics.drawWordWrap(font, text, LEFT, TEXT_Y, BAR_WIDTH, 0xFF000000 | UiStyle.TEXT);
    }

    private void byHand(GuiGraphics graphics) {
        CookingBalance.ByHand rules = rules();
        String heat = menu.heat() < rules.heatFrom() ? "cold" : menu.heat() > rules.heatTo() ? "hot" : "right";
        state(graphics, "heat." + heat, heat.equals("right"), TEXT_Y);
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
        UiStyle.bar(graphics, LEFT, y, BAR_WIDTH, BAR_HEIGHT, now, color);
        graphics.fill(LEFT + Math.round(from * BAR_WIDTH), y, LEFT + Math.round(to * BAR_WIDTH), y + BAR_HEIGHT, BAND);
        int mark = LEFT + Math.round(Math.clamp(now, 0, 1) * BAR_WIDTH);
        graphics.fill(mark - 1, y - 2, mark + 1, y + BAR_HEIGHT + 2, 0xFFFFFFFF);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        for (int i = 0; i < ingredients.size(); i++) {
            if (isHovering(LEFT + i * ICON_STEP, ICONS_Y, 16, 16, mouseX, mouseY)) {
                graphics.renderTooltip(font, new ItemStack(ingredients.get(i).getKey()), mouseX, mouseY);
            }
        }
        if (isHovering(RESULT_X, ICONS_Y, 16, 16, mouseX, mouseY)) {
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
