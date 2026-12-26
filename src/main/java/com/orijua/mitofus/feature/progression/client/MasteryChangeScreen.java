package com.orijua.mitofus.feature.progression.client;

import com.orijua.mitofus.core.client.MitofusButton;
import com.orijua.mitofus.core.client.MitofusStyledScreen;
import com.orijua.mitofus.core.client.UiStyle;
import com.orijua.mitofus.core.config.MasteryBalance;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.economy.Money;
import com.orijua.mitofus.feature.economy.MoneyText;
import com.orijua.mitofus.feature.economy.Wallet;
import com.orijua.mitofus.feature.progression.JobDefinition;
import com.orijua.mitofus.feature.progression.MasteryPayload;
import com.orijua.mitofus.feature.progression.MasteryRules;
import com.orijua.mitofus.feature.progression.ProfessionService;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Optional;

/** With every place taken: what the new mastery gives and costs, and one button per mastery that could leave. Cancel changes nothing. */
final class MasteryChangeScreen extends Screen implements MitofusStyledScreen {
    private static final int WIDTH = 250;
    private static final int PADDING = 10;
    private static final int BUTTON = 18;

    private final Screen parent;
    private final ResourceLocation profession;
    private final Component gives;
    private List<FormattedCharSequence> lines = List.of();
    private int left;
    private int top;
    private int panelHeight;

    MasteryChangeScreen(Screen parent, ResourceLocation profession, Component gives) {
        super(Component.translatable("screen.mitofus.mastery.take_title", name(profession)));
        this.parent = parent;
        this.profession = profession;
        this.gives = gives;
    }

    /** What the next change costs: "free", or its gold. */
    static Component price(Player player) {
        int gold = MasteryRules.changeCost(ProfessionService.get(player), MasteryBalance.current());
        return gold == 0 ? Component.translatable("screen.mitofus.mastery.free") : MoneyText.iron(Money.iron(gold));
    }

    private static Component name(ResourceLocation id) {
        return Definitions.get(net.minecraft.client.Minecraft.getInstance().level, ModDatapackRegistries.JOB, id)
                .map(JobDefinition::name).orElse(Component.literal(id.toString()));
    }

    @Override
    protected void init() {
        Player player = minecraft.player;
        int gold = MasteryRules.changeCost(ProfessionService.get(player), MasteryBalance.current());
        boolean affordable = gold == 0 || Wallet.canAfford(player, Money.iron(gold));
        MutableComponent message = gives.copy().append("\n\n").append(Component.translatable("screen.mitofus.mastery.leave",
                MasteryBalance.current().capWithoutMastery())).append("\n").append(Component.translatable("screen.mitofus.mastery.price", price(player)));
        if (!affordable) {
            message.append("\n").append(Component.translatable("message.mitofus.mastery_poor"));
        }
        lines = font.split(message, WIDTH - 2 * PADDING);
        List<ResourceLocation> held = ProfessionService.get(player).masteries();
        panelHeight = PADDING + UiStyle.LINE + 4 + lines.size() * UiStyle.LINE + 8 + (held.size() + 1) * (BUTTON + 4) - 4 + PADDING;
        left = (width - WIDTH) / 2;
        top = Math.max(0, (height - panelHeight) / 2);
        int y = top + panelHeight - PADDING - (held.size() + 1) * (BUTTON + 4) + 4;
        for (ResourceLocation leaving : held) {
            Button button = Button.builder(Component.translatable("screen.mitofus.mastery.replace", name(leaving)), b -> {
                PacketDistributor.sendToServer(new MasteryPayload(profession, Optional.of(leaving)));
                onClose();
            }).bounds(left + PADDING, y, WIDTH - 2 * PADDING, BUTTON).build(MitofusButton::new);
            button.active = affordable;
            addRenderableWidget(button);
            y += BUTTON + 4;
        }
        addRenderableWidget(Button.builder(CommonComponents.GUI_CANCEL, b -> onClose())
                .bounds(left + PADDING, y, WIDTH - 2 * PADDING, BUTTON).build(MitofusButton::new));
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        UiStyle.panel(graphics, left, top, WIDTH, panelHeight);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int centerX = left + WIDTH / 2;
        int y = top + PADDING;
        graphics.drawCenteredString(font, title, centerX, y, UiStyle.HEADING);
        y += UiStyle.LINE + 4;
        for (FormattedCharSequence line : lines) {
            graphics.drawCenteredString(font, line, centerX, y, UiStyle.TEXT);
            y += UiStyle.LINE;
        }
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
