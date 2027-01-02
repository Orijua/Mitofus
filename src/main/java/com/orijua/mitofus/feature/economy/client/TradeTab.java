package com.orijua.mitofus.feature.economy.client;

import com.orijua.mitofus.core.client.MitofusButton;
import com.orijua.mitofus.core.client.MitofusConfirmScreen;
import com.orijua.mitofus.core.client.MitofusTab;
import com.orijua.mitofus.core.client.MitofusEmptyState;
import com.orijua.mitofus.core.client.ScrollList;
import com.orijua.mitofus.core.client.UiStyle;
import com.orijua.mitofus.core.config.TradeBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.economy.Money;
import com.orijua.mitofus.feature.economy.MoneyText;
import com.orijua.mitofus.feature.economy.SaleSelection;
import com.orijua.mitofus.feature.economy.TradeGoods;
import com.orijua.mitofus.feature.economy.TradeRules;
import com.orijua.mitofus.feature.economy.TradeSaturation;
import com.orijua.mitofus.feature.economy.TradeSellPayload;
import com.orijua.mitofus.feature.economy.TradeService;
import com.orijua.mitofus.feature.equipment.AppraisalService;
import com.orijua.mitofus.feature.equipment.ItemRating;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;

/**
 * The Trade tab: the equipment in the inventory that can be sold, with check boxes, what each piece pays in Mitofus
 * gold and the total of the chosen ones (the pieces of the same kind pay a little less each, as the server will
 * count them). One button sells what is chosen. The prices are the server's own rules read here to show them; the server
 * decides again when the order arrives. If a chosen piece is epic or better, it asks to confirm. In the journal the pieces
 * can also be marked by quality ({@link QualitySelector}); such a list always asks to confirm.
 */
public class TradeTab extends MitofusTab {
    private static final int ROW = 24;
    /** The wallet is in the journal's bottom bar, so the list starts at the top. */
    private static final int LIST_TOP = 0;
    private static final int BUTTON_ROW = 22;
    private static final int BAR_SPACE = 6;
    private static final int BUTTON_HEIGHT = 18;
    private static final int ALL_WIDTH = 44;
    private static final int NONE_WIDTH = 52;
    private static final int ROW_FILL = 0x30FFFFFF;
    private static final int ROW_HOVER = 0x50FFFFFF;
    private static final int ROW_SELECTED = 0x70A0C8FF;

    private final ScrollList scroll = new ScrollList(4);
    /** The chosen slots with a copy of the piece the player saw in each. */
    private final TreeMap<Integer, ItemStack> chosen = new TreeMap<>();
    /** Price of each chosen slot inside the batch (set in addWidgets, same source as the button total). */
    private final Map<Integer, Long> batchPrices = new java.util.HashMap<>();
    private TradeSaturation shownSaturation = TradeSaturation.EMPTY;
    private boolean dirty;
    /** The numbers the prices on screen were worked out with: a /reload that changes them refreshes the tab and a sale is not sent with prices nobody saw. */
    private TradeBalance shownBalance;

    /** Where the order goes: straight to the server from the journal, through the open window at a merchant. */
    private final Consumer<List<TradeSellPayload.Entry>> sender;
    /** Marking by quality: only in the journal, null at a merchant. */
    @Nullable
    private final QualitySelector quality;
    private boolean toggleInRow;

    public TradeTab() {
        this(entries -> PacketDistributor.sendToServer(new TradeSellPayload(entries)), true);
    }

    public TradeTab(Consumer<List<TradeSellPayload.Entry>> sender) {
        this(sender, false);
    }

    private TradeTab(Consumer<List<TradeSellPayload.Entry>> sender, boolean byQuality) {
        super(Component.translatable("tab.mitofus.trade"));
        this.sender = sender;
        this.quality = byQuality ? new QualitySelector(chosen, () -> dirty = true) : null;
    }

    /** The slots 0 to 35 with a piece that can be sold: the hotbar (0 to 8) first, then the rest of the inventory. */
    private static List<Integer> slots() {
        return TradeGoods.sellableSlots(player().getInventory());
    }

    private static long today() {
        return TradeRules.day(Minecraft.getInstance().level.getGameTime());
    }

    private int visibleRows() {
        return Math.max(1, (height - LIST_TOP - BUTTON_ROW - qualityHeight()) / ROW);
    }

    private int qualityHeight() {
        return quality == null ? 0 : quality.height(font(), width - BAR_SPACE, toggleInRow);
    }

    private int rowTop(int visibleIndex) {
        return top + LIST_TOP + visibleIndex * ROW;
    }

    private boolean hovered(double mouseX, double mouseY, int y) {
        return mouseX >= left && mouseX < left + width - BAR_SPACE && mouseY >= y && mouseY < y + ROW - 2;
    }

