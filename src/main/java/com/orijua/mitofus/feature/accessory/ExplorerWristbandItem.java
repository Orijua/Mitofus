package com.orijua.mitofus.feature.accessory;

import com.orijua.mitofus.core.config.ExplorerWristbandBalance;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.ItemAttributeModifiers;

import java.util.List;

/** The explorer's wristband: worn in the Curios bracelet slot (item tag {@code curios:bracelet}); the effect is in {@link ExplorerWristband}. */
public class ExplorerWristbandItem extends Item {
    public ExplorerWristbandItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        ExplorerWristbandBalance balance = ExplorerWristbandBalance.current();
        tooltip.add(Component.translatable("item.mitofus.explorer_wristband.desc",
                MobEffects.MOVEMENT_SPEED.value().getDisplayName(), Component.translatable("enchantment.level." + balance.speedLevel()),
                balance.speedSeconds(), balance.cooldownSeconds(), balance.minHostiles(),
                ItemAttributeModifiers.ATTRIBUTE_MODIFIER_FORMAT.format(balance.hostileRadius())).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.mitofus.explorer_wristband.slot").withStyle(ChatFormatting.DARK_GRAY));
    }
}
