package com.orijua.mitofus.feature.alchemy;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** The leaves of the mountain thyme. No recipe shows what they are for, so they say it themselves. */
public final class ThymeLeavesItem extends Item {
    public ThymeLeavesItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.mitofus.mountain_thyme_leaves.use").withStyle(ChatFormatting.GRAY));
    }
}
