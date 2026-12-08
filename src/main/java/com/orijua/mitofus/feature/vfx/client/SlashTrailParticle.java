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
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A slash trail: a ribbon drawn with a strip sprite (tail on the left of the strip, head on the right, outer edge on top)
 * between an inner and an outer radius around where the strike was cast. A sweep follows the arc of the cone the server
 * used; a thrust is a straight streak along the direction. The head advances over the layer's duration, then the tail
 * follows and the trail is gone. The part of the ribbon behind a solid block is not drawn. A ring is a level band around
 * where the action happened that expands to the reach (or closes in from it); it is not clipped, so it survives slopes.
 */
final class SlashTrailParticle extends Particle {
    private static final double THRUST_START = 0.25;
    private static final double THRUST_HALF_WIDTH = 0.12;
    private static final int RING_SEGMENTS = 48;
    /** Rings sample only the top rows of the strip (glint and light), repeated round the circle. */
    private static final float RING_ROWS = 3f / 8f;

    private final TextureAtlasSprite sprite;
    private final VfxCue.TrailStyle style;
    private final int duration;
    /** Sample points from the tail end to the head end: the outer and inner edge of the ribbon at each. */
    private final Vec3[] outer;
    private final Vec3[] inner;
    /** Whether the segment that ends at each sample can be drawn (both its ends in sight). */
    private final boolean[] clear;
    /** For rings: the centre, the reach and the band width as a fraction of it. */
    private final Vec3 centre;
    private final double reach;
    private final double band;

    SlashTrailParticle(ClientLevel level, Entity viewer, TextureAtlasSprite sprite, VfxCue.Layer layer, Vec3 origin,
                       double[] look, double reach, double arc, double innerFraction) {
        super(level, origin.x, origin.y, origin.z);
        this.sprite = sprite;
        this.style = layer.style();
        this.duration = layer.duration();
        this.lifetime = 2 * duration;
        this.gravity = 0;
        this.hasPhysics = false;
        Vec3 base = origin.add(0, layer.offsetY(), 0);
        this.centre = base;
        this.reach = reach;
        this.band = 1 - innerFraction;

        if (style.ring()) {
            double[][] directions = VfxRules.ringDirections(RING_SEGMENTS);
            outer = new Vec3[directions.length];
            inner = new Vec3[directions.length];
            for (int i = 0; i < directions.length; i++) {
                outer[i] = new Vec3(directions[i][0], 0, directions[i][2]);
                inner[i] = outer[i];
            }
            clear = new boolean[outer.length];
            java.util.Arrays.fill(clear, true);
            setBoundingBox(new AABB(origin, origin).inflate(reach + 1));
            return;
        } else if (style == VfxCue.TrailStyle.THRUST) {
            double[][] side = VfxRules.arcDirections(look[0], look[1], look[2], 180, layer.tilt(), 2);
            Vec3 across = new Vec3(side[2][0], side[2][1], side[2][2]).scale(THRUST_HALF_WIDTH);
            Vec3 along = new Vec3(look[0], look[1], look[2]);
            int samples = 6;
            outer = new Vec3[samples + 1];
            inner = new Vec3[samples + 1];
            for (int i = 0; i <= samples; i++) {
                Vec3 centre = base.add(along.scale(reach * (THRUST_START + (1 - THRUST_START) * i / samples)));
                outer[i] = centre.add(across);
                inner[i] = centre.subtract(across);
            }
        } else {
            int segments = VfxRules.arcSegments(arc);
            double[][] directions = VfxRules.arcDirections(look[0], look[1], look[2], arc, layer.tilt(), segments);
            outer = new Vec3[segments + 1];
            inner = new Vec3[segments + 1];
            // arcDirections runs left to right; a plain sweep moves right to left, so its tail starts on the right.
            for (int i = 0; i <= segments; i++) {
                double[] d = directions[style == VfxCue.TrailStyle.SWEEP ? segments - i : i];
                Vec3 direction = new Vec3(d[0], d[1], d[2]);
                outer[i] = base.add(direction.scale(reach));
                inner[i] = base.add(direction.scale(reach * innerFraction));
            }
        }

        clear = new boolean[outer.length];
        boolean previous = false;
        for (int i = 0; i < outer.length; i++) {
            boolean inSight = inSight(level, viewer, base, outer[i]);
            clear[i] = previous && inSight;
            previous = inSight;
        }
        setBoundingBox(new AABB(origin, origin).inflate(reach + 1));
    }

