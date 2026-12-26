/*
 * SPDX-License-Identifier: MPL-2.0
 * Copyright (c) 2026 Orijua
 *
 * This Source Code Form is subject to the terms of the
 * Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file,
 * You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.orijua.mitofus.feature.vfx;

import com.orijua.mitofus.Mitofus;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * How heavy a melee weapon looks when it hits: an item tag {@code mitofus:hit_weight/<name>} and the cue of the same name.
 * Only looks and sound; damage and knockback do not read it.
 */
public enum HitWeight {
    // Heaviest first: a weapon in two tags uses the heavier one.
    HEAVY("heavy"), MEDIUM("medium"), LIGHT("light");

    private final TagKey<Item> tag;
    private final ResourceLocation cue;

    HitWeight(String name) {
        cue = Mitofus.id("hit_weight/" + name);
        tag = ItemTags.create(cue);
    }

    public TagKey<Item> tag() {
        return tag;
    }

    public ResourceLocation cue() {
        return cue;
    }

    /** The weight of a weapon; none for fists, tools and anything else outside the tags. */
    public static Optional<HitWeight> of(ItemStack weapon) {
        for (HitWeight weight : values()) {
            if (weapon.is(weight.tag)) {
                return Optional.of(weight);
            }
        }
        return Optional.empty();
    }
}
