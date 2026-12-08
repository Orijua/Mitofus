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

import com.orijua.mitofus.feature.vfx.VfxCue;
import com.orijua.mitofus.feature.vfx.VfxRules;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.NoRenderParticle;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.Entity;

/**
 * Follows a moving entity (a projectile) and emits a follow layer's particle on it every tick, scaled by the intensity
 * setting, until the entity is gone or the layer's duration ends. It draws nothing itself.
 */
final class VfxFollowEmitter extends NoRenderParticle {
    private final Entity entity;
    private final VfxCue.Layer layer;
    private final ParticleOptions particle;
    private final boolean visible;

    VfxFollowEmitter(ClientLevel level, Entity entity, VfxCue.Layer layer, boolean visible) {
        super(level, entity.getX(), entity.getY(), entity.getZ());
        this.entity = entity;
        this.layer = layer;
        this.particle = layer.particle().orElseThrow();
        this.visible = visible;
        this.lifetime = layer.duration();
    }

    @Override
    public void tick() {
        if (VfxImpact.frozen()) {
            return;
        }
        if (age++ >= lifetime || entity.isRemoved()) {
            remove();
            return;
        }
        int count = VfxRules.scaledCount(layer.count(), layer.essentialCount(), layer.secondary(), VfxSettings.intensity(), visible,
                random.nextDouble());
        double centreY = entity.getY() + entity.getBbHeight() / 2 + layer.offsetY();
        for (int i = 0; i < count; i++) {
            level.addParticle(particle,
                    entity.getX() + random.nextGaussian() * layer.spread().get(0),
                    centreY + random.nextGaussian() * layer.spread().get(1),
                    entity.getZ() + random.nextGaussian() * layer.spread().get(2),
                    random.nextGaussian() * layer.speed(), random.nextGaussian() * layer.speed(), random.nextGaussian() * layer.speed());
        }
    }
}
