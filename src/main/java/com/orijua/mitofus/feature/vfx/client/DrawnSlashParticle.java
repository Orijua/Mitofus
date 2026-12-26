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
import com.orijua.mitofus.feature.vfx.VfxCue;
import com.orijua.mitofus.feature.vfx.VfxRules;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A slash drawn frame by frame (#692): the sheet holds the whole cut, from its first point to its last shreds, with the cut
 * running from left to right and its outer edge on top. The frames lie on a ribbon that leaves from near the weapon, touches
 * the reach and draws back. The ribbon sinks towards the caster, so it shows its face, not its edge, to the caster's eyes and
 * to the camera behind. The part behind a solid block is not drawn.
 */
final class DrawnSlashParticle extends Particle {
    private static final int SEGMENTS = 32;
    private static final int BANDS = 4;
    /** How much lower than its outer edge the inner edge is, in blocks. */
    private static final double SINK = 1.1;
    /** The inner edge never gets closer than this to the caster, in blocks. */
    private static final double CLEARANCE = 0.6;

    private final TextureAtlasSprite sheet;
    private final int duration;
    /** The ribbon's points along the cut, from the outer edge inwards. */
    private final Vec3[][] points = new Vec3[SEGMENTS + 1][BANDS + 1];
    /** Whether the segment that starts at each point can be drawn (both its ends in sight). */
    private final boolean[] clear = new boolean[SEGMENTS];
    /** The bands to draw: fewer when the settings trim the player's own trails in first person. */
    private final int bands;

    DrawnSlashParticle(ClientLevel level, Entity viewer, TextureAtlasSprite sheet, VfxCue.Layer layer, Vec3 origin,
                       double[] look, double reach, double arc, double inner) {
        super(level, origin.x, origin.y, origin.z);
        this.sheet = sheet;
        this.duration = layer.duration();
        this.lifetime = 2 * duration;
        this.gravity = 0;
        this.hasPhysics = false;
        this.bands = Math.max(1, (int) Math.round(BANDS * (1 - inner) / (1 - layer.inner())));

        Vec3 base = origin.add(0, layer.offsetY(), 0);
        double[][] directions = VfxRules.arcDirections(look[0], look[1], look[2], Math.max(arc, VfxRules.SLASH_MIN_ARC), layer.tilt(), SEGMENTS);
        boolean previous = false;
        for (int i = 0; i <= SEGMENTS; i++) {
            // arcDirections runs left to right; a plain slash moves right to left.
            double[] d = directions[layer.style() == VfxCue.TrailStyle.SLASH ? SEGMENTS - i : i];
            Vec3 direction = new Vec3(d[0], d[1], d[2]);
            double outer = reach * VfxRules.slashReach((double) i / SEGMENTS);
            double depth = Math.max(0, Math.min(outer - CLEARANCE, reach * (1 - layer.inner())));
            for (int band = 0; band <= BANDS; band++) {
                double in = (double) band / BANDS;
                points[i][band] = base.add(direction.scale(outer - depth * in)).subtract(0, SINK * in, 0);
            }
            boolean inSight = SlashTrailParticle.inSight(level, viewer, base, points[i][0]);
            if (i > 0) {
                clear[i - 1] = previous && inSight;
            }
            previous = inSight;
        }
        setBoundingBox(new AABB(origin, origin).inflate(reach + 1));
    }

    @Override
    public void tick() {
        if (VfxImpact.frozen()) {
            return;
        }
        if (age++ >= lifetime) {
            remove();
        }
    }

    @Override
    public void render(VertexConsumer buffer, Camera camera, float partialTicks) {
        int frame = VfxRules.slashFrame(age + (VfxImpact.frozen() ? 0 : partialTicks), duration);
        if (frame < 0) {
            return;
        }
        Vec3 camPos = camera.getPosition();
        for (int i = 0; i < SEGMENTS; i++) {
            if (!clear[i]) {
                continue;
            }
            float u0 = sheet.getU((float) i / SEGMENTS);
            float u1 = sheet.getU((i + 1f) / SEGMENTS);
            for (int band = 0; band < bands; band++) {
                float v0 = sheet.getV((frame + (float) band / BANDS) / VfxRules.SLASH_FRAMES);
                float v1 = sheet.getV((frame + (band + 1f) / BANDS) / VfxRules.SLASH_FRAMES);
                SlashTrailParticle.quad(buffer, camPos, points[i][band], points[i + 1][band], points[i + 1][band + 1], points[i][band + 1],
                        u0, u1, v0, v1);
            }
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }
}
