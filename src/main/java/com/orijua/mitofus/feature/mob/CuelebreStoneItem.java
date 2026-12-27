package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.CuelebreBalance;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;

/**
 * The Cuélebre's Stone: used, it takes away every harmful effect and heals a little, and then rests. It is never used up. The
 * rest belongs to the player and the kind of item, so carrying several does not shorten it. The numbers are the {@code defeat}
 * part of {@code cuelebre/default.json}.
 */
public class CuelebreStoneItem extends Item {
    public static final ResourceLocation USE_CUE = Mitofus.id("cuelebre/stone");

    public CuelebreStoneItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stone = player.getItemInHand(hand);
        List<Holder<MobEffect>> harmful = player.getActiveEffects().stream().map(MobEffectInstance::getEffect)
                .filter(effect -> effect.value().getCategory() == MobEffectCategory.HARMFUL).toList();
        if (harmful.isEmpty() && player.getHealth() >= player.getMaxHealth()) {
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.mitofus.cuelebre_stone_not_needed"), true);
            }
            return InteractionResultHolder.fail(stone);
        }
        if (!level.isClientSide) {
            CuelebreBalance.Defeat balance = CuelebreBalance.current().defeat();
            harmful.forEach(player::removeEffect);
            player.heal((float) balance.stoneHeal());
            player.getCooldowns().addCooldown(this, balance.stoneRestSeconds() * 20);
            if (player instanceof ServerPlayer serverPlayer) {
                VfxEvents.on(serverPlayer, USE_CUE, serverPlayer);
            }
        }
        return InteractionResultHolder.sidedSuccess(stone, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        CuelebreBalance.Defeat balance = CuelebreBalance.current().defeat();
        tooltip.add(Component.translatable(getDescriptionId() + ".effect", String.format("%.0f", balance.stoneHeal() / 2),
                balance.stoneRestSeconds()).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
    }
}
