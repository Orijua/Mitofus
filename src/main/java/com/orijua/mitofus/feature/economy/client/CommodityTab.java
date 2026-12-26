package com.orijua.mitofus.feature.economy.client;

import com.orijua.mitofus.core.client.MitofusButton;
import com.orijua.mitofus.core.client.MitofusCard;
import com.orijua.mitofus.core.client.MitofusConfirmScreen;
import com.orijua.mitofus.core.client.MitofusTab;
import com.orijua.mitofus.core.client.UiStyle;
import com.orijua.mitofus.feature.economy.CommodityQuote;
import com.orijua.mitofus.feature.economy.CommodityService;
import com.orijua.mitofus.feature.economy.MoneyText;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The general merchant's page for the plain good: the price of one, what is left to sell today, how many to sell and what they
 * pay. The numbers are the server's quote; selling always asks first.
 */
public class CommodityTab extends MitofusTab {
    /** Sends an order for some units at the quote that was on screen. */
    @FunctionalInterface
    public interface Sender {
        void send(int units, CommodityQuote seen);
    }

    private static final int BUTTON_HEIGHT = 18;
    private static final int STEP_WIDTH = 20;
    private static final int MAX_WIDTH = 44;
    private static final int GAP = 4;

    private final Supplier<CommodityQuote> quote;
    private final Sender sender;
    private int units = 1;
    private CommodityQuote shownQuote;
    private int shownMost;
    private int shownUnits;

    public CommodityTab(Supplier<CommodityQuote> quote, Sender sender) {
        super(Component.translatable("screen.mitofus.merchant.goods"));
        this.quote = quote;
        this.sender = sender;
    }

    /** The most the player could sell now: what they carry, within what is left of the day. */
    private int most() {
        CommodityQuote now = quote.get();
        return Math.min(now.remaining(), CommodityService.carried(player(), now.item()));
    }

    @Override
    protected void addWidgets(Consumer<AbstractWidget> addWidget) {
        shownQuote = quote.get();
        shownMost = most();
        units = Math.clamp(units, Math.min(1, shownMost), shownMost);
        shownUnits = units;
        int y = top + height - BUTTON_HEIGHT;
        int x = left;
        addWidget.accept(button(Component.literal("-"), x, y, STEP_WIDTH, units > 1, () -> units--));
        x += STEP_WIDTH + GAP;
        addWidget.accept(button(Component.literal("+"), x, y, STEP_WIDTH, units < shownMost, () -> units++));
        x += STEP_WIDTH + GAP;
        addWidget.accept(button(Component.translatable("screen.mitofus.merchant.most"), x, y, MAX_WIDTH, units < shownMost, () -> units = shownMost));
        x += MAX_WIDTH + GAP;
        int sellWidth = Math.max(20, left + width - x);
        Component label = Component.translatable("screen.mitofus.trade.sell_selected", units, MoneyText.copper(shownQuote.payout(units)));
        addWidget.accept(button(UiStyle.ellipsize(font(), label, sellWidth - 6), x, y, sellWidth, units > 0, this::press));
    }

    private static Button button(Component label, int x, int y, int width, boolean active, Runnable action) {
        Button button = Button.builder(label, b -> action.run()).bounds(x, y, width, BUTTON_HEIGHT).build(MitofusButton::new);
        button.active = active;
        return button;
    }

    private void press() {
        CommodityQuote seen = shownQuote;
        int chosen = units;
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.setScreen(new MitofusConfirmScreen(minecraft.screen, Component.translatable("screen.mitofus.trade.confirm_title"),
                Component.translatable("screen.mitofus.merchant.confirm", chosen, seen.item().getDescription(),
                        MoneyText.copper(seen.payout(chosen))), () -> sender.send(chosen, seen)));
    }

    /** Also after a click on the amount, so its buttons and the total follow. */
    @Override
    public boolean needsRebuild() {
        return units != shownUnits || !quote.get().equals(shownQuote) || most() != shownMost;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY) {
        CommodityQuote now = quote.get();
        ItemStack icon = new ItemStack(now.item());
        MitofusCard.icon(graphics, icon, left, top);
        int textWidth = width - 24;
        line(graphics, now.item().getDescription(), left + 24, top, textWidth, UiStyle.HEADING);
        line(graphics, Component.translatable("screen.mitofus.merchant.unit_price", MoneyText.copper(now.unitCopper())),
                left + 24, top + UiStyle.LINE, textWidth, UiStyle.TEXT);
        int y = top + 2 * UiStyle.LINE + 2;
        line(graphics, Component.translatable("screen.mitofus.merchant.remaining", now.remaining(), now.dailyUnits()),
                left, y, width, now.remaining() > 0 ? UiStyle.TEXT : UiStyle.BAD);
        line(graphics, Component.translatable("screen.mitofus.merchant.carried", CommodityService.carried(player(), now.item())),
                left, y + UiStyle.LINE, width, UiStyle.MUTED);
        if (mouseX >= left && mouseX < left + 18 && mouseY >= top && mouseY < top + 18) {
            graphics.renderTooltip(font(), icon, mouseX, mouseY);
        }
    }

    private static void line(GuiGraphics graphics, Component text, int x, int y, int maxWidth, int color) {
        UiStyle.text(graphics, font(), UiStyle.ellipsize(font(), text, maxWidth), x, y, color);
    }
}
