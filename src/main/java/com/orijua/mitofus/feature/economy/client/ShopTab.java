package com.orijua.mitofus.feature.economy.client;

import com.orijua.mitofus.core.client.MitofusButton;
import com.orijua.mitofus.core.client.MitofusEmptyState;
import com.orijua.mitofus.core.client.MitofusTab;
import com.orijua.mitofus.core.client.ScrollList;
import com.orijua.mitofus.core.client.UiStyle;
import com.orijua.mitofus.core.config.VrHelmetBalance;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.feature.economy.ClientOffer;
import com.orijua.mitofus.feature.economy.MoneyText;
import com.orijua.mitofus.feature.economy.OfferBuyPayload;
import com.orijua.mitofus.feature.economy.OfferEntry;
import com.orijua.mitofus.feature.economy.OfferRequestPayload;
import com.orijua.mitofus.feature.economy.OfferState;
import com.orijua.mitofus.feature.economy.TradeRules;
import com.orijua.mitofus.feature.economy.VrHelmetUnbind;
import com.orijua.mitofus.feature.economy.Wallet;
import com.orijua.mitofus.feature.vrhelmet.HelmetItem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * The Shop tab: the coins of the purse, the daily offer of rated equipment (bought straight into the inventory) and the
 * unbinding of the VR helmet held in the hand. It works in every world. It only shows what the server last sent
 * ({@link ClientOffer}); every button sends an order and waits for the new state.
 */
public class ShopTab extends MitofusTab {
    private static final int ROW = 22;
    private static final int LIST_TOP = 20;
    private static final int BUTTON_HEIGHT = 18;
    private static final int MESSAGE_ROW = 12;
    private static final int BAR_SPACE = 6;
    private static final int BUY_WIDTH = 54;
    private static final int RE_REQUEST_TICKS = 40;

    private final ScrollList scroll = new ScrollList(1);
    private OfferState shownState;
    private long shownCoins = -1L;
    private boolean shownHelmet;
    private int ticksSinceRequest = RE_REQUEST_TICKS;

    public ShopTab() {
        super(Component.translatable("tab.mitofus.shop"));
    }

    private static long today() {
        return TradeRules.day(Minecraft.getInstance().level.getGameTime());
    }

    private static boolean holdsBoundHelmet() {
        ItemStack stack = player().getMainHandItem();
        return stack.getItem() instanceof HelmetItem && stack.has(ModDataComponents.VR_HELMET_OWNER.get());
    }

    private int visibleRows() {
        return Math.max(1, (height - LIST_TOP - BUTTON_HEIGHT - MESSAGE_ROW - 4) / ROW);
    }

    private int rowTop(int visibleIndex) {
        return top + LIST_TOP + visibleIndex * ROW;
    }

    private boolean stateIsOld(OfferState state) {
        return today() != state.today();
    }

    @Override
    protected void addWidgets(Consumer<AbstractWidget> addWidget) {
        Optional<OfferState> current = ClientOffer.state();
        shownState = current.orElse(null);
        shownCoins = Wallet.balance(player());
        shownHelmet = holdsBoundHelmet();
        if (current.isEmpty()) {
            requestState();
        } else {
            OfferState state = current.get();
            List<OfferEntry> offer = state.offer();
            scroll.setVisibleRows(visibleRows());
            scroll.clamp(offer.size());
            for (int i = scroll.first(); i < scroll.end(offer.size()); i++) {
                int position = i;
                OfferEntry entry = offer.get(i);
                if (state.boughtToday().contains(entry.position())) {
                    continue;
                }
                Button buy = Button.builder(Component.translatable("screen.mitofus.shop.buy"),
                                pressed -> PacketDistributor.sendToServer(new OfferBuyPayload(entry.position(), entry.stack(), entry.price())))
                        .bounds(left + width - BAR_SPACE - BUY_WIDTH - 2, rowTop(position - scroll.first()) + 2, BUY_WIDTH, 16)
                        .build(MitofusButton::new);
                buy.active = !stateIsOld(state) && state.freeSlots() > 0 && shownCoins >= entry.price();
                addWidget.accept(buy);
            }
        }
        long price = VrHelmetUnbind.price(VrHelmetBalance.current());
        Component label = UiStyle.ellipsize(font(), Component.translatable("screen.mitofus.shop.unbind", MoneyText.iron(price)), width - 12);
        Button unbind = Button.builder(label, pressed -> UnbindConfirm.open(InteractionHand.MAIN_HAND))
                .bounds(left, top + height - BUTTON_HEIGHT, Math.min(width - BAR_SPACE, font().width(label) + 16), BUTTON_HEIGHT)
                .build(MitofusButton::new);
        unbind.active = shownHelmet;
        addWidget.accept(unbind);
    }