    /** Drops the chosen slots whose piece is not the one that was seen any more or cannot be sold; true if any went. */
    private boolean prune() {
        Inventory inventory = player().getInventory();
        boolean changed = quality != null && quality.dropNewlyHeld(inventory);
        Iterator<Map.Entry<Integer, ItemStack>> it = chosen.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<Integer, ItemStack> entry = it.next();
            ItemStack now = inventory.getItem(entry.getKey());
            if (now.isEmpty() || TradeGoods.refusal(now).isPresent() || !ItemStack.matches(now, entry.getValue())) {
                it.remove();
                changed = true;
            }
        }
        return changed;
    }

    private static List<ItemStack> stacksOf(TreeMap<Integer, ItemStack> chosen) {
        return new ArrayList<>(chosen.values());
    }

    private static boolean allPayable(long[] prices, TradeBalance balance) {
        for (long price : prices) {
            if (!TradeRules.payableIron(price, balance)) {
                return false;
            }
        }
        return true;
    }

    @Override
    protected void addWidgets(Consumer<AbstractWidget> addWidget) {
        prune();
        dirty = false;
        shownSaturation = TradeService.saturation(player());
        TradeBalance balance = TradeBalance.current();
        shownBalance = balance;
        long[] prices = TradeGoods.salePrices(stacksOf(chosen), shownSaturation, today(), balance);
        batchPrices.clear();
        int n = 0;
        for (int slot : chosen.keySet()) {
            batchPrices.put(slot, prices[n++]);
        }
        long total = TradeRules.total(prices);
        int y = top + height - BUTTON_HEIGHT;
        addWidget.accept(button(Component.translatable("screen.mitofus.trade.select_all"), left, y, ALL_WIDTH, true, () -> {
            chosen.clear();
            Inventory inventory = player().getInventory();
            for (int slot : slots()) {
                chosen.put(slot, inventory.getItem(slot).copy());
            }
            markedByHand();
        }));
        addWidget.accept(button(Component.translatable("screen.mitofus.trade.select_none"), left + ALL_WIDTH + 4, y, NONE_WIDTH, true, () -> {
            chosen.clear();
            markedByHand();
        }));
        int sellX = left + ALL_WIDTH + NONE_WIDTH + 8;
        int sellWidth = Math.max(20, width - BAR_SPACE - ALL_WIDTH - NONE_WIDTH - 8);
        if (quality != null) {
            int toggle = quality.widthInButtonRow(font(), sellWidth);
            toggleInRow = toggle > 0;
            if (toggleInRow) {
                quality.addToggle(font(), sellX, y, addWidget);
                sellX += toggle;
                sellWidth -= toggle;
            }
            quality.addPanel(font(), left, y, width - BAR_SPACE, toggleInRow, addWidget);
        }
        Component label = Component.translatable("screen.mitofus.trade.sell_selected", chosen.size(), MoneyText.iron(total));
        label = UiStyle.ellipsize(font(), label, sellWidth - 6);
        boolean active = !chosen.isEmpty() && allPayable(prices, balance);
        addWidget.accept(button(label, sellX, y, sellWidth, active, this::press));
    }

    /** All and None make the list an ordinary one again, also after marking by quality. */
    private void markedByHand() {
        if (quality != null) {
            quality.forget();
        }
        dirty = true;
    }

    private boolean preparedByQuality() {
        return quality != null && quality.prepared();
    }

    /** The prices on screen are old: show the new ones first, and say so when the list was prepared by quality. */
    private void showChanged() {
        dirty = true;
        if (preparedByQuality()) {
            quality.warnChanged();
        }
    }

    @Override
    public void onLeave() {
        if (quality != null) {
            quality.reset();
        }
    }

    private Button button(Component label, int x, int y, int buttonWidth, boolean active, Runnable action) {
        Button button = Button.builder(label, b -> action.run())
                .bounds(x, y, buttonWidth, BUTTON_HEIGHT)
                .build(MitofusButton::new);
        button.active = active;
        return button;
    }

    private void press() {
        prune();
        if (chosen.isEmpty()) {
            return;
        }
        // The prices of this moment (live saturation), not the ones the tab was built with: the server rejects any other.
        TradeBalance balance = TradeBalance.current();
        if (!balance.equals(shownBalance)) {
            showChanged(); // the prices changed under the player's eyes: show the new ones first
            return;
        }
        long[] prices = TradeGoods.salePrices(stacksOf(chosen), TradeService.saturation(player()), today(), balance);
        if (!TradeRules.sameAsShown(batchPrices, new ArrayList<>(chosen.keySet()), prices)) {
            showChanged(); // something the price depends on changed (equipment levels, saturation...): show the new prices first
            return;
        }
        if (!allPayable(prices, balance)) {
            return;
        }
        if (preparedByQuality()) {
            confirmPrepared();
            return;
        }
        List<TradeSellPayload.Entry> entries = new ArrayList<>();
        boolean needsConfirm = false;
        boolean hidesPower = false;
        int i = 0;
        for (Map.Entry<Integer, ItemStack> entry : chosen.entrySet()) {
            ItemStack seen = entry.getValue().copy();
            entries.add(new TradeSellPayload.Entry(entry.getKey(), seen, prices[i++]));
            // A legendary or better piece that is not appraised in full asks first, without saying which rating it is.
            if (AppraisalService.hidesPower(seen)) {
                hidesPower = true;
            }
            // The confirmation follows the rating the player can see: an unappraised piece shows none.
            ItemRating rating = AppraisalService.visibleRating(seen).orElse(null);
            if (rating != null && rating.ordinal() >= ItemRating.EPIC.ordinal()) {
                needsConfirm = true;
            }
        }
        batchPrices.clear();
        int n = 0;
        for (int slot : chosen.keySet()) {
            batchPrices.put(slot, prices[n++]);
        }
        long total = TradeRules.total(prices);
        int count = entries.size();
        Runnable send = () -> {
            sender.accept(entries);
            chosen.clear();
            dirty = true;
        };
        if (!needsConfirm && !hidesPower) {
            send.run();
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.setScreen(new MitofusConfirmScreen(minecraft.screen,
                Component.translatable("screen.mitofus.trade.confirm_title"),
                hidesPower
                        ? Component.translatable("screen.mitofus.trade.confirm_hidden_power", count, MoneyText.iron(total))
                        : Component.translatable("screen.mitofus.trade.confirm_sell", count, MoneyText.iron(total)), send));
    }

    /**
     * A list prepared by quality always asks, and says how many pieces of each protected kind it has. The answer is checked
     * again against the inventory and the prices of that moment: if anything changed, nothing is sent.
     */
    private void confirmPrepared() {
        Inventory inventory = player().getInventory();
        SaleSelection.Order order = SaleSelection.Order.of(chosen, inventory, TradeService.saturation(player()), today(), TradeBalance.current());
        boolean hidesPower = chosen.values().stream().anyMatch(AppraisalService::hidesPower);
        MutableComponent message = Component.translatable(hidesPower ? "screen.mitofus.trade.confirm_hidden_power"
                : "screen.mitofus.trade.confirm_sell", order.entries().size(), MoneyText.iron(order.total()));
        if (!order.protectedPieces().isEmpty()) {
            MutableComponent counts = Component.empty();
            for (SaleSelection.Protection protection : SaleSelection.Protection.values()) {
                Integer pieces = order.protectedPieces().get(protection);
                if (pieces != null) {
                    counts.append(counts.getSiblings().isEmpty() ? "" : " · ").append(Component.translatable(protection.countLangKey(), pieces));
                }
            }
            message.append("\n").append(Component.translatable("screen.mitofus.trade.quality.caution", counts).withColor(UiStyle.BAD));
            if (order.countsOverlap(inventory.selected)) {
                message.append("\n").append(Component.translatable("screen.mitofus.trade.quality.overlap"));
            }
        }
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.setScreen(new MitofusConfirmScreen(minecraft.screen, Component.translatable("screen.mitofus.trade.confirm_title"), message, () -> {
            if (!order.stillTrue(player().getInventory(), TradeService.saturation(player()), today(), TradeBalance.current())) {
                prune();
                showChanged();
                return;
            }
            sender.accept(order.entries());
            quality.reset();
            dirty = true;
        }).startOnNo());
    }

    @Override
    public boolean mouseScrolled(double wheel) {
        scroll.setVisibleRows(visibleRows());
        return scroll.scroll(wheel, slots().size());
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY) {
        List<Integer> slots = slots();
        scroll.setVisibleRows(visibleRows());
        scroll.clamp(slots.size());
        for (int i = scroll.first(); i < scroll.end(slots.size()); i++) {
            if (hovered(mouseX, mouseY, rowTop(i - scroll.first()))) {
                int slot = slots.get(i);
                if (chosen.remove(slot) == null) {
                    chosen.put(slot, player().getInventory().getItem(slot).copy());
                }
                dirty = true;
                return true;
            }
        }
        return false;
    }

    /** Rebuild (the button) when the choice or a chosen piece changed, or the saturation did. */
    @Override
    public boolean needsRebuild() {
        return prune() || dirty || !TradeService.saturation(player()).equals(shownSaturation) || !TradeBalance.current().equals(shownBalance);
    }

    /** Page Up / Page Down scroll the list a page at a time. */
    @Override
    public boolean keyPressed(int keyCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_PAGE_DOWN) {
            return scroll.page(1, slots().size());
        }
        if (keyCode == GLFW.GLFW_KEY_PAGE_UP) {
            return scroll.page(-1, slots().size());
        }
        return false;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY) {
        if (quality != null) {
            quality.render(graphics, font(), left, top + height - BUTTON_HEIGHT, width - BAR_SPACE, toggleInRow);
        }
        List<Integer> slots = slots();
        if (slots.isEmpty()) {
            MitofusEmptyState.draw(graphics, font(), left, top + LIST_TOP, width, height - LIST_TOP,
                    Component.translatable("screen.mitofus.trade.empty"), MitofusEmptyState.Kind.EMPTY);
            return;
        }
        scroll.setVisibleRows(visibleRows());
        scroll.clamp(slots.size());
        TradeBalance balance = TradeBalance.current();
        TradeSaturation saturation = TradeService.saturation(player());
        long today = today();
        List<Component> tooltip = null;
        ItemStack tooltipStack = ItemStack.EMPTY;
        for (int i = scroll.first(); i < scroll.end(slots.size()); i++) {
            int y = rowTop(i - scroll.first());
            int slot = slots.get(i);
            ItemStack stack = player().getInventory().getItem(slot);
            boolean hover = hovered(mouseX, mouseY, y);
            List<Component> tip = renderRow(graphics, stack, y, chosen.containsKey(slot), batchPrices.get(slot), hover, saturation, today, balance);
            if (hover) {
                tooltip = tip == null ? List.of() : tip;
                tooltipStack = stack;
            }
        }
        scroll.renderBar(graphics, left + width - 3, top + LIST_TOP, visibleRows() * ROW - 2, slots.size());
        if (tooltip != null) {
            // The same tooltip as in the inventory, with the trade notes (saturation, wear) added at the end.
            List<Component> lines = new ArrayList<>(Screen.getTooltipFromItem(Minecraft.getInstance(), tooltipStack));
            lines.addAll(tooltip);
            graphics.renderTooltip(font(), lines, tooltipStack.getTooltipImage(), tooltipStack, mouseX, mouseY);
        }
    }

    /** Draws one two-line row; returns the lines its tooltip would show, or null for none. */
    private List<Component> renderRow(GuiGraphics graphics, ItemStack stack, int y, boolean isChosen, Long batchPrice, boolean hover,
                                      TradeSaturation saturation, long today, TradeBalance balance) {
        int rowWidth = width - BAR_SPACE;
        graphics.fill(left, y, left + rowWidth, y + ROW - 2, isChosen ? ROW_SELECTED : hover ? ROW_HOVER : ROW_FILL);
        UiStyle.checkbox(graphics, left + 3, y + (ROW - 2 - 9) / 2, isChosen);
        graphics.renderItem(stack, left + 15, y + 3);

        int nameColor = UiStyle.ratingNameColor(stack);
        int textX = left + 35;
        int maxWidth = rowWidth - 35 - 4;
        graphics.drawString(font(), UiStyle.ellipsize(font(), stack.getHoverName().copy().withColor(nameColor), maxWidth),
                textX, y + 3, nameColor);

        long sell = isChosen && batchPrice != null ? batchPrice : TradeGoods.price(stack, saturation, today, balance);
        Component price = Component.translatable("screen.mitofus.trade.sell_price", MoneyText.iron(sell));
        int percent = TradeRules.saturationPercent(saturation.pressure(TradeGoods.key(stack), today, balance), balance);
        List<Component> tip = new ArrayList<>();
        if (percent < 100) {
            // The "(NN %)" keeps its place at the end of the row; a long price gives way (with "…") so neither leaves the row.
            Component saturationText = Component.translatable("screen.mitofus.trade.saturation", percent);
            Component shownPrice = UiStyle.ellipsize(font(), price, Math.max(20, maxWidth - 4 - font().width(saturationText)));
            graphics.drawString(font(), shownPrice, textX, y + 13, UiStyle.TEXT);
            graphics.drawString(font(), saturationText, textX + font().width(shownPrice) + 4, y + 13, UiStyle.BAD);
            tip.add(Component.translatable("screen.mitofus.trade.tip.saturation"));
        } else {
            graphics.drawString(font(), UiStyle.ellipsize(font(), price, maxWidth), textX, y + 13, UiStyle.TEXT);
        }
        int wear = TradeRules.durabilityPercent(TradeGoods.durability(stack, balance));
        if (wear < 100) {
            tip.add(Component.translatable("screen.mitofus.trade.tip.durability", wear));
        }
        return tip.isEmpty() ? null : tip;
    }
}
