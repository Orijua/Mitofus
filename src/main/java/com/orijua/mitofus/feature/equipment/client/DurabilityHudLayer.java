package com.orijua.mitofus.feature.equipment.client;

import com.orijua.mitofus.core.client.HudVisibility;
import com.orijua.mitofus.core.client.UiStyle;
import com.orijua.mitofus.feature.equipment.DurabilityLevel;
import com.orijua.mitofus.feature.notification.client.NoticeSettings;
import com.orijua.mitofus.feature.quest.client.QuestTrackerHudLayer;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.LayeredDraw;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.EquipmentSlot;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Warns when something held or worn is nearly worn out. A small mark per slot stays in a corner while it lasts: amber with a
 * line under it when low, red inside a full box when critical. A short text over the crosshair tells when a slot gets worse
 * (see {@link DurabilityWatch}). Everything is read from the player's own slots, which the game already keeps on this side.
 */
public final class DurabilityHudLayer implements LayeredDraw.Layer {
    private static final int LOW = 0xFFFFB02E;
    private static final int CRITICAL = 0xFFFF4B3E;
    private static final int BACKGROUND = 0xA0101828;
    /** Ticks a new player or world is left to arrive before a change in its slots counts as one. */
    private static final int SETTLE_TICKS = 20;
    /** From the middle of the screen up to the last line of the notice: clear of the crosshair, the chat and the bars. */
    private static final int ABOVE_CROSSHAIR = 14;
    private static final int LINE = 10;
    private static final int MAX_TEXT_WIDTH = 280;
    private static final long FADE_MS = 300;
    /** Below this the faded text is skipped, since the font draws an almost transparent color as opaque. */
    private static final float MIN_TEXT_ALPHA = 0.05f;

    /** One 7x7 drawing per slot, in the order of the marks: three above, three below. Also the order of the names in the notice. */
    private enum Mark {
        HEAD(EquipmentSlot.HEAD, ".#####.", "#######", "#######", "##...##", "##...##", "##...##", "......."),
        CHEST(EquipmentSlot.CHEST, "##...##", "#######", "#######", ".#####.", ".#####.", ".#####.", ".#####."),
        MAIN_HAND(EquipmentSlot.MAINHAND, ".....##", "....###", "#..###.", "##.##..", ".###...", ".###...", "#..##.."),
        LEGS(EquipmentSlot.LEGS, "#######", "#######", "##...##", "##...##", "##...##", "##...##", "##...##"),
        FEET(EquipmentSlot.FEET, ".......", ".##.##.", ".##.##.", ".##.##.", "###.###", "###.###", "......."),
        OFF_HAND(EquipmentSlot.OFFHAND, "#######", "###.###", "#.....#", "###.###", ".##.##.", "..###..", "...#...");

        private static final Mark[] ALL = values();
        private final EquipmentSlot slot;
        private final String[] rows;

        Mark(EquipmentSlot slot, String... rows) {
            this.slot = slot;
            this.rows = rows;
        }
    }

    private static final DurabilityWatch WATCH = new DurabilityWatch();
    private static LocalPlayer seenPlayer;
    private static ClientLevel seenLevel;
    private static int settling;

