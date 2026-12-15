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
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * A flat particle lying on the ground (the circle under a transforming player, a shockwave): tinted with {@code color}
 * (RGB, the element's colour), its radius grows from {@code from} to {@code to} blocks over {@code life} ticks and it
 * fades out at the end. Written in a cue as {@code {"type": "mitofus:ground_circle", "color": ..., "from": ..., "to": ..., "life": ...}}.
 * With {@code "fit_reach": true}, {@code from} and {@code to} are fractions of the event's reach instead of blocks, so the
 * circle follows the real size the server used (a boss's ground zone of tunable radius); the client resolves it with
 * {@link #fitted} before drawing.
 */
public record GroundParticleOptions(ParticleType<GroundParticleOptions> type, int color, float from, float to, int life,
                                    boolean fitReach) implements ParticleOptions {
    /** A circle sized in blocks. */
    public GroundParticleOptions(ParticleType<GroundParticleOptions> type, int color, float from, float to, int life) {
        this(type, color, from, to, life, false);
    }

    /** The largest circle drawn, in blocks, however large the reach. */
    public static final float MAX_FITTED = 32f;

    /** These options with {@code from} and {@code to} in blocks for an event of {@code reach}, when they are fractions of it. */
    public GroundParticleOptions fitted(double reach) {
        if (!fitReach) {
            return this;
        }
        return new GroundParticleOptions(type, color, Math.min(MAX_FITTED, (float) (from * reach)), Math.min(MAX_FITTED, (float) (to * reach)),
                life, false);
    }

    public static MapCodec<GroundParticleOptions> codec(ParticleType<GroundParticleOptions> type) {
        return RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.intRange(0, 0xFFFFFF).optionalFieldOf("color", 0xFFFFFF).forGetter(GroundParticleOptions::color),
                Codec.floatRange(0.1f, 16).optionalFieldOf("from", 0.5f).forGetter(GroundParticleOptions::from),
                Codec.floatRange(0.1f, 16).optionalFieldOf("to", 2f).forGetter(GroundParticleOptions::to),
                Codec.intRange(1, 200).optionalFieldOf("life", 20).forGetter(GroundParticleOptions::life),
                Codec.BOOL.optionalFieldOf("fit_reach", false).forGetter(GroundParticleOptions::fitReach)
        ).apply(instance, (color, from, to, life, fitReach) -> new GroundParticleOptions(type, color, from, to, life, fitReach)));
    }

    public static StreamCodec<RegistryFriendlyByteBuf, GroundParticleOptions> streamCodec(ParticleType<GroundParticleOptions> type) {
        return StreamCodec.composite(
                ByteBufCodecs.INT, GroundParticleOptions::color,
                ByteBufCodecs.FLOAT, GroundParticleOptions::from,
                ByteBufCodecs.FLOAT, GroundParticleOptions::to,
                ByteBufCodecs.VAR_INT, GroundParticleOptions::life,
                ByteBufCodecs.BOOL, GroundParticleOptions::fitReach,
                (color, from, to, life, fitReach) -> new GroundParticleOptions(type, color, from, to, life, fitReach));
    }

    @Override
    public ParticleType<?> getType() {
        return type;
    }
}
