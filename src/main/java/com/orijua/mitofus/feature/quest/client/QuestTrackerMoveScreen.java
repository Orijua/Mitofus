package com.orijua.mitofus.feature.quest.client;

import com.orijua.mitofus.core.client.MitofusButton;
import com.orijua.mitofus.core.client.MitofusStyledScreen;
import com.orijua.mitofus.core.client.UiStyle;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.List;

/** Drag the quest panel to a new place; Done keeps it, Restore puts it back at the top left. Opened from the Quests tab. */
public class QuestTrackerMoveScreen extends Screen implements MitofusStyledScreen {
    private static final int BUTTON_WIDTH = 90;

    private final Screen parent;
    private List<QuestTrackerHudLayer.Line> lines = List.of();
    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private double grabX;
    private double grabY;
    private boolean dragging;

    public QuestTrackerMoveScreen(Screen parent) {
        super(Component.translatable("screen.mitofus.quest_tracker_move"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        lines = minecraft.player == null ? List.of() : QuestTrackerHudLayer.lines(minecraft, minecraft.player, width);
        if (lines.isEmpty()) {
            lines = List.of(new QuestTrackerHudLayer.Line(Component.translatable("screen.mitofus.quest_tracker_sample"), false));
        }
        panelWidth = QuestTrackerHudLayer.width(minecraft, lines);
        panelHeight = QuestTrackerHudLayer.height(lines);
        panelX = QuestTrackerPosition.left(width, panelWidth);
        panelY = QuestTrackerPosition.top(height, panelHeight);
        int y = height / 2 + 10;
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose())
                .bounds(width / 2 - BUTTON_WIDTH - 4, y, BUTTON_WIDTH, 18).build(MitofusButton::new));
        addRenderableWidget(Button.builder(Component.translatable("screen.mitofus.quest_tracker_reset"), b -> {
                    QuestTrackerPosition.reset();
                    panelX = QuestTrackerPosition.left(width, panelWidth);
                    panelY = QuestTrackerPosition.top(height, panelHeight);
                })
                .bounds(width / 2 + 4, y, BUTTON_WIDTH, 18).build(MitofusButton::new));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && mouseX >= panelX && mouseX < panelX + panelWidth && mouseY >= panelY && mouseY < panelY + panelHeight) {
            dragging = true;
            grabX = mouseX - panelX;
            grabY = mouseY - panelY;
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (dragging) {
            int margin = QuestTrackerPosition.MARGIN;
            panelX = Math.clamp((int) Math.round(mouseX - grabX), margin, Math.max(margin, width - panelWidth - margin));
            panelY = Math.clamp((int) Math.round(mouseY - grabY), margin, Math.max(margin, height - panelHeight - margin));
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (dragging) {
            dragging = false;
            QuestTrackerPosition.set(panelX, panelY, width, height, panelWidth, panelHeight);
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, height / 2 - 20, UiStyle.HEADING);
        graphics.drawCenteredString(font, Component.translatable("screen.mitofus.quest_tracker_hint"), width / 2, height / 2 - 6, UiStyle.TEXT);
        QuestTrackerHudLayer.draw(graphics, minecraft, lines, panelX, panelY);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
