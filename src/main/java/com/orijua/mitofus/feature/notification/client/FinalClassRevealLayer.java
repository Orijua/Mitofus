package com.orijua.mitofus.feature.notification.client;

import com.mojang.math.Axis;
import com.orijua.mitofus.core.client.UiStyle;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.notification.ClientNotifications;
import com.orijua.mitofus.feature.notification.RevealTimeline;
import com.orijua.mitofus.feature.notification.SystemNotification;
import com.orijua.mitofus.feature.progression.PlayerClassDefinition;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import com.orijua.mitofus.feature.vfx.client.VfxPlayer;
import com.orijua.mitofus.feature.vfx.client.VfxSettings;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;

/**
 * The final class reveal ({@link SystemNotification.Kind#FINAL_CLASS}): about five seconds over the whole screen when a
 * player's branches form a named trio. The edges darken in steps and two bars close in; the three branches, each with its
 * weapon, gather in the centre; one stepped gold flash; the final class name is written in large gold letters between
 * ornament lines, with gold rays turning behind it; then everything fades. It waits for menus to close, plays the world cue
 * (light ring, motes, sounds) on the player at the same moment, and never takes the controls. Timing in {@link RevealTimeline}.
 */
public final class FinalClassRevealLayer implements LayeredDraw.Layer {
    /** The steel outline colour of the art guide, for the darkened edges. */
    private static final int SHADE = 0x1E293B;
    private static final int RAYS = 12;
    private static final float TITLE_SCALE = 3.0f;
    private static final float BRANCH_SCALE = 1.3f;
    private static final float LINE_SCALE = 1.2f;

    private SystemNotification playing;
    private long start;
    private final List<ItemStack> icons = new ArrayList<>();

