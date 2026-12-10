package com.orijua.mitofus.feature.combination;

import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.equipment.ItemRating;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * The Golden Orb, reward of a final class's legendary quest. One item for every final class: the combination it belongs to is in
 * its {@link ModDataComponents#LEGEND} component. Reading it (use) while holding that trio makes the reader legendary in it
 * ({@link LegendService#makeLegendary}) and spends it; otherwise it is kept and the reader is told why.
 */
public class GoldenOrbItem extends Item {
    public GoldenOrbItem(Properties properties) {
        super(properties);
    }

    /** An orb for {@code combination}. */
    public static ItemStack forCombination(ResourceLocation combination) {
        ItemStack stack = new ItemStack(ModItems.GOLDEN_ORB.get());
        stack.set(ModDataComponents.LEGEND, combination);
        return stack;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        ResourceLocation combination = stack.get(ModDataComponents.LEGEND);
        if (combination == null) {
            return InteractionResultHolder.fail(stack);
        }
        if (player instanceof ServerPlayer server) {
            if (!LegendService.makeLegendary(server, combination)) {
                return InteractionResultHolder.fail(stack);
            }
            stack.consume(1, player);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.mitofus.golden_orb.rating").withColor(ItemRating.LEGENDARY.color()));
        ResourceLocation combination = stack.get(ModDataComponents.LEGEND);
        if (combination != null) {
            Component name = Definitions.get(ModDatapackRegistries.COMBINATION, combination).map(CombinationDefinition::name)
                    .orElse(Component.literal(combination.toString()));
            tooltip.add(Component.translatable("item.mitofus.golden_orb.for", name).withStyle(ChatFormatting.GOLD));
        }
        tooltip.add(Component.translatable("item.mitofus.golden_orb.effect").withStyle(ChatFormatting.GRAY));
    }
}
