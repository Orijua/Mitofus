package com.orijua.mitofus.feature.alchemy;

import com.orijua.mitofus.core.config.FarmingBalance;
import net.minecraft.SharedConstants;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;

import java.util.List;
import java.util.function.ToIntFunction;

/**
 * A drink that gives a short Night Vision, for as long as {@link FarmingBalance} says. It is no food, so hunger does not matter.
 * Like a potion, it can be drunk again and again: each one starts the time again, and never shortens a longer effect.
 */
public final class HerbInfusionItem extends Item {
    /** As long as a vanilla potion takes. */
    private static final int DRINK_TICKS = 32;

    private final ToIntFunction<FarmingBalance.Infusion> seconds;

    /** @param seconds which of the balance numbers is how long this one lasts */
    public HerbInfusionItem(Properties properties, ToIntFunction<FarmingBalance.Infusion> seconds) {
        super(properties);
        this.seconds = seconds;
    }

    private MobEffectInstance effect() {
        return new MobEffectInstance(MobEffects.NIGHT_VISION, seconds.applyAsInt(FarmingBalance.current().infusion()) * SharedConstants.TICKS_PER_SECOND);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity drinker) {
        if (drinker instanceof ServerPlayer player) {
            CriteriaTriggers.CONSUME_ITEM.trigger(player, stack);
            player.awardStat(Stats.ITEM_USED.get(this));
        }
        if (!level.isClientSide) {
            drinker.addEffect(effect());
        }
        drinker.gameEvent(GameEvent.DRINK);
        if (drinker.hasInfiniteMaterials()) {
            return stack;
        }
        ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
        if (drinker instanceof Player player) {
            return ItemUtils.createFilledResult(stack, player, bottle);
        }
        stack.shrink(1);
        return stack.isEmpty() ? bottle : stack;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return DRINK_TICKS;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        PotionContents.addPotionTooltip(List.of(effect()), lines::add, 1, context.tickRate());
    }
}