    private void requestState() {
        if (ticksSinceRequest >= RE_REQUEST_TICKS) {
            ticksSinceRequest = 0;
            PacketDistributor.sendToServer(new OfferRequestPayload());
        }
    }

    @Override
    public void tick() {
        ticksSinceRequest++;
        Optional<OfferState> current = ClientOffer.state();
        if (current.isEmpty() || stateIsOld(current.get())) {
            requestState();
        }
    }

    @Override
    public boolean mouseScrolled(double wheel) {
        scroll.setVisibleRows(visibleRows());
        return scroll.scroll(wheel, ClientOffer.state().map(state -> state.offer().size()).orElse(0));
    }

    /** Rebuild (the buttons) when the server sent a new state, the coins or the helmet in the hand changed. */
    @Override
    public boolean needsRebuild() {
        return ClientOffer.state().orElse(null) != shownState || Wallet.balance(player()) != shownCoins || holdsBoundHelmet() != shownHelmet;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY) {
        Component title = Component.translatable("screen.mitofus.shop.coins");
        UiStyle.heading(graphics, font(), title, left, top);
        int coinsX = left + font().width(title) + 8;
        int coinsWidth = CoinBalanceView.render(graphics, font(), Wallet.totalCopper(player()), coinsX, top + 1, UiStyle.GOLD);
        boolean overCoins = mouseX >= coinsX && mouseX < coinsX + coinsWidth && mouseY >= top - 4 && mouseY < top + 14;

        Optional<OfferState> current = ClientOffer.state();
        if (current.isEmpty()) {
            MitofusEmptyState.draw(graphics, font(), left, top + LIST_TOP, width, height - LIST_TOP - BUTTON_HEIGHT,
                    Component.translatable("screen.mitofus.shop.loading"), MitofusEmptyState.Kind.EMPTY);
        } else {
            drawOffer(graphics, current.get(), mouseX, mouseY, overCoins);
        }
        if (overCoins) {
            graphics.renderComponentTooltip(font(), CoinBalanceView.tooltip(), mouseX, mouseY);
        }
    }

    private void drawOffer(GuiGraphics graphics, OfferState state, int mouseX, int mouseY, boolean overCoins) {
        List<OfferEntry> offer = state.offer();
        Component freeSlots = Component.translatable("screen.mitofus.shop.free_slots", state.freeSlots());
        UiStyle.text(graphics, font(), freeSlots, left + width - BAR_SPACE - font().width(freeSlots), top + 2,
                state.freeSlots() == 0 ? UiStyle.BAD : UiStyle.MUTED);
        if (offer.isEmpty()) {
            MitofusEmptyState.draw(graphics, font(), left, top + LIST_TOP, width, height - LIST_TOP - BUTTON_HEIGHT,
                    Component.translatable("screen.mitofus.shop.no_offer"), MitofusEmptyState.Kind.EMPTY);
        }
        ItemStack hovered = ItemStack.EMPTY;
        int rowWidth = width - BAR_SPACE;
        for (int i = scroll.first(); i < scroll.end(offer.size()); i++) {
            OfferEntry entry = offer.get(i);
            int rowY = rowTop(i - scroll.first());
            boolean hover = mouseX >= left && mouseX < left + rowWidth - BUY_WIDTH - 6 && mouseY >= rowY && mouseY < rowY + ROW - 2;
            graphics.fill(left, rowY, left + rowWidth, rowY + ROW - 2, hover ? 0x40FFFFFF : 0x20FFFFFF);
            graphics.renderItem(entry.stack(), left + 3, rowY + 2);
            int nameColor = UiStyle.ratingNameColor(entry.stack());
            int textWidth = rowWidth - 24 - BUY_WIDTH - 8;
            graphics.drawString(font(), UiStyle.ellipsize(font(), entry.stack().getHoverName().copy().withColor(nameColor), textWidth),
                    left + 24, rowY + 2, nameColor);
            UiStyle.text(graphics, font(), MoneyText.iron(entry.price()), left + 24, rowY + 11, UiStyle.GOLD);
            if (state.boughtToday().contains(entry.position())) {
                Component bought = Component.translatable("screen.mitofus.shop.bought");
                UiStyle.text(graphics, font(), bought, left + rowWidth - 8 - font().width(bought), rowY + 7, UiStyle.GOOD);
            }
            if (hover) {
                hovered = entry.stack();
            }
        }
        scroll.renderBar(graphics, left + width - 3, top + LIST_TOP, visibleRows() * ROW - 2, offer.size());
        state.message().ifPresent(message -> UiStyle.text(graphics, font(), UiStyle.ellipsize(font(), message, width - BAR_SPACE),
                left, top + height - BUTTON_HEIGHT - MESSAGE_ROW, UiStyle.COOLDOWN));
        if (!hovered.isEmpty() && !overCoins) {
            graphics.renderTooltip(font(), hovered, mouseX, mouseY);
        }
    }
}
