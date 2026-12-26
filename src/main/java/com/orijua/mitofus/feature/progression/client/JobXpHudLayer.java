package com.orijua.mitofus.feature.progression.client;

import com.orijua.mitofus.core.client.HudVisibility;
import com.orijua.mitofus.core.client.UiStyle;
import com.orijua.mitofus.feature.progression.BlacksmithLevel;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.feature.progression.PlayerProfessions;
import com.orijua.mitofus.feature.progression.ProfessionService;
import com.orijua.mitofus.feature.progression.ProgressionService;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/** "+10 XP Farmer" beside the crosshair when a job gains XP, and "Farmer level 5" in gold under it for a new level. */
public final class JobXpHudLayer implements LayeredDraw.Layer {
    /** From the crosshair to the first line. */
    private static final int LEFT = 12;
    private static final int DOWN = 8;
    private static final int LINE_HEIGHT = 11;
    private static final int BUMP = 2;
    private static final float ALPHA = 0.9f;
    /** Below this the faded text is skipped, since the font draws an almost transparent color as opaque. */
    private static final float MIN_TEXT_ALPHA = 0.05f;
    private static final int GAIN = 0xC4F58E;

    private final JobXpNotices notices = new JobXpNotices();
    private LocalPlayer seenPlayer;

    @Override
    public void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null) {
            return;
        }
        long now = Util.getMillis();
        if (player != seenPlayer) {
            seenPlayer = player;
            notices.settle(now);
        }
        boolean windowOpen = minecraft.screen != null;
        notices.update(now, windowOpen, standings(player));
        if (windowOpen || !HudVisibility.showSurvivalBars(minecraft)) {
            return;
        }
        int x = graphics.guiWidth() / 2 + LEFT;
        int y = graphics.guiHeight() / 2 + DOWN;
        for (JobXpNotices.Notice notice : notices.shown()) {
            y = draw(graphics, notice, x, y, now);
        }
    }

    /** Draws a notice and returns where the next one goes. */
    private static int draw(GuiGraphics graphics, JobXpNotices.Notice notice, int x, int y, long now) {
        float alpha = notice.alpha(now) * ALPHA;
        int below = y + (notice.level() > 0 ? 2 : 1) * LINE_HEIGHT;
        if (alpha < MIN_TEXT_ALPHA) {
            return below;
        }
        Font font = Minecraft.getInstance().font;
        Component job = Component.translatable(notice.job().toLanguageKey("job"));
        Component amount = Component.translatable("hud.mitofus.xp_gain", notice.amount()).append(" ");
        int top = y - Math.round(BUMP * notice.bump(now));
        graphics.drawString(font, amount, x, top, UiStyle.withAlpha(GAIN, alpha));
        graphics.drawString(font, job, x + font.width(amount), top, UiStyle.withAlpha(UiStyle.TEXT, alpha));
        if (notice.level() > 0) {
            graphics.drawString(font, Component.translatable("hud.mitofus.job_level_up", job, notice.level()), x, y + LINE_HEIGHT,
                    UiStyle.withAlpha(UiStyle.GOLD, alpha));
        }
        return below;
    }

    /** Every profession with its own level, also one with no XP yet, and the blacksmith, whose XP is saved apart. */
    private static Map<ResourceLocation, JobXpNotices.Standing> standings(LocalPlayer player) {
        Map<ResourceLocation, JobXpNotices.Standing> standings = new HashMap<>();
        PlayerProfessions professions = ProfessionService.get(player);
        ProfessionService.all(player).forEach(job -> ProfessionService.level(player, job.id()).ifPresent(level ->
                standings.put(job.id(), new JobXpNotices.Standing(professions.xp(job.id()), level.level()))));
        BlacksmithLevel smith = ProgressionService.blacksmith(player);
        standings.put(ClassService.BLACKSMITH, new JobXpNotices.Standing(smith.xp(), smith.base()));
        return standings;
    }
}
