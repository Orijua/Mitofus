package com.orijua.mitofus.feature.weapon;

import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;

/** A sword that ages with the blows it lands and can be waxed with a honeycomb (see {@link Aging}). */
public class AgingSwordItem extends SwordItem {
    public AgingSwordItem(Tier tier, Properties properties) {
        super(tier, properties);
    }

    @Override
    public boolean overrideOtherStackedOnMe(ItemStack stack, ItemStack other, Slot slot, ClickAction action, Player player, SlotAccess access) {
        return Aging.tryWax(stack, other, action, player);
    }
}
