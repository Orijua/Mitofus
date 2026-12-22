package com.orijua.mitofus.feature.farming.client;

import com.orijua.mitofus.feature.farming.GradedPotatoItem;
import net.minecraft.util.FastColor;
import net.minecraft.world.item.ItemStack;

/** The game's own potato icon with a small mark in the colour of the grade. */
public final class GradedPotatoColors {
    private static final int MARK = 1;

    private GradedPotatoColors() {
    }

    public static int color(ItemStack stack, int layer) {
        return layer == MARK && stack.getItem() instanceof GradedPotatoItem potato ? FastColor.ARGB32.opaque(potato.grade().color()) : -1;
    }
}
