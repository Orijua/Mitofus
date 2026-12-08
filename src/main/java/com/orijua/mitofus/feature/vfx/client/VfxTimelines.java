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
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Plays the cues with a {@link VfxCue.Sequence}: their beats, tick by tick, on the entity that acted, following it.
 * Everyone who sees the entity plays the same beats; only its own player gets the camera ({@link VfxCameraSequence}).
 */
public final class VfxTimelines {
    private static final class Running {
        final int entity;
        final VfxCue.Sequence sequence;
        final boolean impact;
        int tick;

        Running(int entity, VfxCue.Sequence sequence, boolean impact) {
            this.entity = entity;
            this.sequence = sequence;
            this.impact = impact;
        }
    }

    private static final List<Running> RUNNING = new ArrayList<>();
    /** Forms are put on from a menu: your own camera sequence waits for it to close, at most this many ticks. */
    private static final int MENU_WAIT_LIMIT = 200;
    private static VfxCue.Sequence waiting;
    private static int waited;

    private VfxTimelines() {
    }

    /** Starts the sequence of a cue on its entity, replacing one it was already playing. */
    static void start(ClientLevel level, Minecraft minecraft, VfxCue.Sequence sequence, int source) {
        Entity entity = level.getEntity(source);
        if (entity == null) {
            return;
        }
        boolean own = entity == minecraft.player;
        if (own && sequence.camera() && VfxSettings.transformSequence() && minecraft.screen != null) {
            // Played when you close the menu, so you see yourself transform.
            waiting = sequence;
            waited = 0;
            return;
        }
        begin(minecraft, entity, sequence, own);
    }

    private static void begin(Minecraft minecraft, Entity entity, VfxCue.Sequence sequence, boolean own) {
        int source = entity.getId();
        RUNNING.removeIf(running -> running.entity == source);
        // With the sequence turned off, your own impact frame and shake go too; the particles and sounds stay.
        boolean impact = !own || VfxSettings.transformSequence();
        if (!calm(entity)) {
            // In the air, in water or riding: only the burst, at once, and no camera.
            sequence.beats().stream().filter(beat -> beat.at() == sequence.lastBeat())
                    .forEach(beat -> play(entity, beat, impact));
            return;
        }
        Running running = new Running(source, sequence, impact);
        RUNNING.add(running);
        if (own && sequence.camera() && VfxSettings.transformSequence() && VfxSettings.own() && minecraft.screen == null) {
            VfxCameraSequence.start(sequence.ticks());
        }
        playBeats(entity, running);
    }

    /** Whether the entity is still and on the ground, where a full sequence makes sense. */
    private static boolean calm(Entity entity) {
        return entity.onGround() && !entity.isInWater() && !entity.isPassenger()
                && !(entity instanceof LivingEntity living && living.isFallFlying());
    }

    public static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            RUNNING.clear();
            return;
        }
        if (minecraft.isPaused()) {
            return;
        }
        if (waiting != null) {
            VfxCue.Sequence sequence = waiting;
            if (minecraft.player == null) {
                waiting = null;
            } else if (minecraft.screen == null) {
                waiting = null;
                begin(minecraft, minecraft.player, sequence, true);
            } else if (++waited > MENU_WAIT_LIMIT) {
                // The menu stayed open: only the burst, so the aura is not held back for long.
                waiting = null;
                sequence.beats().stream().filter(beat -> beat.at() == sequence.lastBeat())
                        .forEach(beat -> play(minecraft.player, beat, VfxSettings.transformSequence()));
            }
        }
        Iterator<Running> iterator = RUNNING.iterator();
        List<Runnable> plays = new ArrayList<>();
        while (iterator.hasNext()) {
            Running running = iterator.next();
            running.tick++;
            Entity entity = level.getEntity(running.entity);
            if (entity == null || entity.isRemoved() || running.tick >= running.sequence.ticks()) {
                iterator.remove();
                continue;
            }
            plays.add(() -> playBeats(entity, running));
        }
        plays.forEach(Runnable::run);
    }

    /** Whether the entity's form aura waits: a sequence is playing on it and has not reached its last beat. */
    public static boolean holdsAura(Entity entity) {
        if (waiting != null && entity == Minecraft.getInstance().player) {
            return true;
        }
        for (Running running : RUNNING) {
            if (running.entity == entity.getId() && running.tick < running.sequence.lastBeat()) {
                return true;
            }
        }
        return false;
    }

    public static void clear() {
        RUNNING.clear();
        waiting = null;
        VfxCameraSequence.end();
    }

    private static void playBeats(Entity entity, Running running) {
        for (VfxCue.Beat beat : running.sequence.beats()) {
            if (beat.playsAt(running.tick)) {
                play(entity, beat, running.impact);
            }
        }
    }

    private static void play(Entity entity, VfxCue.Beat beat, boolean impact) {
        VfxCues.INSTANCE.get(beat.cue()).ifPresent(cue -> VfxPlayer.playAround(entity, cue, beat.reach(), impact));
    }
}
