package com.orijua.mitofus.feature.progression.client;

import com.orijua.mitofus.core.client.MitofusButton;
import com.orijua.mitofus.core.client.MitofusTab;
import com.orijua.mitofus.core.client.UiStyle;
import com.orijua.mitofus.core.config.Balance;
import com.orijua.mitofus.feature.vrhelmet.VrHelmetRules;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.progression.AllocateStatPayload;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.economy.Money;
import com.orijua.mitofus.feature.economy.MoneyText;
import com.orijua.mitofus.feature.economy.Wallet;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.progression.ProgressionRules;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.progression.StatEffects;
import com.orijua.mitofus.feature.progression.StatModifier;
import com.orijua.mitofus.feature.progression.StatSource;
import com.orijua.mitofus.feature.progression.StatType;
import com.orijua.mitofus.feature.progression.XpRate;
import com.orijua.mitofus.feature.progression.XpRateRules;
import com.orijua.mitofus.feature.progression.XpRateService;
import com.orijua.mitofus.feature.progression.XpRateText;
import com.orijua.mitofus.core.config.PassiveXpBalance;
import java.util.OptionalLong;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import com.orijua.mitofus.core.client.MitofusConfirmScreen;
import com.orijua.mitofus.feature.quest.QuestService;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/** Level, XP, resources and a provisional attribute distribution. */
public class StatusTab extends MitofusTab {
    private static final int STATS_TOP = StatusLayout.STATS_TOP;
    private static final int COIN_ICON = 9;

    private final List<Button> plusButtons = new ArrayList<>();
    private final List<Button> minusButtons = new ArrayList<>();
    private final int[] pending = new int[StatType.values().length];
    private Button confirm;
    /** Height of each stat row: 18 when the window has room, tighter when the screen is small. */
    private int statRow = StatusLayout.MAX_STAT_ROW;

    public StatusTab() {
        super(Component.translatable("tab.mitofus.status"));
    }

    private static PlayerStats stats() {
        return player().getData(ModAttachments.PLAYER_STATS);
    }

    @Override
    protected void addWidgets(Consumer<AbstractWidget> addWidget) {
        plusButtons.clear();
        minusButtons.clear();
        statRow = StatusLayout.statRow(height, StatType.values().length);
        StatType[] types = StatType.values();
        for (int i = 0; i < types.length; i++) {
            StatType stat = types[i];
            int y = top + STATS_TOP + i * statRow - 4;
            Button plus = Button.builder(Component.literal("+"), b -> adjust(stat, true))
                    .bounds(left + width - 18, y, 16, Math.min(16, statRow))
                    .tooltip(Tooltip.create(describe(stat).copy().append("\n").append(Component.translatable("screen.mitofus.allocate_hint"))))
                    .build(MitofusButton::new);
            Button minus = Button.builder(Component.literal("−"), b -> adjust(stat, false))
                    .bounds(left + width - 36, y, 16, Math.min(16, statRow))
                    .tooltip(Tooltip.create(Component.translatable("screen.mitofus.unallocate_hint")))
                    .build(MitofusButton::new);
            minusButtons.add(minus);
            plusButtons.add(plus);
            addWidget.accept(minus);
            addWidget.accept(plus);
        }
        confirm = Button.builder(Component.translatable("screen.mitofus.confirm_allocation"), b -> confirmAllocation())
                .bounds(left + width - 116, top + StatusLayout.POINTS_Y - 4, 114, 16)
                .build(MitofusButton::new);
        addWidget.accept(confirm);
        tick();
    }

    @Override
    public void tick() {
        int total = pendingPoints();
        int available = stats().freePoints();
        plusButtons.forEach(button -> button.active = total < available);
        for (int i = 0; i < pending.length; i++) {
            minusButtons.get(i).active = pending[i] > 0;
        }
        confirm.active = total > 0 && total <= available;
    }

    private int pendingPoints() {
        return Arrays.stream(pending).sum();
    }

    public boolean hasPendingAllocation() {
        return pendingPoints() > 0;
    }

    public void discardAllocation() {
        Arrays.fill(pending, 0);
    }

    private void adjust(StatType stat, boolean add) {
        int index = stat.ordinal();
        if (add) {
            pending[index] += Math.min(pointsPerClick(), Math.max(0, stats().freePoints() - pendingPoints()));
        } else {
            pending[index] = Math.max(0, pending[index] - pointsPerClick());
        }
        tick();
    }

