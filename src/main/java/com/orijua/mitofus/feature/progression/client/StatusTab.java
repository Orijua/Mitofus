package com.orijua.mitofus.feature.progression.client;

import com.orijua.mitofus.core.client.MitofusButton;
import com.orijua.mitofus.core.client.MitofusTab;
import com.orijua.mitofus.core.client.UiStyle;
import com.orijua.mitofus.core.config.Balance;
import com.orijua.mitofus.feature.vrhelmet.VrHelmetRules;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.progression.AllocateStatPayload;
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
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.EquipmentSlot;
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

/**
 * The Status view of the journal: the player's model with the equipped items around it (inspection only), level, XP,
 * health and mana beside it, and the attributes with a provisional point distribution underneath.
 */
public class StatusTab extends MitofusTab {
    private static final EquipmentSlot[] LEFT_SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final EquipmentSlot[] RIGHT_SLOTS = {EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
    private static final int MODEL_SCALE = 34;
    private static final int BOX_BORDER = 0xff80643e;
    private static final int BOX_INSIDE = 0xff1b1713;
    private static final int HEALTH = 0xffa34c43;

    private final List<Button> plusButtons = new ArrayList<>();
    private final List<Button> minusButtons = new ArrayList<>();
    private final int[] pending = new int[StatType.values().length];
    private Button confirm;

    public StatusTab() {
        super(Component.translatable("tab.mitofus.status"));
    }

    private static PlayerStats stats() {
        return player().getData(ModAttachments.PLAYER_STATS);
    }

    @Override
    public int contentHeight(int width, int visible) {
        return StatusLayout.contentHeight(width, StatType.values().length);
    }

    @Override
    protected void addWidgets(Consumer<AbstractWidget> addWidget) {
        plusButtons.clear();
        minusButtons.clear();
        int equipmentRight = left + StatusLayout.equipmentWidth(width);
        for (int i = 0; i < LEFT_SLOTS.length; i++) {
            addWidget.accept(new EquipmentSlotButton(left + StatusLayout.SLOT_INSET,
                    top + StatusLayout.SLOT_TOP + i * StatusLayout.SLOT_STEP, LEFT_SLOTS[i]));
        }
        for (int i = 0; i < RIGHT_SLOTS.length; i++) {
            addWidget.accept(new EquipmentSlotButton(equipmentRight - StatusLayout.SLOT_INSET - StatusLayout.SLOT,
                    top + StatusLayout.SLOT_TOP + i * StatusLayout.SLOT_STEP, RIGHT_SLOTS[i]));
        }
        StatType[] types = StatType.values();
        int columnWidth = StatusLayout.columnWidth(width);
        for (int i = 0; i < types.length; i++) {
            StatType stat = types[i];
            int right = left + StatusLayout.statX(width, types.length, i) + columnWidth;
            int y = top + StatusLayout.statY(width, types.length, i) - 4;
            Button minus = Button.builder(Component.literal("−"), b -> adjust(stat, false))
                    .bounds(right - StatusLayout.MINUS_FROM_RIGHT, y, 16, 16)
                    .tooltip(Tooltip.create(Component.translatable("screen.mitofus.unallocate_hint")))
                    .build(MitofusButton::new);
            Button plus = Button.builder(Component.literal("+"), b -> adjust(stat, true))
                    .bounds(right - StatusLayout.PLUS_FROM_RIGHT, y, 16, 16)
                    .tooltip(Tooltip.create(describe(stat).copy().append("\n").append(Component.translatable("screen.mitofus.allocate_hint"))))
                    .build(MitofusButton::new);
            minusButtons.add(minus);
            plusButtons.add(plus);
            addWidget.accept(minus);
            addWidget.accept(plus);
        }
        confirm = Button.builder(Component.translatable("screen.mitofus.confirm_allocation"), b -> confirmAllocation())
                .bounds(left + width - 116, top + StatusLayout.pointsY(width), 114, 16)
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
        renderEquipment(graphics, mouseX, mouseY);
        ProgressionRules.XpProgress progress = renderResources(graphics, mouseX, mouseY);

        PlayerStats stats = stats();
        PlayerStats effective = ProgressionService.effectiveStats(player());
        int available = Math.max(0, stats.freePoints() - pendingPoints());
        int pointsY = top + StatusLayout.pointsY(width) + 4;
        UiStyle.text(graphics, font(), Component.translatable("screen.mitofus.free_points", available), left,
                pointsY, available > 0 ? UiStyle.GOOD : UiStyle.MUTED);

        StatType[] types = StatType.values();
        int columnWidth = StatusLayout.columnWidth(width);
        StatType hovered = null;
        for (int i = 0; i < types.length; i++) {
            int x = left + StatusLayout.statX(width, types.length, i);
            int right = x + columnWidth;
            int y = top + StatusLayout.statY(width, types.length, i);
            UiStyle.text(graphics, font(), UiStyle.ellipsize(font(), types[i].displayName(),
                    columnWidth - StatusLayout.VALUE_FROM_RIGHT - 4), x, y, UiStyle.TEXT);
            int proposed = pending[i];
            String value = String.valueOf(stats.get(types[i]));
            if (proposed > 0) {
                value += " +" + proposed;
            }
            UiStyle.text(graphics, font(), Component.literal(value), right - StatusLayout.VALUE_FROM_RIGHT, y, UiStyle.GOLD);
            int bonus = effective.get(types[i]) - stats.get(types[i]);
            // A penalty (title "Noble Scourge": -50 intelligence) shows in red; the total never goes below 0.
            if (bonus != 0) {
                UiStyle.text(graphics, font(), Component.literal((bonus > 0 ? "+" : "") + bonus),
                        right - StatusLayout.BONUS_FROM_RIGHT, y, bonus > 0 ? UiStyle.GOOD : UiStyle.BAD);
            }
            if (mouseX >= x && mouseX < right - StatusLayout.MINUS_FROM_RIGHT && mouseY >= y - 4 && mouseY < y + StatusLayout.STAT_ROW - 4) {
                hovered = types[i];
            }
        }
        if (progress != null) {
            deferTooltip(font().split(xpTooltip(progress), 220));
        } else if (hovered != null) {
            deferTooltip(tooltip(hovered));
        }
    }

    /** Tooltips are drawn after the whole screen, so the scrolling body's clip does not cut them. */
    private static void deferTooltip(List<FormattedCharSequence> lines) {
        Screen screen = Minecraft.getInstance().screen;
        if (screen != null) {
            screen.setTooltipForNextRenderPass(lines);
        }
    }

    private static void box(GuiGraphics graphics, int x, int y, int width, int height) {
        graphics.fill(x, y, x + width, y + height, BOX_BORDER);
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, BOX_INSIDE);
    }

