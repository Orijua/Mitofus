package com.orijua.mitofus.feature.npc.client;

import com.orijua.mitofus.core.client.MitofusButton;
import com.orijua.mitofus.core.client.MitofusStyledScreen;
import com.orijua.mitofus.core.client.MitofusTab;
import com.orijua.mitofus.core.client.PanelFit;
import com.orijua.mitofus.core.client.UiStyle;
import com.orijua.mitofus.feature.economy.CommodityQuote;
import com.orijua.mitofus.feature.economy.SaleRequests;
import com.orijua.mitofus.feature.economy.TradeSellPayload;
import com.orijua.mitofus.feature.economy.client.CommodityTab;
import com.orijua.mitofus.feature.economy.client.TradeTab;
import com.orijua.mitofus.feature.economy.client.WalletRow;
import com.orijua.mitofus.feature.npc.GeneralMerchantMenu;
import com.orijua.mitofus.feature.npc.MerchantCommodityPayload;
import com.orijua.mitofus.feature.npc.MerchantGearPayload;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.List;

/**
 * The general merchant's window: the same Trade page as the journal, whose orders go through this window, and a page for the
 * plain good it buys. The last answer of the merchant and the wallet stay at the bottom.
 */
public class GeneralMerchantScreen extends AbstractContainerScreen<GeneralMerchantMenu> implements MitofusStyledScreen {
    private static final int MARGIN = 10;
    private static final int WANTED_WIDTH = 324;
    private static final int WANTED_HEIGHT = 220;
    private static final int MIN_WIDTH = 240;
    private static final int MIN_HEIGHT = 150;
    private static final int TABS_TOP = 20;
    private static final int TAB_HEIGHT = 16;
    private static final int BODY_TOP = 42;
    /** Room under the body: the merchant's answer and the wallet. */
    private static final int FOOTER = 34;

    private final List<MitofusTab> tabs;
    private int view;

    public GeneralMerchantScreen(GeneralMerchantMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        tabs = List.of(new TradeTab(this::sellGear), new CommodityTab(menu::quote, this::sellGoods));
        imageWidth = WANTED_WIDTH;
        imageHeight = WANTED_HEIGHT;
    }

    private void sellGear(List<TradeSellPayload.Entry> entries) {
        menu.clearMessage();
        PacketDistributor.sendToServer(new MerchantGearPayload(menu.containerId, new TradeSellPayload(entries)));
    }

    private void sellGoods(int units, CommodityQuote seen) {
        menu.clearMessage();
        PacketDistributor.sendToServer(new MerchantCommodityPayload(menu.containerId, SaleRequests.nextClientId(), units, seen));
    }

    /** Opens page {@code index}: 0 the equipment, 1 the plain good. */
    public void show(int index) {
        view = index;
        rebuildWidgets();
    }

    private MitofusTab current() {
        return tabs.get(view);
    }

    @Override
    protected void init() {
        PanelFit.Size size = PanelFit.fit(WANTED_WIDTH, WANTED_HEIGHT, width, height, MIN_WIDTH, MIN_HEIGHT);
        imageWidth = size.width();
        imageHeight = size.height();
        super.init();
        int tabWidth = (imageWidth - 2 * MARGIN - 4) / tabs.size();
        for (int i = 0; i < tabs.size(); i++) {
            int index = i;
            MitofusButton button = (MitofusButton) Button.builder(UiStyle.ellipsize(font, tabs.get(i).title(), tabWidth - 6), b -> show(index))
                    .bounds(leftPos + MARGIN + i * (tabWidth + 4), topPos + TABS_TOP, tabWidth, TAB_HEIGHT).build(MitofusButton::new);
            if (i == view) {
                button.select();
            }
            addRenderableWidget(button);
        }
        current().init(leftPos + MARGIN, topPos + BODY_TOP, imageWidth - 2 * MARGIN, imageHeight - BODY_TOP - FOOTER, this::addRenderableWidget);
    }

    @Override
    protected void containerTick() {
        if (current().needsRebuild()) {
            rebuildWidgets();
        }
        current().tick();
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && current().mouseClicked(mouseX, mouseY)) {
            rebuildWidgets();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (current().mouseScrolled(scrollY)) {
            rebuildWidgets();
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (current().keyPressed(keyCode, modifiers)) {
            rebuildWidgets();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        UiStyle.panel(graphics, leftPos, topPos, imageWidth, imageHeight);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int x = leftPos + MARGIN;
        int textWidth = imageWidth - 2 * MARGIN;
        int bottom = topPos + imageHeight;
        UiStyle.heading(graphics, font, title, x, topPos + 7);
        menu.message().ifPresent(message -> UiStyle.text(graphics, font, UiStyle.ellipsize(font, message, textWidth),
                x, bottom - FOOTER + 5, UiStyle.HEADING));
        Component walletTip = WalletRow.render(graphics, font, minecraft.player, x, bottom - 15, textWidth, mouseX, mouseY);
        if (walletTip != null) {
            setTooltipForNextRenderPass(font.split(walletTip, 200));
        }
        current().render(graphics, mouseX, mouseY);
    }
}
