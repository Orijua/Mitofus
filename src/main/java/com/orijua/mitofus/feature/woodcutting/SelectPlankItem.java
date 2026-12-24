package com.orijua.mitofus.feature.woodcutting;

import com.orijua.mitofus.core.config.WoodcuttingBalance;
import com.orijua.mitofus.core.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * The one plank better than the ordinary ones, the same from every wood. It is in the tag of planks, so any recipe that takes any plank
 * takes it, but it is not a block and no recipe turns it into planks of a wood: it can never change one wood into another.
 */
public final class SelectPlankItem extends Item {
    public SelectPlankItem(Properties properties) {
        super(properties);
    }

    /** The skill points {@code material} adds to one piece forged from it. The anvil, its screen and the apprentices all ask here. */
    public static int forgeSkill(ItemStack material) {
        return material.is(ModItems.SELECT_PLANK) ? WoodcuttingBalance.current().forgeSkill() : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.mitofus.select_plank.material").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.mitofus.select_plank.forge", forgeSkill(stack)).withStyle(ChatFormatting.GRAY));
    }
}
