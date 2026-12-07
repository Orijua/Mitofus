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
import com.orijua.mitofus.feature.vfx.VfxPayload;
import com.orijua.mitofus.feature.vfx.VfxRules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Plays a visual event on the client: its cue's particles, scaled by the settings, and its sounds, once. */
public final class VfxPlayer {
    private VfxPlayer() {
    }

    public static void play(VfxPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }
        VfxCues.INSTANCE.get(payload.cue()).ifPresent(cue -> play(level, minecraft, cue, payload));
    }

    private static void play(ClientLevel level, Minecraft minecraft, VfxCue cue, VfxPayload payload) {
        boolean own = minecraft.player != null && minecraft.player.getId() == payload.source();
        boolean visible = own ? VfxSettings.own() : VfxSettings.others();
        VfxRules.Intensity intensity = VfxSettings.intensity();
        RandomSource random = level.random;
        Vec3 origin = new Vec3(payload.x(), payload.y(), payload.z());
        double[] d = VfxRules.direction(payload.yaw(), payload.pitch());
        Vec3 direction = new Vec3(d[0], d[1], d[2]);

        for (VfxCue.Layer layer : cue.layers()) {
            for (Vec3 point : points(layer, origin, direction, payload.reach())) {
                int count = VfxRules.scaledCount(layer.count(), layer.essentialCount(), layer.secondary(), intensity, visible, random.nextDouble());
                for (int i = 0; i < count; i++) {
                    // As a vanilla particle packet spreads its particles, so a cue matches the server particles it replaced.
                    double x = point.x + random.nextGaussian() * layer.spread().get(0);
                    double y = point.y + random.nextGaussian() * layer.spread().get(1);
                    double z = point.z + random.nextGaussian() * layer.spread().get(2);
                    level.addParticle(layer.particle(), x, y, z, random.nextGaussian() * layer.speed(),
                            random.nextGaussian() * layer.speed(), random.nextGaussian() * layer.speed());
                }
            }
        }

        Vec3 soundAt = soundPosition(level, payload, origin);
        for (VfxCue.Sound sound : cue.sounds()) {
            float pitch = sound.pitchMin() + random.nextFloat() * (sound.pitchMax() - sound.pitchMin());
            level.playLocalSound(soundAt.x, soundAt.y, soundAt.z, SoundEvent.createVariableRangeEvent(sound.event()),
                    SoundSource.PLAYERS, sound.volume(), pitch, false);
        }
    }

    /** A cast sounds from the caster's block, as the server sounds did; a hit sounds on its target. */
    private static Vec3 soundPosition(ClientLevel level, VfxPayload payload, Vec3 origin) {
        if ((payload.flags() & VfxPayload.FLAG_HIT) != 0) {
            return origin;
        }
        Entity source = level.getEntity(payload.source());
        return source != null ? Vec3.atCenterOf(source.blockPosition()) : origin;
    }

    static List<Vec3> points(VfxCue.Layer layer, Vec3 origin, Vec3 direction, double reach) {
        Vec3 lift = new Vec3(0, layer.offsetY(), 0);
        return switch (layer.shape()) {
            case POINT -> List.of(origin.add(lift));
            case LINE -> {
                List<Vec3> points = new ArrayList<>(layer.points());
                for (int i = 1; i <= layer.points(); i++) {
                    points.add(origin.add(direction.scale(VfxRules.lineDistance(i, layer.points(), reach))).add(lift));
                }
                yield points;
            }
        };
    }
}
