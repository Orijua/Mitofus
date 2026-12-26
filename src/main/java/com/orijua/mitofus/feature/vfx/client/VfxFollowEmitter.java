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
 * setting, until the entity is gone or the layer's duration ends. The layer's {@code points} are spread along what the entity
 * flew in the tick, so a fast arrow leaves a line instead of a dot every few blocks. It shows flight only: an arrow stuck in a
 * block emits nothing. It draws nothing itself.
 */
final class VfxFollowEmitter extends NoRenderParticle {
    /** The squared distance flown in a tick below which the entity is at rest. */
    private static final double AT_REST = 1.0E-4;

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
        double dx = entity.getX() - entity.xo;
        double dy = entity.getY() - entity.yo;
        double dz = entity.getZ() - entity.zo;
        if (dx * dx + dy * dy + dz * dz < AT_REST) {
            return;
        }
        for (int point = 0; point < layer.points(); point++) {
            double back = VfxRules.stepBack(point, layer.points());
            emit(entity.getX() - dx * back, entity.getY() + entity.getBbHeight() / 2 + layer.offsetY() - dy * back, entity.getZ() - dz * back);
        }
    }

    private void emit(double atX, double atY, double atZ) {
        int count = VfxRules.scaledCount(layer.count(), layer.essentialCount(), layer.secondary(), VfxSettings.intensity(), visible,
                random.nextDouble());
        for (int i = 0; i < count; i++) {
            level.addParticle(particle,
                    atX + random.nextGaussian() * layer.spread().get(0),
                    atY + random.nextGaussian() * layer.spread().get(1),
                    atZ + random.nextGaussian() * layer.spread().get(2),
                    random.nextGaussian() * layer.speed(), random.nextGaussian() * layer.speed(), random.nextGaussian() * layer.speed());
        }
    }
}
