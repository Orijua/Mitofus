package com.orijua.mitofus.feature.quest.client;

import com.orijua.mitofus.core.client.UiStyle;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.quest.PlayerQuests;
import com.orijua.mitofus.feature.quest.QuestDefinition;
import com.orijua.mitofus.feature.quest.QuestService;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** Mitofus panel (top left unless moved, see {@link QuestTrackerPosition}) with the quests the player follows (Quests tab) and their progress; finished ones turn green. */
public final class QuestTrackerHudLayer implements LayeredDraw.Layer {
    private static final int PADDING = 5;
    private static final int LINE = 10;
    /** Fainter than a screen window, so it doesn't hide the world behind it. */
    private static final float ALPHA = 0.8f;
    private static final Component HEADING = Component.translatable("tab.mitofus.quests");

    record Line(Component text, boolean done) {
    }

    @Override
    public void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.options.hideGui || minecraft.getDebugOverlay().showDebugScreen()) {
            return;
        }
        List<Line> lines = lines(player);
        if (lines.isEmpty()) {
            return;
        }

        int width = width(minecraft, lines);
        int height = height(lines);
        draw(graphics, minecraft, lines, QuestTrackerPosition.left(graphics.guiWidth(), width),
                QuestTrackerPosition.top(graphics.guiHeight(), height));
    }

    /** Where the panel is on a screen of this size, for what must not cover it; null when it has nothing to show. */
    @Nullable
    public static ScreenRectangle area(Minecraft minecraft, int guiWidth, int guiHeight) {
        List<Line> lines = lines(minecraft.player);
        if (lines.isEmpty()) {
            return null;
        }
        int width = width(minecraft, lines);
        int height = height(lines);
        return new ScreenRectangle(QuestTrackerPosition.left(guiWidth, width), QuestTrackerPosition.top(guiHeight, height), width, height);
    }

    /** The tracked quests with their progress, finished ones marked done. */
    static List<Line> lines(LocalPlayer player) {
        PlayerQuests quests = QuestService.get(player);
        List<Line> lines = new ArrayList<>();
        for (ResourceLocation id : quests.tracked()) {
            Integer stored = quests.active().get(id);
            QuestDefinition quest = Definitions.get(player.level(), ModDatapackRegistries.QUEST, id).orElse(null);
            if (stored == null || quest == null) {
                continue;
            }
            int progress = QuestService.progress(player, id, quest, stored);
            int target = quest.goalFor(id, quests).target();
            MutableComponent text = quest.name().copy().append(" " + progress + "/" + target);
            lines.add(new Line(text, progress >= target));
        }
        return lines;
    }

    static int width(Minecraft minecraft, List<Line> lines) {
        int width = minecraft.font.width(HEADING);
        for (Line line : lines) {
            width = Math.max(width, minecraft.font.width(line.text()));
        }
        return width + 2 * PADDING;
    }

    static int height(List<Line> lines) {
        return PADDING + LINE + 3 + lines.size() * LINE + PADDING - 2;
    }

    static void draw(GuiGraphics graphics, Minecraft minecraft, List<Line> lines, int x, int top) {
        UiStyle.frame(graphics, x, top, width(minecraft, lines), height(lines), ALPHA);
        int y = top + PADDING;
        graphics.drawString(minecraft.font, HEADING, x + PADDING, y, UiStyle.HEADING);
        y += LINE + 3;
        for (Line line : lines) {
            graphics.drawString(minecraft.font, line.text(), x + PADDING, y, line.done() ? UiStyle.GOOD : UiStyle.TEXT);
            y += LINE;
        }
    }
}
