package com.orijua.mitofus.feature.woodcutting.client;

import com.orijua.mitofus.feature.woodcutting.GradedPlanks;
import net.minecraft.util.FastColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/** One pair of textures for every wood and grade: the boards take the wood's own colour and the band around them the grade's. */
public final class GradedPlanksColors {
    private static final int BAND = 1;

    private GradedPlanksColors() {
    }

    public static int color(ItemStack stack, int layer) {
        return GradedPlanks.of(stack).map(planks -> FastColor.ARGB32.opaque(layer == BAND ? planks.grade().color()
                : planks.ordinary().map(item -> Block.byItem(item).defaultMapColor().col).orElse(0xFFFFFF))).orElse(-1);
    }
}
