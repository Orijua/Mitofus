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

import com.orijua.mitofus.core.registry.ModParticles;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Client side of the Mitofus particle types: their motion, and the trail strips the trail layers draw with. */
public final class VfxParticles {
    private static final Map<ResourceLocation, SpriteSet> TRAIL_SPRITES = new HashMap<>();

    private VfxParticles() {
    }

    public static void register(RegisterParticleProvidersEvent event) {
        sprite(event, ModParticles.STEEL_SPARK.get(), VfxSpriteParticle.Motion.SPARK);
        sprite(event, ModParticles.FIRE_EMBER.get(), VfxSpriteParticle.Motion.EMBER);
        sprite(event, ModParticles.STEEL_IMPACT.get(), VfxSpriteParticle.Motion.IMPACT);
        sprite(event, ModParticles.FIRE_IMPACT.get(), VfxSpriteParticle.Motion.IMPACT);
        trail(event, ModParticles.TRAIL_STEEL.getId(), ModParticles.TRAIL_STEEL.get());
        trail(event, ModParticles.TRAIL_FIRE.getId(), ModParticles.TRAIL_FIRE.get());
    }

    private static void sprite(RegisterParticleProvidersEvent event, SimpleParticleType type, VfxSpriteParticle.Motion motion) {
        event.registerSpriteSet(type, sprites -> (options, level, x, y, z, xd, yd, zd) ->
                new VfxSpriteParticle(level, x, y, z, xd, yd, zd, sprites, motion));
    }

    /** A trail type keeps its sprite set for the trail layers and never spawns a particle of its own. */
    private static void trail(RegisterParticleProvidersEvent event, ResourceLocation id, SimpleParticleType type) {
        event.registerSpriteSet(type, sprites -> {
            TRAIL_SPRITES.put(id, sprites);
            return (ParticleProvider<SimpleParticleType>) (options, level, x, y, z, xd, yd, zd) -> null;
        });
    }

    /** The strip sprite set of a trail texture, if it is a known trail type. */
    public static Optional<SpriteSet> trailSprites(ResourceLocation texture) {
        return Optional.ofNullable(TRAIL_SPRITES.get(texture));
    }
}
