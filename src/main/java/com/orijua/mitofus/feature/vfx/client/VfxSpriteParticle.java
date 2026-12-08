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

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;

/** A Mitofus sprite particle: its frames play once over its life, it glows in the dark, and it moves as its kind says. */
public final class VfxSpriteParticle extends TextureSheetParticle {
    /** How a particle moves and how long it lives. */
    public enum Motion {
        /** Flies out fast, slows down and falls a little. */
        SPARK,
        /** Drifts and rises, flickering. */
        EMBER,
        /** Stays where it appears: a short flash. */
        IMPACT
    }

    private final SpriteSet sprites;

    VfxSpriteParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites, Motion motion) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.xd = xd;
        this.yd = yd;
        this.zd = zd;
        switch (motion) {
            case SPARK -> {
                lifetime = 6 + random.nextInt(3);
                gravity = 0.5f;
                friction = 0.8f;
                quadSize = 0.12f;
            }
            case EMBER -> {
                lifetime = 12 + random.nextInt(5);
                gravity = -0.03f;
                friction = 0.9f;
                quadSize = 0.1f;
                this.yd += 0.02;
            }
            case IMPACT -> {
                lifetime = 6;
                gravity = 0f;
                friction = 1f;
                quadSize = 0.3f;
                this.xd = 0;
                this.yd = 0;
                this.zd = 0;
                hasPhysics = false;
            }
        }
        setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        if (VfxImpact.frozen()) {
            // Simulated hit-stop: hold still, with no leftover interpolation.
            xo = x;
            yo = y;
            zo = z;
            return;
        }
        super.tick();
        if (!removed) {
            setSpriteFromAge(sprites);
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    protected int getLightColor(float partialTick) {
        return LightTexture.FULL_BRIGHT;
    }
}
