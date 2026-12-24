package com.orijua.mitofus.core.client;

import net.minecraft.world.item.ItemStack;

/**
 * The one look of every Select material: layer 1 of its model, a star on the icon and a glowing outline everywhere else, in one color
 * that no equipment rating has.
 */
public final class SelectColors {
    private static final int SELECT = 0xFF8FE04A;
    private static final int LAYER = 1;

    private SelectColors() {
    }

    public static int color(ItemStack stack, int layer) {
        return layer == LAYER ? SELECT : -1;
    }
}