    /** The player's own model, with skin and equipment, looking at the pointer like in the inventory. */
    private void renderEquipment(GuiGraphics graphics, int mouseX, int mouseY) {
        int boxWidth = StatusLayout.equipmentWidth(width);
        box(graphics, left, top, boxWidth, StatusLayout.BOX_HEIGHT);
        int modelLeft = left + StatusLayout.SLOT_INSET + StatusLayout.SLOT + 4;
        int modelRight = left + boxWidth - StatusLayout.SLOT_INSET - StatusLayout.SLOT - 4;
        InventoryScreen.renderEntityInInventoryFollowsMouse(graphics, modelLeft, top + 4, modelRight,
                top + StatusLayout.BOX_HEIGHT - 4, MODEL_SCALE, 0.0625f, mouseX, mouseY, player());
    }

    /** Level, XP, health and mana in their box. Returns the XP progress when the pointer is over the XP, else null. */
    private ProgressionRules.XpProgress renderResources(GuiGraphics graphics, int mouseX, int mouseY) {
        int x = left + StatusLayout.resourcesX(width);
        int y = top + StatusLayout.resourcesY(width);
        int boxWidth = StatusLayout.resourcesWidth(width);
        box(graphics, x, y, boxWidth, StatusLayout.BOX_HEIGHT);
        int textX = x + 6;
        int barWidth = boxWidth - 12;
        PlayerStats stats = stats();
        UiStyle.heading(graphics, font(), Component.translatable("screen.mitofus.level", stats.level()), textX, y + StatusLayout.LEVEL_Y);

        ProgressionRules.XpProgress progress = ProgressionRules.progress(Balance.current(), stats);
        int xpY = y + StatusLayout.RESOURCE_Y;
        resource(graphics, Component.translatable("screen.mitofus.xp", progress.xp(), progress.needed()), textX, xpY,
                barWidth, progress.xp() / (float) progress.needed(), UiStyle.XP);
        float health = player().getHealth();
        float maxHealth = player().getMaxHealth();
        resource(graphics, Component.translatable("screen.mitofus.health", (int) Math.ceil(health), (int) maxHealth), textX,
                xpY + StatusLayout.RESOURCE_STEP, barWidth, maxHealth <= 0 ? 0f : health / maxHealth, HEALTH);
        float mana = player().getData(ModAttachments.MANA);
        float maxMana = ProgressionService.maxMana(player());
        resource(graphics, Component.translatable("screen.mitofus.mana", (int) mana, (int) maxMana), textX,
                xpY + 2 * StatusLayout.RESOURCE_STEP, barWidth, maxMana <= 0 ? 0f : mana / maxMana, UiStyle.MANA);
        boolean overXp = mouseX >= x && mouseX < x + boxWidth && mouseY >= xpY - 2 && mouseY < xpY + StatusLayout.RESOURCE_STEP - 2;
        return overXp ? progress : null;
    }

    private static void resource(GuiGraphics graphics, Component text, int x, int y, int width, float fraction, int color) {
        UiStyle.text(graphics, font(), UiStyle.ellipsize(font(), text, width), x, y, UiStyle.TEXT);
        UiStyle.bar(graphics, x, y + StatusLayout.BAR_OFFSET, width, StatusLayout.BAR_HEIGHT, fraction, color);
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
