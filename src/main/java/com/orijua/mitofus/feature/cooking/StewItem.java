package com.orijua.mitofus.feature.cooking;

import com.orijua.mitofus.core.config.CookingBalance;
import com.orijua.mitofus.core.config.MaterialRank;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The fish and vegetable stew, ordinary or of one rank: an item for each, like the potatoes. What it feeds is read from
 * {@link CookingBalance} when it is eaten, so a reload changes it; the game gives the bowl back.
 */
public final class StewItem extends Item {
    private final @Nullable MaterialRank rank;

    /** @param rank null for the ordinary one */
    public StewItem(@Nullable MaterialRank rank) {
        super(new Properties().stacksTo(1).food(CookingBalance.DEFAULT.fishAndVegetableStew().food().properties()));
        this.rank = rank;
    }

    @Override
    public @Nullable FoodProperties getFoodProperties(ItemStack stack, @Nullable LivingEntity entity) {
        return stack.has(DataComponents.FOOD) ? CookingBalance.current().fishAndVegetableStew().food().properties() : null;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        if (rank != null) {
            lines.add(Component.translatable("tooltip.mitofus.ranked_stew").withStyle(ChatFormatting.GRAY));
        }
    }
}
