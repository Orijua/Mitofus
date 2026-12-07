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

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/**
 * The visual cues an effect names, by moment, e.g. {"cast": "mitofus:flame_slash", "hit": "mitofus:impact"}. A cue is a
 * client resource ({@code assets/<namespace>/vfx/<path>.json}); the server only sends its ID. {@code cast} plays once per
 * cast, even when nothing is hit; without it the effect type's default cue plays. {@code hit} plays on each target whose
 * hit the server confirmed; without it nothing plays on hits.
 */
public record Vfx(Optional<ResourceLocation> cast, Optional<ResourceLocation> hit) {
    public static final Codec<Vfx> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.optionalFieldOf("cast").forGetter(Vfx::cast),
            ResourceLocation.CODEC.optionalFieldOf("hit").forGetter(Vfx::hit)
    ).apply(instance, Vfx::new));

    public static Vfx ofCast(ResourceLocation cast) {
        return new Vfx(Optional.of(cast), Optional.empty());
    }
}
