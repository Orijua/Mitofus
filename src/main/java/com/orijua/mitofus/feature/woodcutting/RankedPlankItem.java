package com.orijua.mitofus.feature.woodcutting;

import com.orijua.mitofus.core.config.MaterialRank;
import com.orijua.mitofus.core.config.WoodcuttingBalance;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/**
 * A plank of one rank, better than the ordinary ones and the same from every wood. It is in the tag of planks, so any recipe that takes any plank
 * takes it, but it is not a block and no recipe turns it into planks of a wood: it can never change one wood into another.
 */
public final class RankedPlankItem extends Item {
    private final MaterialRank rank;

    public RankedPlankItem(MaterialRank rank, Properties properties) {
        super(properties);
        this.rank = rank;
    }

    /** The skill points {@code material} adds to one piece forged from it. The anvil, its screen and the apprentices all ask here. */
    public static int forgeSkill(ItemStack material) {
        return material.getItem() instanceof RankedPlankItem plank ? WoodcuttingBalance.current().forgeSkill().get(plank.rank) : 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.mitofus.ranked_plank.material").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.mitofus.ranked_plank.forge", forgeSkill(stack)).withStyle(ChatFormatting.GRAY));
    }
}
