/*
 * SPDX-License-Identifier: MPL-2.0
 * Copyright (c) 2026 Orijua
 *
 * This Source Code Form is subject to the terms of the
 * Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file,
 * You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.orijua.mitofus.core.registry;

import com.orijua.mitofus.Mitofus;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Mitofus particle types. Their sprites are in {@code assets/mitofus/particles/<id>.json}; their client behaviour is set
 * in feature/vfx/client/VfxParticles. Visual cues name them like any particle.
 */
public final class ModParticles {
    public static final DeferredRegister<ParticleType<?>> PARTICLE_TYPES = DeferredRegister.create(Registries.PARTICLE_TYPE, Mitofus.MODID);

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> STEEL_SPARK = simple("steel_spark");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CLAW_MARKS = simple("claw_marks");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FIRE_EMBER = simple("fire_ember");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> STEEL_IMPACT = simple("steel_impact");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FIRE_IMPACT = simple("fire_impact");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> WATER_DROP = simple("water_drop");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> LIGHTNING_SPARK = simple("lightning_spark");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> EARTH_GRIT = simple("earth_grit");
    /** Petals of the Almond Staff in blossom. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> ALMOND_PETAL = simple("almond_petal");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> LIGHT_MOTE = simple("light_mote");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SHADOW_WISP = simple("shadow_wisp");
    /** Second sprite of the form auras (form level 60 and up), one per element. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> AURA_FLAME = simple("aura_flame");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> AURA_BUBBLE = simple("aura_bubble");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> AURA_ARC = simple("aura_arc");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> AURA_ROCK = simple("aura_rock");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> AURA_GLINT = simple("aura_glint");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> AURA_SMOKE = simple("aura_smoke");
    /** Flat on the ground, tinted by the cue: the circle under a transforming player and the shockwave of its burst. */
    public static final DeferredHolder<ParticleType<?>, ParticleType<com.orijua.mitofus.feature.vfx.GroundParticleOptions>> GROUND_CIRCLE =
            ground("ground_circle");
    public static final DeferredHolder<ParticleType<?>, ParticleType<com.orijua.mitofus.feature.vfx.GroundParticleOptions>> SHOCKWAVE =
            ground("shockwave");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> WATER_IMPACT = simple("water_impact");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> LIGHTNING_IMPACT = simple("lightning_impact");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> EARTH_IMPACT = simple("earth_impact");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> LIGHT_IMPACT = simple("light_impact");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SHADOW_IMPACT = simple("shadow_impact");
    /**
     * Status particles: the particle a Mitofus mob effect gives, which vanilla shows on every entity that has the effect.
     * They ignore the velocity vanilla passes to effect particles and move on their own.
     */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> STATUS_BLOOD = simple("status_blood");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> STATUS_EMBER = simple("status_ember");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> STATUS_WISP = simple("status_wisp");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> STATUS_STAR = simple("status_star");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> STATUS_SLOW = simple("status_slow");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> STATUS_DULL = simple("status_dull");
    /** The elemental matchup marks: a strong hit rises over its target, a weak one sinks. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> MATCHUP_STRONG = simple("matchup_strong");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> MATCHUP_WEAK = simple("matchup_weak");
    /** Signature weapon procs (art batch 9): Dry Amber Sword, Black Heather Steel, Bell Mace and Taifa Rodela. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SAND_GRAIN = simple("sand_grain");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> HEATHER_EMBER = simple("heather_ember");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> BELL_RING = simple("bell_ring");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> LAPIS_SPARKLE = simple("lapis_sparkle");
    /** Slash trail strips: never spawned as particles; a cue's trail layer draws with their sprite. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> TRAIL_STEEL = simple("trail_steel");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> TRAIL_FIRE = simple("trail_fire");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> TRAIL_WATER = simple("trail_water");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> TRAIL_LIGHTNING = simple("trail_lightning");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> TRAIL_EARTH = simple("trail_earth");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> TRAIL_LIGHT = simple("trail_light");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> TRAIL_SHADOW = simple("trail_shadow");
    /** Drawn slashes of the form cuts: the sprite is a sheet with the frames of the whole cut, one under another. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SLASH_TIDE = simple("slash_tide");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SLASH_ABYSS = simple("slash_abyss");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SLASH_RADIANT = simple("slash_radiant");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> SLASH_SHADOW = simple("slash_shadow");

    private ModParticles() {
    }

    private static DeferredHolder<ParticleType<?>, SimpleParticleType> simple(String name) {
        return PARTICLE_TYPES.register(name, () -> new SimpleParticleType(false));
    }

    private static DeferredHolder<ParticleType<?>, ParticleType<com.orijua.mitofus.feature.vfx.GroundParticleOptions>> ground(String name) {
        return PARTICLE_TYPES.register(name, () -> new ParticleType<com.orijua.mitofus.feature.vfx.GroundParticleOptions>(false) {
            @Override
            public com.mojang.serialization.MapCodec<com.orijua.mitofus.feature.vfx.GroundParticleOptions> codec() {
                return com.orijua.mitofus.feature.vfx.GroundParticleOptions.codec(this);
            }

            @Override
            public net.minecraft.network.codec.StreamCodec<? super net.minecraft.network.RegistryFriendlyByteBuf,
                    com.orijua.mitofus.feature.vfx.GroundParticleOptions> streamCodec() {
                return com.orijua.mitofus.feature.vfx.GroundParticleOptions.streamCodec(this);
            }
        });
    }
}
