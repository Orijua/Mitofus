package com.orijua.mitofus.feature.woodcutting;

import com.orijua.mitofus.core.config.WoodcuttingBalance;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

import java.util.List;

/** Planks above Common ({@link GradedPlanks}): a material to craft with, never a block to place. */
public final class GradedPlanksItem extends Item {
    public GradedPlanksItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        return GradedPlanks.of(stack).<Component>map(planks -> Component.translatable("item.mitofus.graded_planks.of",
                planks.ordinary().map(Item::getDescription).orElseGet(() -> Component.literal(planks.planks().toString())),
                planks.grade().displayName())).orElseGet(() -> super.getName(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        GradedPlanks.of(stack).ifPresent(planks -> {
            lines.add(Component.translatable("tooltip.mitofus.graded_planks.material").withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("tooltip.mitofus.graded_planks.forge",
                    WoodcuttingBalance.current().forgeSkill().of(planks.grade())).withStyle(ChatFormatting.GRAY));
            lines.add(Component.translatable("tooltip.mitofus.graded_planks.convert").withStyle(ChatFormatting.GRAY));
        });
    }
}
