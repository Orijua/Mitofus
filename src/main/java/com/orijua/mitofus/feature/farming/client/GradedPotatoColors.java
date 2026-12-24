package com.orijua.mitofus.feature.farming.client;

import com.orijua.mitofus.feature.farming.GradedPotatoItem;
import net.minecraft.util.FastColor;
import net.minecraft.world.item.ItemStack;

/** The game's own potato with the colour of the grade on layer 1: a small mark on the icon, an outline in the hand. */
public final class GradedPotatoColors {
    private static final int GRADE = 1;

    private GradedPotatoColors() {
    }

    public static int color(ItemStack stack, int layer) {
        return layer == GRADE && stack.getItem() instanceof GradedPotatoItem potato ? FastColor.ARGB32.opaque(potato.grade().color()) : -1;
    }
}
