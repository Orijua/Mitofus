/*
 * SPDX-License-Identifier: MPL-2.0
 * Copyright (c) 2026 Orijua
 *
 * This Source Code Form is subject to the terms of the
 * Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file,
 * You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.orijua.mitofus.feature.vfx.client;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;

/**
 * The short cast look of a held item, started by a cue with {@code held_look_ticks} (the Almond Staff blossoming). Client
 * only and purely visual: it lives in memory for a few ticks, never on the item, and ends early when the entity's main
 * hand holds another item, so it cannot show on anything else.
 */
public final class HeldLooks {
    private record Look(Level level, Item item, long until) {
    }

    private static final Map<Integer, Look> LOOKS = new HashMap<>();

    private HeldLooks() {
    }

    static void start(@Nullable Entity entity, int ticks) {
        if (!(entity instanceof LivingEntity living) || living.getMainHandItem().isEmpty()) {
            return;
        }
        long now = living.level().getGameTime();
        LOOKS.values().removeIf(look -> look.until <= now || look.level != living.level());
        LOOKS.put(living.getId(), new Look(living.level(), living.getMainHandItem().getItem(), now + ticks));
    }

    /** 1 while {@code stack} is the main-hand item of an entity whose cast look is on, else 0 (item property {@code mitofus:casting}). */
    public static float casting(ItemStack stack, @Nullable LivingEntity entity) {
        if (entity == null) {
            return 0f;
        }
        Look look = LOOKS.get(entity.getId());
        if (look == null) {
            return 0f;
        }
        ItemStack mainHand = entity.getMainHandItem();
        if (look.level != entity.level() || entity.level().getGameTime() >= look.until || !mainHand.is(look.item)) {
            LOOKS.remove(entity.getId());
            return 0f;
        }
        return mainHand == stack ? 1f : 0f;
    }
}