    private void confirmAllocation() {
        PacketDistributor.sendToServer(new AllocateStatPayload(Arrays.stream(pending).boxed().toList()));
        discardAllocation();
        tick();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY) {
        PlayerStats stats = stats();
        PlayerStats effective = ProgressionService.effectiveStats(player());
        int half = left + width / 2;

        UiStyle.heading(graphics, font(), Component.translatable("screen.mitofus.level", stats.level()), left, top);
        ProgressionRules.XpProgress progress = ProgressionRules.progress(Balance.current(), stats);
        Component xpText = Component.translatable("screen.mitofus.xp", progress.xp(), progress.needed());
        int xpTextX = left + width - font().width(xpText);
        UiStyle.bar(graphics, half, top + 2, xpTextX - 6 - half, 4, progress.xp() / (float) progress.needed(), UiStyle.XP);
        UiStyle.text(graphics, font(), xpText, xpTextX, top, UiStyle.TEXT);
        boolean overXp = mouseX >= left && mouseX < left + width && mouseY >= top - 2 && mouseY < top + 10;

        renderMana(graphics, half);
        int available = Math.max(0, stats.freePoints() - pendingPoints());
        UiStyle.text(graphics, font(), Component.translatable("screen.mitofus.free_points", available), left,
                top + StatusLayout.POINTS_Y, available > 0 ? UiStyle.GOOD : UiStyle.MUTED);

        StatType[] types = StatType.values();
        StatType hovered = null;
        for (int i = 0; i < types.length; i++) {
            int y = top + STATS_TOP + i * statRow;
            UiStyle.text(graphics, font(), types[i].displayName(), left, y, UiStyle.TEXT);
            int proposed = pending[i];
            String value = String.valueOf(stats.get(types[i]));
            if (proposed > 0) {
                value += " +" + proposed;
            }
            UiStyle.text(graphics, font(), Component.literal(value), left + width - 100, y, UiStyle.GOLD);
            int bonus = effective.get(types[i]) - stats.get(types[i]);
            // A penalty (title "Noble Scourge": -50 intelligence) shows in red; the total never goes below 0.
            if (bonus != 0) {
                UiStyle.text(graphics, font(), Component.literal((bonus > 0 ? "+" : "") + bonus), left + width - 61, y, bonus > 0 ? UiStyle.GOOD : UiStyle.BAD);
            }
            if (mouseX >= left && mouseX < left + width - 36 && mouseY >= y - 4 && mouseY < y + statRow - 4) {
                hovered = types[i];
            }
        }
        Component moneyTip = renderMoney(graphics, mouseX, mouseY);
        if (moneyTip != null) {
            graphics.renderTooltip(font(), font().split(moneyTip, 200), mouseX, mouseY);
        } else if (overXp) {
            graphics.renderTooltip(font(), font().split(xpTooltip(progress), 220), mouseX, mouseY);
        } else if (hovered != null) {
            graphics.renderTooltip(font(), tooltip(hovered), mouseX, mouseY);
        }
    }

    /**
     * The bottom row: the money at the far right. Returns its tooltip when the mouse is over
     * it, else null.
     */
    private Component renderMoney(GuiGraphics graphics, int mouseX, int mouseY) {
        int rowY = top + height - 14;
        // The money as small coin icons with their amounts (only the coins that are not zero, the iron one if all are).
        long[] coins = Money.coinsOfCopper(Wallet.totalCopper(player()));
        net.minecraft.world.item.Item[] icons = {ModItems.DIAMOND_COIN.get(), ModItems.GOLD_COIN.get(), ModItems.IRON_COIN.get(), ModItems.COPPER_COIN.get()};
        List<Integer> shown = new ArrayList<>();
        for (int i = 0; i < coins.length; i++) {
            if (coins[i] > 0L) {
                shown.add(i);
            }
        }
        if (shown.isEmpty()) {
            shown.add(3);
        }
        int moneyWidth = 0;
        for (int i : shown) {
            moneyWidth += COIN_ICON + 2 + font().width(Money.format(coins[i])) + 5;
        }
        moneyWidth -= 5;
        int available = Math.max(1, width);
        float scale = moneyWidth <= available ? 1.0f : Math.max(0.5f, available / (float) moneyWidth);
        int right = left + width;
        graphics.pose().pushPose();
        graphics.pose().translate(right, rowY, 0.0f);
        graphics.pose().scale(scale, scale, 1.0f);
        int coinX = -moneyWidth;
        for (int i : shown) {
            graphics.pose().pushPose();
            graphics.pose().translate(coinX, -1, 0.0f);
            graphics.pose().scale(COIN_ICON / 16.0f, COIN_ICON / 16.0f, 1.0f);
            graphics.renderFakeItem(new net.minecraft.world.item.ItemStack(icons[i]), 0, 0);
            graphics.pose().popPose();
            String amount = Money.format(coins[i]);
            UiStyle.text(graphics, font(), Component.literal(amount), coinX + COIN_ICON + 2, 0, UiStyle.GOLD);
            coinX += COIN_ICON + 2 + font().width(amount) + 5;
        }
        Component tooltip = null;
        float moneyLocalX = (mouseX - right) / scale;
        float moneyLocalY = (mouseY - rowY) / scale;
        if (moneyLocalX >= -moneyWidth && moneyLocalX < 0 && moneyLocalY >= -3 && moneyLocalY < 10) {
            tooltip = Component.translatable("screen.mitofus.money.tooltip", MoneyText.copper(Wallet.totalCopper(player())));
        }
        graphics.pose().popPose();
        return tooltip;
    }

