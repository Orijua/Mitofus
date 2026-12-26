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

import com.mojang.math.Axis;
import com.orijua.mitofus.feature.vfx.VfxCue;
import com.orijua.mitofus.feature.vfx.VfxPayload;
import com.orijua.mitofus.feature.vfx.VfxRules;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Vector4f;

import javax.annotation.Nullable;

/**
 * The word above the target of the player's own critical hit. There is one: the next critical restarts it on its target.
 * It is drawn on the HUD, so its pixels stay whole, at the place where the last rendered frame showed a point of the world.
 */
public final class HitText {
    private static final VfxRules.TextClock CLOCK = new VfxRules.TextClock();
    private static long ticks;
    /** The level the text belongs to; null when there is no text. */
    private static ClientLevel level;
    private static Component word;
    private static int duration;
    private static int target;
    /** The top of the target's head; it stays where it was once the target dies or leaves. */
    private static Vec3 top;
    private static double age;
    /** Where the text is on the window, in pixels from the top left corner; null when that point is behind the camera. */
    private static Vector4f window;

    private HitText() {
    }

    static void show(ClientLevel shownIn, VfxCue.Layer layer, VfxPayload payload) {
        ResourceLocation font = layer.texture().orElseThrow();
        level = shownIn;
        word = Component.literal(VfxRules.joinLetters(Language.getInstance().getOrDefault(font.toLanguageKey("vfx"))))
                .withStyle(style -> style.withFont(font));
        duration = layer.duration();
        target = payload.target();
        Entity entity = shownIn.getEntity(target);
        top = entity != null ? top(entity, 1) : new Vec3(payload.x(), payload.y(), payload.z());
        window = null;
        CLOCK.restart();
    }

    /** Once per client tick. */
    public static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        if (!minecraft.isPaused()) {
            ticks++;
        }
        if (level != null && level != minecraft.level) {
            clear();
        }
    }

    private static void clear() {
        level = null;
        window = null;
    }

    private static Vec3 top(Entity entity, float partialTick) {
        return entity.getPosition(partialTick).add(0, entity.getBbHeight(), 0);
    }

    /** Finds the text's place on the window with the matrices the world was just drawn with. */
    public static void onLevelRendered(RenderLevelStageEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (level == null || minecraft.player == null || event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) {
            return;
        }
        age = CLOCK.age(ticks + event.getPartialTick().getGameTimeDeltaPartialTick(true));
        if (age >= duration) {
            clear();
            return;
        }
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Entity entity = level.getEntity(target);
        if (entity != null && entity.isAlive()) {
            top = top(entity, partialTick);
        }
        window = onWindow(event, new Vec3(top.x, VfxRules.textHeight(top.y, minecraft.player.getEyePosition(partialTick).y), top.z));
    }

    /**
     * Where the world just drawn shows {@code place} on the window, in whole pixels from the top left corner; null when it is
     * behind the camera. Only for {@link RenderLevelStageEvent.Stage#AFTER_LEVEL}.
     */
    @Nullable
    public static Vector4f onWindow(RenderLevelStageEvent event, Vec3 place) {
        Vec3 camera = event.getCamera().getPosition();
        Vector4f point = new Vector4f((float) (place.x - camera.x), (float) (place.y - camera.y), (float) (place.z - camera.z), 1)
                .mul(event.getModelViewMatrix()).mul(event.getProjectionMatrix());
        if (point.w <= 0) {
            return null;
        }
        point.div(point.w);
        Minecraft minecraft = Minecraft.getInstance();
        point.x = Math.round((point.x + 1) / 2 * minecraft.getWindow().getWidth());
        point.y = Math.round((1 - point.y) / 2 * minecraft.getWindow().getHeight());
        return point;
    }

    public static void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (window == null || minecraft.options.hideGui) {
            return;
        }
        double pixels = minecraft.getWindow().getGuiScale();
        float scale = (float) VfxRules.textScale(age);
        graphics.pose().pushPose();
        graphics.pose().translate(window.x / pixels, window.y / pixels, 0);
        graphics.pose().mulPose(Axis.ZP.rotationDegrees((float) -VfxRules.textTilt(age)));
        graphics.pose().scale(scale, scale, 1);
        // The letters are 16 pixels high from 7 above the line, so -1 centres them on the point.
        graphics.drawString(minecraft.font, word, -(minecraft.font.width(word) / 2), -1,
                VfxRules.textAlpha(age, duration) << 24 | 0xFFFFFF, false);
        graphics.pose().popPose();
    }
}
