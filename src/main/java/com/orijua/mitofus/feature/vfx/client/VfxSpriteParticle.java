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
import net.minecraft.world.entity.Entity;

/** A Mitofus sprite particle: its frames play once over its life, and it moves and lights up as its kind says. */
public final class VfxSpriteParticle extends TextureSheetParticle {
    /** How a particle moves and how long it lives. */
    public enum Motion {
        /** Flies out fast, slows down and falls a little. */
        SPARK,
        /** Drifts and rises, flickering. */
        EMBER,
        /** Stays where it appears: a short flash. */
        IMPACT,
        /** An impact as wide as the claws of a big creature: the claw marks. */
        CLAWS,
        /** Falls like a drop or a chip of stone. */
        DROP,
        /** Falls like {@link #DROP}, keeping one frame picked at random: grains of sand. */
        GRAIN,
        /** Floats slowly upwards and lingers: rocks and smoke of the form auras. */
        HOVER,
        /** A very short flash in place, smaller than an impact: arcs and glints of the form auras. */
        FLICKER,
        /** Rises slowly and twinkles: the stun stars. */
        STAR,
        /** A mark that rises straight up and lingers: the strong-hit chevrons. */
        RISE,
        /** A mark that sinks slowly and lingers: the weak-hit chevron. */
        SINK,
        /** A larger flash that stays a little longer than an impact, so a stun reads at a glance: the bell ring. */
        RING,
        /** Falls slowly and drifts, keeping one sprite picked at random: the almond petals. */
        DRIFT
    }

    private final SpriteSet sprites;
    private final boolean bright;
    /** Keeps the sprite picked when it appeared instead of playing the frames over its life. */
    private final boolean randomSprite;
    /** Whom a mark that stays in place moves with, or null. */
    private Entity carrier;

    /** @param bright glows in the dark (sparks, fire, lightning, light, magic); otherwise it takes world light (drops, earth) */
    VfxSpriteParticle(ClientLevel level, double x, double y, double z, double xd, double yd, double zd, SpriteSet sprites, Motion motion,
                      boolean bright) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.bright = bright;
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
            case DROP, GRAIN -> {
                lifetime = 10 + random.nextInt(5);
                gravity = 1.0f;
                friction = 0.95f;
                quadSize = 0.1f;
            }
            case HOVER -> {
                lifetime = 18 + random.nextInt(6);
                gravity = -0.01f;
                friction = 0.85f;
                quadSize = 0.1f;
            }
            case FLICKER -> {
                lifetime = 3 + random.nextInt(2);
                gravity = 0f;
                friction = 1f;
                quadSize = 0.14f;
                this.xd = 0;
                this.yd = 0;
                this.zd = 0;
                hasPhysics = false;
            }
            case STAR -> {
                lifetime = 14 + random.nextInt(5);
                gravity = -0.015f;
                friction = 0.9f;
                quadSize = 0.1f;
            }
            case RISE, SINK -> {
                lifetime = 14;
                gravity = motion == Motion.RISE ? -0.04f : 0.02f;
                friction = 0.9f;
                quadSize = 0.25f;
                this.xd = 0;
                this.yd = 0;
                this.zd = 0;
                hasPhysics = false;
            }
            case DRIFT -> {
                lifetime = 20 + random.nextInt(8);
                gravity = 0.05f;
                friction = 0.92f;
                quadSize = 0.1f;
            }
            case RING -> {
                lifetime = 10;
                gravity = 0f;
                friction = 1f;
                quadSize = 0.6f;
                this.xd = 0;
                this.yd = 0;
                this.zd = 0;
                hasPhysics = false;
            }
            case IMPACT, CLAWS -> {
                lifetime = motion == Motion.CLAWS ? 7 : 6;
                gravity = 0f;
                friction = 1f;
                quadSize = motion == Motion.CLAWS ? 0.7f : 0.3f;
                this.xd = 0;
                this.yd = 0;
                this.zd = 0;
                hasPhysics = false;
            }
        }
        randomSprite = motion == Motion.DRIFT || motion == Motion.GRAIN;
        if (randomSprite) {
            pickSprite(sprites);
        } else {
            setSpriteFromAge(sprites);
        }
    }

    /** Moves this mark with {@code entity} from now on; particles that fly or fall on their own are left alone. */
    void carriedBy(Entity entity) {
        if (!hasPhysics) {
            carrier = entity;
        }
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
        if (carrier != null && !carrier.isRemoved()) {
            move(carrier.getX() - carrier.xo, carrier.getY() - carrier.yo, carrier.getZ() - carrier.zo);
        }
        if (!removed && !randomSprite) {
            setSpriteFromAge(sprites);
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    @Override
    protected int getLightColor(float partialTick) {
        return bright ? LightTexture.FULL_BRIGHT : super.getLightColor(partialTick);
    }
}
