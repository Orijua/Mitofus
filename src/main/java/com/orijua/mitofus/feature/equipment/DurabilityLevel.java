package com.orijua.mitofus.feature.equipment;

import net.minecraft.world.item.ItemStack;

/** How close a piece is to wearing out, from its real durability left. It only reads: wear and repair do not depend on it. */
public enum DurabilityLevel {
    /** Nothing to warn about, also for what has no durability, cannot break or cannot be read. */
    NONE,
    LOW,
    CRITICAL;

    private static final int LOW_PERCENT = 25;
    private static final int CRITICAL_PERCENT = 10;

    /** Always asks the stack for its maximum: a garment's comes from the data and can change under it. */
    public static DurabilityLevel of(ItemStack stack) {
        return stack.isDamageableItem() ? of(stack.getDamageValue(), stack.getMaxDamage()) : NONE;
    }

    /** Exactly at a limit counts as reached. Wear above the maximum is a piece with nothing left. */
    static DurabilityLevel of(int damage, int max) {
        if (max <= 0 || damage <= 0) {
            return NONE;
        }
        long left = Math.max(0, max - damage) * 100L;
        if (left <= (long) max * CRITICAL_PERCENT) {
            return CRITICAL;
        }
        return left <= (long) max * LOW_PERCENT ? LOW : NONE;
    }
}
