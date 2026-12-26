package com.orijua.mitofus.feature.bag;

import com.orijua.mitofus.core.registry.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * Opens what its holder keeps in bags of its color (see {@link MaterialsBag}). The item itself holds nothing, so losing it or having two of
 * a color changes no contents. The wool it is made of gives the color. What they are is shown on it by {@code client.BagPreview}.
 */
public final class MaterialsBagItem extends Item {
    public MaterialsBagItem(Properties properties) {
        super(properties.stacksTo(1).component(DataComponents.BASE_COLOR, MaterialsBag.DEFAULT));
    }

    public static ItemStack of(DyeColor color) {
        ItemStack bag = new ItemStack(ModItems.MATERIALS_BAG.get());
        bag.set(DataComponents.BASE_COLOR, color);
        return bag;
    }

    public static DyeColor color(ItemStack stack) {
        return stack.getOrDefault(DataComponents.BASE_COLOR, MaterialsBag.DEFAULT);
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable("item.mitofus.materials_bag.color", super.getName(stack),
                Component.translatable("color.minecraft." + color(stack).getName()));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer serverPlayer) {
            BagService.open(serverPlayer, player.getItemInHand(hand));
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("tooltip.mitofus.materials_bag.own").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.mitofus.materials_bag.color").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable("tooltip.mitofus.materials_bag.pickup").withStyle(ChatFormatting.GRAY));
    }
}
