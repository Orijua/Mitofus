package com.orijua.mitofus.feature.equipment.client;

import com.orijua.mitofus.feature.equipment.RatingIndicators;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;

/**
 * The rating frame on the border of a slot. It is drawn before the item, so the icon, its count and its durability bar stay on
 * top. The hotbar calls {@link #draw} from its own mixin.
 */
public final class RatingFrames {
    /** The slot border: the 16x16 item area plus one pixel on each side. */
    private static final int SIZE = 18;

    private RatingFrames() {
    }

    /** After the background of an inventory window and before its slots. Screens of other mods are left alone. */
    public static void onContainerBackground(ContainerScreenEvent.Render.Background event) {
        AbstractContainerScreen<?> screen = event.getContainerScreen();
        if (!isOwnOrVanilla(screen.getClass().getName())) {
            return;
        }
        for (Slot slot : screen.getMenu().slots) {
            if (slot.isActive()) {
                draw(event.getGuiGraphics(), screen.getGuiLeft() + slot.x, screen.getGuiTop() + slot.y, slot.getItem());
            }
        }
    }

    /** Draws the frame of {@code stack}, if it has one, around the item area that starts at (x, y). */
    public static void draw(GuiGraphics graphics, int x, int y, ItemStack stack) {
        RatingIndicators.frame(stack).ifPresent(sprite -> graphics.blitSprite(sprite, x - 1, y - 1, SIZE, SIZE));
    }

    private static boolean isOwnOrVanilla(String screenClass) {
        return screenClass.startsWith("net.minecraft.") || screenClass.startsWith("com.orijua.mitofus.");
    }
}
