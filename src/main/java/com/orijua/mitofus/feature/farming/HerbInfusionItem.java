package com.orijua.mitofus.feature.farming;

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

/**
 * A drink that gives a short Night Vision, for as long as {@link FarmingBalance} says. It is no food, so hunger does not matter.
 * Whoever already sees in the dark cannot drink it: nothing is used up and the effect they have stays as it is.
 */
public final class HerbInfusionItem extends Item {
    /** As long as a vanilla potion takes. */
    private static final int DRINK_TICKS = 32;

    public HerbInfusionItem(Properties properties) {
        super(properties);
    }

    private static MobEffectInstance effect() {
        return new MobEffectInstance(MobEffects.NIGHT_VISION, FarmingBalance.current().infusionNightVisionSeconds() * SharedConstants.TICKS_PER_SECOND);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return player.hasEffect(MobEffects.NIGHT_VISION)
                ? InteractionResultHolder.fail(player.getItemInHand(hand))
                : ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity drinker) {
        if (drinker.hasEffect(MobEffects.NIGHT_VISION)) {
            return stack; // it came from somewhere else while drinking
        }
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
