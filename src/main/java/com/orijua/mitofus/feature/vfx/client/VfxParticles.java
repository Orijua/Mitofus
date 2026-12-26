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
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

import net.neoforged.neoforge.registries.DeferredHolder;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Client side of the Mitofus particle types: their motion, and the trail strips the trail layers draw with. */
public final class VfxParticles {
    private static final Map<ResourceLocation, SpriteSet> TRAIL_SPRITES = new HashMap<>();

    private VfxParticles() {
    }

    public static void register(RegisterParticleProvidersEvent event) {
        // Brightness follows the art rules: sparks, fire, lightning, light and magic glow; drops and earth take world light.
        sprite(event, ModParticles.STEEL_SPARK.get(), VfxSpriteParticle.Motion.SPARK, true);
        sprite(event, ModParticles.CLAW_MARKS.get(), VfxSpriteParticle.Motion.CLAWS, true);
        sprite(event, ModParticles.FIRE_EMBER.get(), VfxSpriteParticle.Motion.EMBER, true);
        sprite(event, ModParticles.WATER_DROP.get(), VfxSpriteParticle.Motion.DROP, false);
        sprite(event, ModParticles.LIGHTNING_SPARK.get(), VfxSpriteParticle.Motion.SPARK, true);
        sprite(event, ModParticles.EARTH_GRIT.get(), VfxSpriteParticle.Motion.DROP, false);
        // Petals fall slowly, each keeping one of its sprites, and take world light.
        sprite(event, ModParticles.ALMOND_PETAL.get(), VfxSpriteParticle.Motion.DRIFT, false);
        sprite(event, ModParticles.LIGHT_MOTE.get(), VfxSpriteParticle.Motion.EMBER, true);
        sprite(event, ModParticles.SHADOW_WISP.get(), VfxSpriteParticle.Motion.EMBER, true);
        // Form aura sprites: flames and bubbles rise, arcs and glints flicker in place, rocks hover, smoke drifts unlit.
        sprite(event, ModParticles.AURA_FLAME.get(), VfxSpriteParticle.Motion.EMBER, true);
        sprite(event, ModParticles.AURA_BUBBLE.get(), VfxSpriteParticle.Motion.EMBER, false);
        sprite(event, ModParticles.AURA_ARC.get(), VfxSpriteParticle.Motion.FLICKER, true);
        sprite(event, ModParticles.AURA_ROCK.get(), VfxSpriteParticle.Motion.HOVER, false);
        sprite(event, ModParticles.AURA_GLINT.get(), VfxSpriteParticle.Motion.FLICKER, true);
        sprite(event, ModParticles.AURA_SMOKE.get(), VfxSpriteParticle.Motion.HOVER, false);
        // The matchup marks glow so a strong or weak hit reads by night too.
        sprite(event, ModParticles.MATCHUP_STRONG.get(), VfxSpriteParticle.Motion.RISE, true);
        sprite(event, ModParticles.MATCHUP_WEAK.get(), VfxSpriteParticle.Motion.SINK, true);
        status(event, ModParticles.STATUS_BLOOD.get(), VfxSpriteParticle.Motion.DROP, false);
        status(event, ModParticles.STATUS_EMBER.get(), VfxSpriteParticle.Motion.EMBER, true);
        status(event, ModParticles.STATUS_WISP.get(), VfxSpriteParticle.Motion.EMBER, true);
        status(event, ModParticles.STATUS_STAR.get(), VfxSpriteParticle.Motion.STAR, true);
        status(event, ModParticles.STATUS_SLOW.get(), VfxSpriteParticle.Motion.DROP, false);
        status(event, ModParticles.STATUS_DULL.get(), VfxSpriteParticle.Motion.DROP, false);
        sprite(event, ModParticles.SAND_GRAIN.get(), VfxSpriteParticle.Motion.GRAIN, false);
        sprite(event, ModParticles.HEATHER_EMBER.get(), VfxSpriteParticle.Motion.EMBER, true);
        sprite(event, ModParticles.BELL_RING.get(), VfxSpriteParticle.Motion.RING, true);
        sprite(event, ModParticles.LAPIS_SPARKLE.get(), VfxSpriteParticle.Motion.STAR, true);
        for (var ground : List.of(ModParticles.GROUND_CIRCLE, ModParticles.SHOCKWAVE)) {
            event.registerSpriteSet(ground.get(), sprites -> (options, level, x, y, z, xd, yd, zd) ->
                    new GroundParticle(level, x, y, z, options, sprites));
        }
        for (DeferredHolder<ParticleType<?>, SimpleParticleType> impact : List.of(ModParticles.STEEL_IMPACT, ModParticles.FIRE_IMPACT,
                ModParticles.WATER_IMPACT, ModParticles.LIGHTNING_IMPACT, ModParticles.EARTH_IMPACT, ModParticles.LIGHT_IMPACT,
                ModParticles.SHADOW_IMPACT)) {
            sprite(event, impact.get(), VfxSpriteParticle.Motion.IMPACT, true);
        }
        for (DeferredHolder<ParticleType<?>, SimpleParticleType> trail : List.of(ModParticles.TRAIL_STEEL, ModParticles.TRAIL_FIRE,
                ModParticles.TRAIL_WATER, ModParticles.TRAIL_LIGHTNING, ModParticles.TRAIL_EARTH, ModParticles.TRAIL_LIGHT,
                ModParticles.TRAIL_SHADOW, ModParticles.SLASH_TIDE, ModParticles.SLASH_ABYSS, ModParticles.SLASH_RADIANT,
                ModParticles.SLASH_SHADOW)) {
            trail(event, trail.getId(), trail.get());
        }
    }

    private static void sprite(RegisterParticleProvidersEvent event, SimpleParticleType type, VfxSpriteParticle.Motion motion, boolean bright) {
        event.registerSpriteSet(type, sprites -> (options, level, x, y, z, xd, yd, zd) ->
                new VfxSpriteParticle(level, x, y, z, xd, yd, zd, sprites, motion, bright));
    }

    /**
     * A status particle: vanilla spawns it on entities with the effect, with a velocity meant for the potion swirl, so the
     * velocity is ignored. The intensity setting thins it out (Off: none), as for every other Mitofus particle.
     */
    private static void status(RegisterParticleProvidersEvent event, SimpleParticleType type, VfxSpriteParticle.Motion motion, boolean bright) {
        event.registerSpriteSet(type, sprites -> (options, level, x, y, z, xd, yd, zd) ->
                level.random.nextDouble() < Math.min(1.0, VfxSettings.intensity().factor())
                        ? new VfxSpriteParticle(level, x, y, z, 0, 0, 0, sprites, motion, bright) : null);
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