    @Override
    public void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            return;
        }
        long now = Util.getMillis();
        SystemNotification pending = ClientNotifications.pendingReveal;
        if (pending != null && minecraft.screen == null) {
            ClientNotifications.pendingReveal = null;
            begin(minecraft, pending, now);
        }
        if (playing == null) {
            return;
        }
        long ms = now - start;
        if (RevealTimeline.done(ms)) {
            playing = null;
            return;
        }
        float alpha = RevealTimeline.alpha(ms);
        if (minecraft.options.hideGui || alpha < 0.05f) {
            return;
        }
        draw(graphics, minecraft.font, ms, alpha);
    }

    private void begin(Minecraft minecraft, SystemNotification notification, long now) {
        playing = notification;
        start = now;
        icons.clear();
        // The weapons of the branches, in slot order like the names the server sent.
        for (ResourceLocation branch : minecraft.player.getData(ModAttachments.PLAYER_CLASSES).classIds()) {
            ResourceLocation icon = Definitions.get(minecraft.player.level(), ModDatapackRegistries.PLAYER_CLASS, branch)
                    .flatMap(PlayerClassDefinition::icon).orElse(null);
            icons.add(icon == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(icon)));
        }
        VfxPlayer.play(VfxEvents.finalClassPayload(minecraft.player));
    }

    private void draw(GuiGraphics graphics, Font font, long ms, float alpha) {
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        int centerX = width / 2;
        int centerY = height / 2 - 10;
        List<Component> lines = playing.lines();

        edges(graphics, width, height, alpha);
        if (RevealTimeline.rays(ms)) {
            rays(graphics, centerX, centerY, height, ms, alpha);
        }
        float branches = RevealTimeline.branchesAlpha(ms) * alpha;
        if (branches >= 0.05f) {
            gather(graphics, font, lines, centerX, centerY, height, RevealTimeline.gathered(ms), branches);
        }
        float flash = RevealTimeline.flash(ms) * VfxSettings.impactFrames().strength();
        if (flash > 0) {
            graphics.fill(0, 0, width, height, UiStyle.withAlpha(UiStyle.HEADING, 0.7f * flash * alpha));
        }
        int letters = RevealTimeline.letters(ms, lines.get(0).getString().length());
        if (letters > 0) {
            title(graphics, font, lines, centerX, centerY, ms, letters, alpha);
        }
    }

    /** Stepped dark edges (three overlapping frames) and the two bars closing in. */
    private static void edges(GuiGraphics graphics, int width, int height, float alpha) {
        int band = Math.max(8, height / 14);
        for (int step = 1; step <= 3; step++) {
            int t = band * step;
            int color = UiStyle.withAlpha(SHADE, 0.2f * alpha);
            graphics.fill(0, 0, width, t, color);
            graphics.fill(0, height - t, width, height, color);
            graphics.fill(0, t, t, height - t, color);
            graphics.fill(width - t, t, width, height - t, color);
        }
        int bar = Math.round(height / 10f * alpha);
        int black = UiStyle.withAlpha(0x000000, 0.85f * alpha);
        graphics.fill(0, 0, width, bar, black);
        graphics.fill(0, height - bar, width, height, black);
    }

    /** Gold rays turning slowly behind the title, long and short in turn. */
    private static void rays(GuiGraphics graphics, int centerX, int centerY, int height, long ms, float alpha) {
        int color = UiStyle.withAlpha(UiStyle.GOLD, 0.22f * alpha);
        float turn = (ms - RevealTimeline.MEET_MS) / 60f;
        int reach = height / 2;
        for (int i = 0; i < RAYS; i++) {
            graphics.pose().pushPose();
            graphics.pose().translate(centerX, centerY, 0);
            graphics.pose().mulPose(Axis.ZP.rotationDegrees(i * (360f / RAYS) + turn));
            int length = i % 2 == 0 ? reach : reach * 2 / 3;
            graphics.fill(-1, 24, 2, length, color);
            graphics.pose().popPose();
        }
    }

    /** The three branches, from the corners of a triangle to the centre, each with its weapon above its name. */
    private void gather(GuiGraphics graphics, Font font, List<Component> lines, int centerX, int centerY, int height, float gathered, float alpha) {
        float radius = height / 4f * (1 - gathered);
        for (int i = 1; i < lines.size(); i++) {
            double angle = Math.toRadians(-90 + (i - 1) * 120);
            int x = Math.round(centerX + (float) Math.cos(angle) * radius);
            int y = Math.round(centerY + (float) Math.sin(angle) * radius);
            ItemStack icon = i - 1 < icons.size() ? icons.get(i - 1) : ItemStack.EMPTY;
            if (!icon.isEmpty() && !icon.is(Items.AIR) && alpha > 0.5f) {
                graphics.pose().pushPose();
                graphics.pose().translate(x - 16, y - 34, 0);
                graphics.pose().scale(2, 2, 1);
                graphics.renderItem(icon, 0, 0);
                graphics.pose().popPose();
            }
            drawCentered(graphics, font, lines.get(i), x, y, UiStyle.withAlpha(UiStyle.TEXT, alpha), BRANCH_SCALE);
        }
    }

    /** "Final class", the name written letter by letter, the ornament lines and the line with the three branches. */
    private static void title(GuiGraphics graphics, Font font, List<Component> lines, int centerX, int centerY, long ms, int letters, float alpha) {
        String name = lines.get(0).getString();
        // Three times the text size, smaller only if a long name would not fit the screen.
        float scale = Math.min(TITLE_SCALE, (graphics.guiWidth() - 40) / (float) Math.max(1, font.width(name)));
        int nameWidth = Math.round(font.width(name) * scale);
        drawCentered(graphics, font, Component.translatable("notification.mitofus.final_class"), centerX, centerY - 30,
                UiStyle.withAlpha(UiStyle.HEADING, alpha), LINE_SCALE);
        // Written from a fixed left edge, so the letters do not shift while the name grows.
        graphics.pose().pushPose();
        graphics.pose().translate(centerX - nameWidth / 2f, centerY - 14, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawString(font, name.substring(0, letters), 0, 0, UiStyle.withAlpha(UiStyle.GOLD, alpha), true);
        graphics.pose().popPose();

        int half = Math.round((nameWidth / 2f + 24) * RevealTimeline.ornament(ms));
        int gold = UiStyle.withAlpha(UiStyle.GOLD, alpha);
        int soft = UiStyle.withAlpha(UiStyle.LINE_SOFT, alpha);
        graphics.fill(centerX - half, centerY - 18, centerX + half, centerY - 17, soft);
        graphics.fill(centerX - half, centerY + 14, centerX + half, centerY + 15, gold);
        if (half > 4) {
            // A small diamond at each end of the lower line.
            for (int side : new int[]{-1, 1}) {
                int x = centerX + side * half;
                graphics.fill(x - 1, centerY + 12, x + 1, centerY + 17, gold);
                graphics.fill(x - 2, centerY + 13, x + 2, centerY + 16, gold);
            }
        }
        if (RevealTimeline.branchLine(ms) && lines.size() > 1) {
            Component branches = Component.empty();
            for (int i = 1; i < lines.size(); i++) {
                branches = branches.copy().append(i == 1 ? Component.empty() : Component.literal(" · ")).append(lines.get(i));
            }
            float fade = Mth.clamp((ms - RevealTimeline.BRANCH_LINE_MS) / 300f, 0.05f, 1f);
            drawCentered(graphics, font, branches, centerX, centerY + 22, UiStyle.withAlpha(UiStyle.TEXT, alpha * fade), LINE_SCALE);
        }
    }

    private static void drawCentered(GuiGraphics graphics, Font font, Component text, int centerX, int y, int color, float scale) {
        graphics.pose().pushPose();
        graphics.pose().translate(centerX, y, 0);
        graphics.pose().scale(scale, scale, 1);
        graphics.drawCenteredString(font, text, 0, 0, color);
        graphics.pose().popPose();
    }
}
