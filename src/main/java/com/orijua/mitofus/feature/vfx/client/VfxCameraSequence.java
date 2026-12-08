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

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;

/**
 * Your own side of a sequence with {@code camera}: the view turns to the front third person and you stand still while it
 * plays, then the view you had comes back. Purely cosmetic and client-side; the server state never waits for it.
 * A movement key, attacking, using an item or being hit ends it at once.
 */
public final class VfxCameraSequence {
    private static boolean active;
    private static int remaining;
    private static CameraType before = CameraType.FIRST_PERSON;

    private VfxCameraSequence() {
    }

    static void start(int ticks) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!active) {
            before = minecraft.options.getCameraType();
        }
        minecraft.options.setCameraType(CameraType.THIRD_PERSON_FRONT);
        remaining = ticks;
        active = true;
    }

    public static boolean active() {
        return active;
    }

    public static void tick() {
        if (!active) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || --remaining <= 0 || player.hurtTime > 0 || cutShort(minecraft)) {
            end();
        }
    }

    private static boolean cutShort(Minecraft minecraft) {
        var options = minecraft.options;
        return options.keyUp.isDown() || options.keyDown.isDown() || options.keyLeft.isDown() || options.keyRight.isDown()
                || options.keyJump.isDown() || options.keyAttack.isDown() || options.keyUse.isDown();
    }

    static void end() {
        if (!active) {
            return;
        }
        active = false;
        Minecraft minecraft = Minecraft.getInstance();
        // If you changed the view yourself during the sequence, that choice stays.
        if (minecraft.options.getCameraType() == CameraType.THIRD_PERSON_FRONT) {
            minecraft.options.setCameraType(before);
        }
    }

    public static void onMovementInput(MovementInputUpdateEvent event) {
        if (!active) {
            return;
        }
        Input input = event.getInput();
        input.forwardImpulse = 0.0f;
        input.leftImpulse = 0.0f;
        input.up = false;
        input.down = false;
        input.left = false;
        input.right = false;
        input.jumping = false;
        Vec3 motion = event.getEntity().getDeltaMovement();
        event.getEntity().setDeltaMovement(0.0, motion.y, 0.0);
    }
}