    /** Runs every client tick, so the rule does not depend on the frame rate. */
    public static void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player != seenPlayer || minecraft.level != seenLevel) {
            seenPlayer = player;
            seenLevel = minecraft.level;
            settling = SETTLE_TICKS;
        }
        boolean watching = NoticeSettings.durabilityNotice() && isShown(minecraft);
        if (watching && settling > 0) {
            // A new player starts with empty slots; the menu has no state until the server sends the real ones.
            if (player.inventoryMenu.getStateId() != 0) {
                settling--;
            }
            watching = false;
        }
        WATCH.update(Util.getMillis(), watching ? levels(player) : null);
    }

    /** Only for a living player in survival or adventure who sees the game: no window open, no F1 and no F3. */
    private static boolean isShown(Minecraft minecraft) {
        return HudVisibility.showSurvivalBars(minecraft) && minecraft.player.isAlive() && minecraft.screen == null
                && !minecraft.getDebugOverlay().showDebugScreen();
    }

    private static Map<EquipmentSlot, DurabilityLevel> levels(LocalPlayer player) {
        Map<EquipmentSlot, DurabilityLevel> levels = new EnumMap<>(EquipmentSlot.class);
        for (Mark mark : Mark.ALL) {
            levels.put(mark.slot, DurabilityLevel.of(player.getItemBySlot(mark.slot)));
        }
        return levels;
    }

    @Override
    public void render(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!isShown(minecraft)) {
            return;
        }
        if (NoticeSettings.durabilityMarks()) {
            renderMarks(graphics, minecraft, levels(minecraft.player));
        }
        WATCH.notice(Util.getMillis()).ifPresent(notice -> renderNotice(graphics, minecraft, notice));
    }

    private static void renderMarks(GuiGraphics graphics, Minecraft minecraft, Map<EquipmentSlot, DurabilityLevel> levels) {
        if (levels.values().stream().allMatch(level -> level == DurabilityLevel.NONE)) {
            return;
        }
        ScreenRectangle quests = QuestTrackerHudLayer.area(minecraft, graphics.guiWidth(), graphics.guiHeight());
        DurabilityMarksPlace.place(graphics.guiWidth(), graphics.guiHeight(), quests).ifPresent(place -> {
            int step = DurabilityMarksPlace.CELL + DurabilityMarksPlace.GAP;
            for (Mark mark : Mark.ALL) {
                int column = mark.ordinal() % DurabilityMarksPlace.COLUMNS;
                int row = mark.ordinal() / DurabilityMarksPlace.COLUMNS;
                drawMark(graphics, mark, levels.get(mark.slot), place.x() + column * step, place.y() + row * step);
            }
        });
    }

    private static void drawMark(GuiGraphics graphics, Mark mark, DurabilityLevel level, int x, int y) {
        if (level == DurabilityLevel.NONE) {
            return;
        }
        int size = DurabilityMarksPlace.CELL;
        graphics.fill(x, y, x + size, y + size, BACKGROUND);
        int color = color(level);
        if (level == DurabilityLevel.CRITICAL) {
            graphics.renderOutline(x, y, size, size, color);
        } else {
            graphics.fill(x, y + size - 1, x + size, y + size, color);
        }
        for (int row = 0; row < mark.rows.length; row++) {
            for (int column = 0; column < mark.rows[row].length(); column++) {
                if (mark.rows[row].charAt(column) == '#') {
                    graphics.fill(x + 2 + column, y + 2 + row, x + 3 + column, y + 3 + row, color);
                }
            }
        }
    }

    private static void renderNotice(GuiGraphics graphics, Minecraft minecraft, DurabilityWatch.Notice notice) {
        float alpha = Math.min(1, (DurabilityWatch.DURATION_MS - notice.since()) / (float) FADE_MS);
        if (alpha < MIN_TEXT_ALPHA) {
            return;
        }
        record Line(FormattedCharSequence text, int color) {
        }
        List<Line> lines = new ArrayList<>();
        int maxWidth = Math.min(MAX_TEXT_WIDTH, graphics.guiWidth() - 2 * DurabilityMarksPlace.MARGIN);
        for (DurabilityLevel level : new DurabilityLevel[]{DurabilityLevel.CRITICAL, DurabilityLevel.LOW}) {
            List<Component> names = new ArrayList<>();
            for (Mark mark : Mark.ALL) {
                if (notice.slots().get(mark.slot) == level) {
                    names.add(Component.translatable("hud.mitofus.durability.slot." + mark.slot.getName()));
                }
            }
            if (!names.isEmpty()) {
                Component list = ComponentUtils.formatList(names, Component.literal(", "));
                Component text = level == DurabilityLevel.CRITICAL ? Component.translatable("hud.mitofus.durability.critical", list)
                        : Component.translatable("hud.mitofus.durability.low", list);
                minecraft.font.split(text, maxWidth).forEach(part -> lines.add(new Line(part, color(level))));
            }
        }
        int width = lines.stream().mapToInt(line -> minecraft.font.width(line.text())).max().orElse(0);
        int height = lines.size() * LINE;
        int left = (graphics.guiWidth() - width) / 2;
        int top = graphics.guiHeight() / 2 - ABOVE_CROSSHAIR - height;
        ScreenRectangle quests = QuestTrackerHudLayer.area(minecraft, graphics.guiWidth(), graphics.guiHeight());
        if (quests != null && quests.intersection(new ScreenRectangle(left, top, width, height)) != null) {
            return; // the panel was dragged here; the marks still tell
        }
        for (Line line : lines) {
            graphics.drawCenteredString(minecraft.font, line.text(), graphics.guiWidth() / 2, top, UiStyle.withAlpha(line.color(), alpha));
            top += LINE;
        }
    }

    private static int color(DurabilityLevel level) {
        return level == DurabilityLevel.CRITICAL ? CRITICAL : LOW;
    }
}
