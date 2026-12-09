package com.orijua.mitofus.feature.progression.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * One equipped item on the Status view, for inspection only: it shows the item (or the empty slot) and its tooltip on
 * hover or keyboard focus. It takes no input, so a click, drag or key over it can never move or use an item.
 */
class EquipmentSlotButton extends AbstractWidget {
    private final EquipmentSlot slot;

    EquipmentSlotButton(int x, int y, EquipmentSlot slot) {
        super(x, y, StatusLayout.SLOT, StatusLayout.SLOT, slotName(slot));
        this.slot = slot;
    }

    static Component slotName(EquipmentSlot slot) {
        return Component.translatable("screen.mitofus.slot." + slot.getName());
    }

    private ItemStack stack() {
        Player player = Minecraft.getInstance().player;
        return player == null ? ItemStack.EMPTY : player.getItemBySlot(slot);
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Raised above the box the Status view draws after its widgets, as the item already is.
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 100);
        // A brass edge and a lighter well than the panel, so the empty-slot outlines (drawn for vanilla's grey slots) show.
        graphics.fill(getX(), getY(), getX() + 18, getY() + 18, 0xFF80643E);
        graphics.fill(getX() + 1, getY() + 1, getX() + 17, getY() + 17, 0xFF6E6252);
        ItemStack stack = stack();
        Minecraft minecraft = Minecraft.getInstance();
        if (stack.isEmpty()) {
            ResourceLocation empty = emptyIcon(slot);
            if (empty != null) {
                TextureAtlasSprite sprite = minecraft.getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(empty);
                graphics.blit(getX() + 1, getY() + 1, 0, 16, 16, sprite);
            }
        } else {
            graphics.renderItem(stack, getX() + 1, getY() + 1);
            graphics.renderItemDecorations(minecraft.font, stack, getX() + 1, getY() + 1);
        }
        if (isHoveredOrFocused()) {
            graphics.fill(getX() + 1, getY() + 1, getX() + 17, getY() + 17, 0x60ffffff);
            if (minecraft.screen != null && (isHovered() || isFocused())) {
                minecraft.screen.setTooltipForNextRenderPass(tooltip(minecraft, stack));
            }
        }
        graphics.pose().popPose();
    }

    private List<FormattedCharSequence> tooltip(Minecraft minecraft, ItemStack stack) {
        List<FormattedCharSequence> lines = new ArrayList<>();
        if (stack.isEmpty()) {
            lines.add(Component.translatable("screen.mitofus.slot.empty", slotName(slot)).getVisualOrderText());
            return lines;
        }
        for (Component line : Screen.getTooltipFromItem(minecraft, stack)) {
            lines.add(line.getVisualOrderText());
        }
        return lines;
    }

    @Nullable
    private static ResourceLocation emptyIcon(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> InventoryMenu.EMPTY_ARMOR_SLOT_HELMET;
            case CHEST -> InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE;
            case LEGS -> InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS;
            case FEET -> InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS;
            case OFFHAND -> InventoryMenu.EMPTY_ARMOR_SLOT_SHIELD;
            default -> null;
        };
    }

    /** Read only: clicks are not taken, so nothing can be picked up, swapped or used from here. */
    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        return false;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        return false;
    }

    @Override
    public void playDownSound(SoundManager handler) {
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        ItemStack stack = stack();
        Component item = stack.isEmpty() ? Component.translatable("screen.mitofus.slot.empty", slotName(slot)) : stack.getHoverName();
        output.add(NarratedElementType.TITLE, Component.translatable("screen.mitofus.slot.narration", slotName(slot), item));
    }
}
