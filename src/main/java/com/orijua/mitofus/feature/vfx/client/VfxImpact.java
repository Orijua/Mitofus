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

import com.mojang.blaze3d.systems.RenderSystem;
import com.orijua.mitofus.feature.vfx.VfxCue;
import com.orijua.mitofus.feature.vfx.VfxRules;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * The acting player's impact feedback: impact frames over the screen, camera shake and the simulated hit-stop (Mitofus
 * particles and trails hold still for a few ticks). Client only; it never touches gameplay or the player's real view
 * direction.
 */
public final class VfxImpact {
    /** Impact frame textures are 128x72, stretched over the screen without smoothing. */
    private static final int FRAME_WIDTH = 128;
    private static final int FRAME_HEIGHT = 72;
    /** The flash colour: the steel glint. */
    private static final int FLASH_RGB = 0xE2E8F0;

    private static long ticks;
    private static long frameStart = -1000;
    private static ResourceLocation frameTexture;
    private static int frameCount;
    private static int frameDuration;
    private static float frameStrength;
    private static long shakeStart = -1000;
    private static float shakeAmplitude;
    private static int shakeTicks;
    private static int frozen;

    private VfxImpact() {
    }

    /** Once per client tick. */
    public static void tick() {
        ticks++;
        if (frozen > 0) {
            frozen--;
        }
    }

    /** Whether Mitofus particles and trails hold still this tick (simulated hit-stop). */
    public static boolean frozen() {
        return frozen > 0;
    }

    static void screen(VfxCue.Layer layer) {
        VfxRules.ImpactFrames mode = VfxSettings.impactFrames();
        if (mode == VfxRules.ImpactFrames.OFF || layer.texture().isEmpty()
                || !VfxRules.impactFrameAllowed(ticks, frameStart, layer.duration(), frameDuration)) {
            return;
        }
        frameStart = ticks;
        frameDuration = layer.duration();
        frameTexture = layer.texture().get();
        frameCount = mode.frames(layer.duration());
        frameStrength = mode.strength();
    }

    static void camera(VfxCue.Camera camera) {
        if (VfxSettings.cameraShake() && camera.shake() > 0
                && VfxRules.shakeReplaces(camera.shake(), VfxRules.shake(shakeAmplitude, ticks - shakeStart, shakeTicks))) {
            shakeStart = ticks;
            shakeAmplitude = camera.shake();
            shakeTicks = camera.shakeTicks();
        }
        if (VfxSettings.hitStop() && camera.hitStop() > 0) {
            frozen = Math.max(frozen, camera.hitStop());
        }
    }

    /** The impact frame GUI layer: a stepped flash, then the lines, one frame per tick. */
    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        int index = (int) (ticks - frameStart);
        if (frameTexture == null || index < 0 || index >= frameCount) {
            return;
        }
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int flash = VfxRules.flashAlpha(index, frameCount, frameStrength);
        if (flash > 0) {
            graphics.fill(0, 0, width, height, (flash << 24) | FLASH_RGB);
        }
        ResourceLocation texture = ResourceLocation.fromNamespaceAndPath(frameTexture.getNamespace(),
                "textures/gui/vfx/" + frameTexture.getPath() + "_" + index + ".png");
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1f, 1f, 1f, frameStrength);
        graphics.blit(texture, 0, 0, width, height, 0f, 0f, FRAME_WIDTH, FRAME_HEIGHT, FRAME_WIDTH, FRAME_HEIGHT);
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        RenderSystem.disableBlend();
    }

    /** Camera shake: a small, fast wobble of the rendered view that dies out. */
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        double elapsed = ticks - shakeStart + event.getPartialTick();
        double amount = VfxRules.shake(shakeAmplitude, elapsed, shakeTicks);
        if (amount <= 0) {
            return;
        }
        event.setYaw((float) (event.getYaw() + amount * Math.sin(elapsed * 2.9)));
        event.setPitch((float) (event.getPitch() + amount * Math.cos(elapsed * 3.7)));
        event.setRoll((float) (event.getRoll() + amount * 0.5 * Math.sin(elapsed * 4.3)));
    }
}
