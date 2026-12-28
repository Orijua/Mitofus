package com.orijua.mitofus.feature.cooking;

import com.orijua.mitofus.core.config.CookingBalance;
import com.orijua.mitofus.core.config.MaterialRank;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.math.BigDecimal;
import java.util.List;

/**
 * The fish and vegetable stew, ordinary or of one rank: an item for each, like the potatoes. All feed the same, and a better one gives a
 * longer Regeneration, but only to whoever has none. The numbers are read from {@link CookingBalance} when it is eaten, so a reload
 * changes them; the game gives the bowl back.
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

    private int recoveryTicks() {
        return CookingBalance.current().fishAndVegetableStew().recovery().ticks(rank);
    }

    /** Never touches a Regeneration that is already there, whatever gave it: then the stew only feeds, and says so. */
    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity eater) {
        ItemStack left = super.finishUsingItem(stack, level, eater);
        if (!level.isClientSide) {
            if (!eater.hasEffect(MobEffects.REGENERATION)) {
                eater.addEffect(new MobEffectInstance(MobEffects.REGENERATION, recoveryTicks()));
            } else if (eater instanceof ServerPlayer player) {
                player.displayClientMessage(Component.translatable("message.mitofus.stew_only_feeds"), true);
            }
        }
        return left;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        int ticks = recoveryTicks();
        lines.add(Component.translatable("tooltip.mitofus.stew_recovery", number(ticks / CookingBalance.Recovery.HALF_HEART_TICKS / 2.0),
                number(ticks / (double) SharedConstants.TICKS_PER_SECOND)).withStyle(ChatFormatting.BLUE));
        lines.add(Component.translatable("tooltip.mitofus.stew_recovery.alone").withStyle(ChatFormatting.GRAY));
    }

    /** Without a needless {@code .0}. */
    private static String number(double value) {
        return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
    }
}
