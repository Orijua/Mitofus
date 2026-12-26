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

import com.mojang.blaze3d.vertex.PoseStack;
import com.orijua.mitofus.feature.mob.BossMob;
import com.orijua.mitofus.feature.vfx.VfxCue;
import com.orijua.mitofus.feature.vfx.VfxPayload;
import com.orijua.mitofus.feature.vfx.VfxRules;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.neoforged.neoforge.client.event.RenderLivingEvent;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

import java.util.Map;
import java.util.WeakHashMap;

/** The lean of a target under a weapon hit. Only how its model is drawn: position, hitbox and AI never know. */
public final class HitLeans {
    private static final Map<Entity, Lean> LEANS = new WeakHashMap<>();

    /** One reaction. The pose it found is kept while the model draws, so {@code Post} puts it back exactly. */
    private static final class Lean {
        private final VfxCue.Lean shape;
        private final double strength;
        private final double[] direction;
        private final VfxRules.LeanClock clock;
        private Matrix4f pose;
        private Matrix3f normal;

        private Lean(VfxCue.Lean shape, LivingEntity target, VfxPayload payload) {
            this.shape = shape;
            strength = VfxRules.leanStrength(BossMob.is(target), target.getBbWidth(), target.getBbHeight());
            double[] hit = VfxRules.direction(payload.yaw(), 0);
            direction = VfxRules.leanDirection(hit[0], hit[2]);
            clock = new VfxRules.LeanClock(target.tickCount);
        }
    }

    private HitLeans() {
    }

    /** Starts the reaction of {@code target}, in place of one it still had. A killing hit starts none: the death fall plays. */
    static void start(Entity target, VfxCue.Lean shape, VfxPayload payload) {
        if (target instanceof LivingEntity living && (payload.flags() & VfxPayload.FLAG_KILL) == 0 && !living.isDeadOrDying()) {
            LEANS.put(target, new Lean(shape, living, payload));
        }
    }

    /** Poses that a lean around the feet would break: seated or carrying, lying, swimming, gliding or spinning. */
    private static boolean stands(LivingEntity entity) {
        return !entity.isPassenger() && !entity.isVehicle() && !entity.isMultipartEntity()
                && (entity.getPose() == Pose.STANDING || entity.getPose() == Pose.CROUCHING || entity.getPose() == Pose.DYING);
    }

    /**
     * Changes the current pose instead of pushing one: if another mod cancels the drawing after this, no {@code Post}
     * comes, and the caller's own pop still leaves the stack balanced.
     */
    public static void onRenderPre(RenderLivingEvent.Pre<?, ?> event) {
        LivingEntity entity = event.getEntity();
        Lean lean = LEANS.get(entity);
        if (lean == null) {
            return;
        }
        double t = lean.clock.age(entity.tickCount + event.getPartialTick()) / lean.shape.ticks();
        if (t < 0 || t >= 1) {
            LEANS.remove(entity);
            return;
        }
        if (!stands(entity)) {
            return;
        }
        PoseStack.Pose last = event.getPoseStack().last();
        lean.pose = new Matrix4f(last.pose());
        lean.normal = new Matrix3f(last.normal());
        double curve = VfxRules.leanCurve(t);
        float angle = (float) Math.toRadians(lean.shape.degrees() * lean.strength * curve);
        // Turns up towards the lean's direction, around the feet.
        event.getPoseStack().mulPose(new Quaternionf().rotationAxis(angle, (float) lean.direction[1], 0, (float) -lean.direction[0]));
        double squash = VfxRules.leanSquash(lean.shape.squash() * lean.strength, curve);
        if (squash > 0) {
            float wide = (float) (1 + 0.6 * squash);
            event.getPoseStack().scale(wide, (float) (1 - squash), wide);
        }
    }

    public static void onRenderPost(RenderLivingEvent.Post<?, ?> event) {
        Lean lean = LEANS.get(event.getEntity());
        if (lean != null && lean.pose != null) {
            PoseStack.Pose last = event.getPoseStack().last();
            last.pose().set(lean.pose);
            last.normal().set(lean.normal);
            lean.pose = null;
        }
    }
}
