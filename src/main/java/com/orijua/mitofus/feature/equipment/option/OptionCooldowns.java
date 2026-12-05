package com.orijua.mitofus.feature.equipment.option;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** The rest of options that act now and then: the item cooldown of the held weapon, visible on the hotbar. */
final class OptionCooldowns {
    private OptionCooldowns() {
    }

    static boolean resting(ServerPlayer player) {
        ItemStack held = player.getMainHandItem();
        return !held.isEmpty() && player.getCooldowns().isOnCooldown(held.getItem());
    }

    static void rest(ServerPlayer player, int ticks) {
        ItemStack held = player.getMainHandItem();
        if (ticks > 0 && !held.isEmpty()) {
            player.getCooldowns().addCooldown(held.getItem(), ticks);
        }
    }
}
