package com.orijua.mitofus.feature.talent.client;

import com.orijua.mitofus.core.client.MitofusButton;
import com.orijua.mitofus.core.client.MitofusConfirmScreen;
import com.orijua.mitofus.core.client.MitofusStyledScreen;
import com.orijua.mitofus.core.client.UiStyle;
import com.orijua.mitofus.feature.progression.PlayerClassDefinition;
import com.orijua.mitofus.feature.talent.TalentScrollChoicesPayload;
import com.orijua.mitofus.feature.talent.TalentScrollRefundPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * The Talent Scroll chooser: one button per equipped branch with the talent points its refund gives back (greyed out when there are
 * none), and Cancel. A branch asks for confirmation first; closing or cancelling sends nothing, so the scroll stays.
 */
public final class TalentScrollScreen extends Screen implements MitofusStyledScreen {
    private static final int WIDTH = 230;
    private static final int PADDING = 10;
    private static final int BUTTON_HEIGHT = 18;

    private final TalentScrollChoicesPayload choices;
    private List<FormattedCharSequence> lines = List.of();
    private int left;
    private int top;
    private int height;

    private TalentScrollScreen(TalentScrollChoicesPayload choices) {
        super(Component.translatable("screen.mitofus.talent_scroll_title"));
        this.choices = choices;
    }

    /** Client only: opens the chooser with what the server worked out. */
    public static void show(TalentScrollChoicesPayload choices) {
        Minecraft.getInstance().setScreen(new TalentScrollScreen(choices));
    }

    @Override
    protected void init() {
        lines = font.split(Component.translatable("screen.mitofus.talent_scroll_info"), WIDTH - 2 * PADDING);
        int rows = choices.branches().size() + 1;
        height = PADDING + UiStyle.LINE + 4 + lines.size() * UiStyle.LINE + 8 + rows * (BUTTON_HEIGHT + 4) - 4 + PADDING;
        left = (width - WIDTH) / 2;
        top = (super.height - height) / 2;
        int y = top + height - PADDING - rows * (BUTTON_HEIGHT + 4) + 4;
        for (int i = 0; i < choices.branches().size(); i++) {
            ResourceLocation branch = choices.branches().get(i);
            int points = choices.points().get(i);
            Component name = PlayerClassDefinition.nameOf(Minecraft.getInstance().level, branch);
            Button button = addRenderableWidget(Button.builder(Component.translatable("screen.mitofus.talent_scroll_branch", name, points),
                            b -> confirm(branch, name, points))
                    .bounds(left + PADDING, y, WIDTH - 2 * PADDING, BUTTON_HEIGHT).build(MitofusButton::new));
            button.active = points > 0;
            if (!button.active) {
                button.setTooltip(Tooltip.create(Component.translatable("screen.mitofus.talent_scroll_branch_empty")));
            }
            y += BUTTON_HEIGHT + 4;
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose())
                .bounds(left + PADDING, y, WIDTH - 2 * PADDING, BUTTON_HEIGHT).build(MitofusButton::new));
    }

    private void confirm(ResourceLocation branch, Component name, int points) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.setScreen(new MitofusConfirmScreen(this, Component.translatable("screen.mitofus.talent_scroll_confirm_title", name),
                Component.translatable("screen.mitofus.talent_scroll_confirm", name, points),
                () -> {
                    PacketDistributor.sendToServer(new TalentScrollRefundPayload(choices.token(), branch));
                    minecraft.tell(() -> minecraft.setScreen(null));
                }));
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        UiStyle.panel(graphics, left, top, WIDTH, height);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int centerX = left + WIDTH / 2;
        int y = top + PADDING;
        graphics.drawCenteredString(font, title, centerX, y, UiStyle.HEADING);
        y += UiStyle.LINE;
        graphics.fill(left + PADDING, y, left + WIDTH - PADDING, y + 1, UiStyle.LINE_SOFT);
        y += 4;
        for (FormattedCharSequence line : lines) {
            graphics.drawCenteredString(font, line, centerX, y, UiStyle.TEXT);
            y += UiStyle.LINE;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
