package com.orijua.mitofus.feature.vrhelmet;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * The Ender Lens, the End artifact (Mitofus-docs#179, #331): found in End City chests (chance in the loot table
 * {@code mitofus:chests/end_city_ender_lens}), it is the smithing template that turns the helmet into the attuned helmet.
 * Its tooltip carries the story hook "the world was always a game".
 */
public class EnderLensItem extends Item {
    public EnderLensItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.mitofus.ender_lens.tooltip").withStyle(ChatFormatting.DARK_PURPLE));
        tooltip.add(Component.translatable("item.mitofus.ender_lens.use").withStyle(ChatFormatting.GRAY));
    }
}
