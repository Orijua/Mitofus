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
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FIRE_EMBER = simple("fire_ember");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> STEEL_IMPACT = simple("steel_impact");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> FIRE_IMPACT = simple("fire_impact");
    /** Slash trail strips: never spawned as particles; a cue's trail layer draws with their sprite. */
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> TRAIL_STEEL = simple("trail_steel");
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> TRAIL_FIRE = simple("trail_fire");

    private ModParticles() {
    }

    private static DeferredHolder<ParticleType<?>, SimpleParticleType> simple(String name) {
        return PARTICLE_TYPES.register(name, () -> new SimpleParticleType(false));
    }
}