    private static boolean inSight(ClientLevel level, Entity viewer, Vec3 from, Vec3 to) {
        BlockHitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, viewer));
        return hit.getType() == HitResult.Type.MISS;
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
        double[] span = VfxRules.trailSpan(age + (VfxImpact.frozen() ? 0 : partialTicks), duration);
        double tail = span[0];
        double head = span[1];
        if (head - tail < 1e-3) {
            return;
        }
        Vec3 camPos = camera.getPosition();
        if (style.ring()) {
            renderRing(buffer, camPos, tail, head);
            return;
        }
        int last = outer.length - 1;
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();
        for (int i = 1; i <= last; i++) {
            if (!clear[i]) {
                continue;
            }
            double from = (double) (i - 1) / last;
            double to = (double) i / last;
            double a = Math.max(from, tail);
            double b = Math.min(to, head);
            if (b <= a) {
                continue;
            }
            Vec3 outerA = lerp(outer[i - 1], outer[i], (a - from) / (to - from));
            Vec3 outerB = lerp(outer[i - 1], outer[i], (b - from) / (to - from));
            Vec3 innerA = lerp(inner[i - 1], inner[i], (a - from) / (to - from));
            Vec3 innerB = lerp(inner[i - 1], inner[i], (b - from) / (to - from));
            // The strip runs from the tail (left) to the head (right) of what is visible now.
            float uA = sprite.getU((float) ((a - tail) / (head - tail)));
            float uB = sprite.getU((float) ((b - tail) / (head - tail)));
            quad(buffer, camPos, outerA, outerB, innerB, innerA, uA, uB, v0, v1);
        }
    }

    /** A ring: {@code outer} holds the unit directions round the circle; the band's radii follow the span. */
    private void renderRing(VertexConsumer buffer, Vec3 camPos, double tail, double head) {
        boolean inward = style == VfxCue.TrailStyle.RING_INWARD;
        double[] radii = VfxRules.ringRadii(tail, head, band, inward);
        if (radii[1] - radii[0] < 1e-3) {
            return;
        }
        double innerRadius = reach * radii[0];
        double outerRadius = reach * radii[1];
        // Across the band the strip runs from its tail to its head; the leading edge is the bright one.
        float uInner = sprite.getU(inward ? 1f : 0f);
        float uOuter = sprite.getU(inward ? 0f : 1f);
        float vTop = sprite.getV0();
        float vBottom = sprite.getV(RING_ROWS);
        for (int i = 1; i < outer.length; i++) {
            Vec3 outerA = centre.add(outer[i - 1].scale(outerRadius));
            Vec3 outerB = centre.add(outer[i].scale(outerRadius));
            Vec3 innerA = centre.add(outer[i - 1].scale(innerRadius));
            Vec3 innerB = centre.add(outer[i].scale(innerRadius));
            vertex(buffer, camPos, outerA, uOuter, vTop);
            vertex(buffer, camPos, outerB, uOuter, vBottom);
            vertex(buffer, camPos, innerB, uInner, vBottom);
            vertex(buffer, camPos, innerA, uInner, vTop);

            vertex(buffer, camPos, innerA, uInner, vTop);
            vertex(buffer, camPos, innerB, uInner, vBottom);
            vertex(buffer, camPos, outerB, uOuter, vBottom);
            vertex(buffer, camPos, outerA, uOuter, vTop);
        }
    }

    /** One quad, drawn from both sides so the ribbon shows whichever way it faces. */
    private static void quad(VertexConsumer buffer, Vec3 camPos, Vec3 outerA, Vec3 outerB, Vec3 innerB, Vec3 innerA,
                             float uA, float uB, float vOuter, float vInner) {
        vertex(buffer, camPos, outerA, uA, vOuter);
        vertex(buffer, camPos, outerB, uB, vOuter);
        vertex(buffer, camPos, innerB, uB, vInner);
        vertex(buffer, camPos, innerA, uA, vInner);

        vertex(buffer, camPos, innerA, uA, vInner);
        vertex(buffer, camPos, innerB, uB, vInner);
        vertex(buffer, camPos, outerB, uB, vOuter);
        vertex(buffer, camPos, outerA, uA, vOuter);
    }

    private static void vertex(VertexConsumer buffer, Vec3 camPos, Vec3 point, float u, float v) {
        buffer.addVertex((float) (point.x - camPos.x), (float) (point.y - camPos.y), (float) (point.z - camPos.z))
                .setUv(u, v)
                .setColor(255, 255, 255, 255)
                .setLight(LightTexture.FULL_BRIGHT);
    }

    private static Vec3 lerp(Vec3 a, Vec3 b, double t) {
        return a.add(b.subtract(a).scale(t));
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }
}
