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

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.orijua.mitofus.feature.vfx.GroundParticleOptions;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * A flat sprite lying just above the ground, tinted with the element colour: its radius grows over its life and it fades
 * out in steps over the last quarter. Glows in the dark. Holds still during hit-stop like the other Mitofus particles.
 */
final class GroundParticle extends TextureSheetParticle {
    /** Lifted a little over the ground so it does not flicker with the blocks. */
    private static final float LIFT = 0.03f;

    private final SpriteSet sprites;
    private final float from;
    private final float to;

    GroundParticle(ClientLevel level, double x, double y, double z, GroundParticleOptions options, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.from = options.from();
        this.to = options.to();
        this.lifetime = options.life();
        this.gravity = 0;
        this.hasPhysics = false;
        this.xd = 0;
        this.yd = 0;
        this.zd = 0;
        this.rCol = (options.color() >> 16 & 0xFF) / 255f;
        this.gCol = (options.color() >> 8 & 0xFF) / 255f;
        this.bCol = (options.color() & 0xFF) / 255f;
        setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        if (VfxImpact.frozen()) {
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
    public void render(VertexConsumer buffer, Camera camera, float partialTick) {
        float life = Math.min(1f, (age + partialTick) / lifetime);
        float radius = from + (to - from) * life;
        // Stepped fade, as the effect art uses stepped alpha.
        alpha = life < 0.75f ? 1f : Math.max(0f, (float) Math.ceil((1f - life) / 0.25f * 4f) / 4f);
        Vec3 eye = camera.getPosition();
        float px = (float) (Mth.lerp(partialTick, xo, x) - eye.x());
        float py = (float) (Mth.lerp(partialTick, yo, y) - eye.y()) + LIFT;
        float pz = (float) (Mth.lerp(partialTick, zo, z) - eye.z());
        float u0 = getU0();
        float u1 = getU1();
        float v0 = getV0();
        float v1 = getV1();
        int light = getLightColor(partialTick);
        // Both faces, so it shows from above and from below.
        vertex(buffer, px - radius, py, pz - radius, u0, v0, light);
        vertex(buffer, px - radius, py, pz + radius, u0, v1, light);
        vertex(buffer, px + radius, py, pz + radius, u1, v1, light);
        vertex(buffer, px + radius, py, pz - radius, u1, v0, light);
        vertex(buffer, px + radius, py, pz - radius, u1, v0, light);
        vertex(buffer, px + radius, py, pz + radius, u1, v1, light);
        vertex(buffer, px - radius, py, pz + radius, u0, v1, light);
        vertex(buffer, px - radius, py, pz - radius, u0, v0, light);
    }

    private void vertex(VertexConsumer buffer, float x, float y, float z, float u, float v, int light) {
        buffer.addVertex(x, y, z).setUv(u, v).setColor(rCol, gCol, bCol, alpha).setLight(light);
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
