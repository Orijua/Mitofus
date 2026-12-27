package com.orijua.mitofus.feature.equipment;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The ordinary iron sword: its rating gives it numbers of its own (in {@link com.orijua.mitofus.core.config.SwordRarityBalance}).
 * No other sword is included.
 */
public final class SwordRarity {
    private SwordRarity() {
    }

    public static boolean appliesTo(ItemStack stack) {
        return stack.is(Items.IRON_SWORD);
    }
}