    /** The XP still missing with the time it would take, the XP per hour and how peaceful play is rewarded. */
    private Component xpTooltip(ProgressionRules.XpProgress progress) {
        XpRate rate = XpRateService.get(player());
        OptionalLong perHour = XpRateRules.xpPerHour(rate);
        OptionalLong eta = XpRateText.etaMinutes(rate, progress.remaining());
        Component remaining = eta.isPresent()
                ? Component.translatable("screen.mitofus.xp_remaining.eta", progress.remaining(), XpRateText.duration(eta.getAsLong()))
                : Component.translatable("screen.mitofus.xp_remaining", progress.remaining());
        Component rateText = perHour.isPresent()
                ? Component.translatable("screen.mitofus.xp_rate", perHour.getAsLong())
                : Component.translatable("screen.mitofus.xp_rate.measuring");
        PassiveXpBalance passive = PassiveXpBalance.current();
        Component peaceful = passive.firstReducedLevel() >= passive.oneXpFromLevel()
                ? Component.translatable("screen.mitofus.xp_rate.tooltip.step", passive.oneXpFromLevel())
                : Component.translatable("screen.mitofus.xp_rate.tooltip.passive", passive.firstReducedLevel(), passive.oneXpFromLevel());
        return remaining.copy().append("\n").append(rateText).append("\n")
                .append(Component.translatable("screen.mitofus.xp_rate.tooltip", XpRateRules.WINDOW_MINUTES)).append("\n").append(peaceful);
    }

    /** The mana: its numbers above a thin bar, in the left half. */
    private void renderMana(GuiGraphics graphics, int half) {
        float mana = player().getData(ModAttachments.MANA);
        float max = ProgressionService.maxMana(player());
        UiStyle.text(graphics, font(), Component.translatable("screen.mitofus.mana", (int) mana, (int) max), left,
                top + StatusLayout.RESOURCE_TEXT_Y, UiStyle.TEXT);
        UiStyle.bar(graphics, left, top + StatusLayout.RESOURCE_BAR_Y, half - left - 8, StatusLayout.RESOURCE_BAR_HEIGHT,
                max <= 0 ? 0f : mana / max, UiStyle.MANA);
    }

    /** Control: 100 points, Shift: 10, plain click: 1. */
    private static int pointsPerClick() {
        return Screen.hasControlDown() ? 100 : Screen.hasShiftDown() ? 10 : 1;
    }

    /** What one point does, then where the current value comes from ("Allocated: 5", "Warrior: +3"...). */
    private List<FormattedCharSequence> tooltip(StatType stat) {
        List<FormattedCharSequence> lines = new ArrayList<>(font().split(describe(stat), 200));
        List<Component> sources = new ArrayList<>();
        for (StatModifier modifier : ProgressionService.modifiers(player())) {
            if (modifier.stat() == stat && modifier.value() != 0) {
                sources.add(Component.translatable("screen.mitofus.stat_source", modifier.source().name(), amount(modifier))
                        .withStyle(ChatFormatting.GRAY));
            }
        }
        if (!sources.isEmpty()) {
            lines.add(FormattedCharSequence.EMPTY);
            lines.add(Component.translatable("screen.mitofus.stat_sources").getVisualOrderText());
            sources.forEach(line -> lines.add(line.getVisualOrderText()));
        }
        return lines;
    }

    /** "5" for allocated points, "+3" for a flat bonus, "+10%" for a percentage. */
    private static String amount(StatModifier modifier) {
        String sign = modifier.source() == StatSource.ALLOCATED || modifier.value() < 0 ? "" : "+";
        return switch (modifier.operation()) {
            case ADD -> sign + number(modifier.value());
            case MULTIPLY -> sign + number(modifier.value() * 100) + "%";
        };
    }

    /** "Per point: ..." built from the real numbers in StatEffects and Balance, so it never goes stale. */
    private static Component describe(StatType stat) {
        Balance balance = Balance.current();
        String key = "stat.mitofus." + stat.getSerializedName() + ".desc";
        return switch (stat) {
            case STRENGTH, STAMINA -> Component.translatable(key, number(StatEffects.currentPerPoint(stat)));
            case AGILITY, DEXTERITY -> Component.translatable(key, number(StatEffects.currentPerPoint(stat) * 100));
            case INTELLIGENCE -> Component.translatable(key, number(balance.manaPerIntelligence()), number(balance.manaRegenPerIntelligence()));
        };
    }

    private static String number(double value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(Math.round(value * 100) / 100.0);
    }
}
