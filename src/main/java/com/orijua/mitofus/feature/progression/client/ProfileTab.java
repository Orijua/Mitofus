package com.orijua.mitofus.feature.progression.client;

import com.orijua.mitofus.core.client.MitofusButton;
import com.orijua.mitofus.core.client.MitofusConfirmScreen;
import com.orijua.mitofus.core.client.MitofusTab;
import com.orijua.mitofus.core.client.ScrollList;
import com.orijua.mitofus.core.client.UiStyle;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.config.Balance;
import com.orijua.mitofus.core.config.JobPerkBalance;
import com.orijua.mitofus.core.config.MasteryBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.combination.CombinationText;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.feature.progression.ChooseClassPayload;
import com.orijua.mitofus.feature.progression.FreeRespecPayload;
import com.orijua.mitofus.feature.progression.PaidRespecPayload;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.progression.ClassSlot;
import com.orijua.mitofus.feature.progression.MasteryPayload;
import com.orijua.mitofus.feature.progression.MasteryRules;
import com.orijua.mitofus.feature.progression.ProfessionLevel;
import com.orijua.mitofus.feature.progression.DefenseRules;
import com.orijua.mitofus.feature.progression.ProgressionRules;
import com.orijua.mitofus.feature.progression.ClassSlotRules;
import com.orijua.mitofus.feature.progression.JobDefinition;
import com.orijua.mitofus.feature.progression.BlacksmithLevel;
import com.orijua.mitofus.feature.progression.BlacksmithPerks;
import com.orijua.mitofus.feature.progression.PlayerClassDefinition;
import com.orijua.mitofus.feature.progression.PlayerClasses;
import com.orijua.mitofus.feature.progression.PlayerIdentity;
import com.orijua.mitofus.feature.progression.ProfessionService;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.progression.StatType;
import com.orijua.mitofus.feature.progression.TitleDefinition;
import com.orijua.mitofus.feature.effect.PassiveDefinition;
import com.orijua.mitofus.feature.quest.GradeGuidance;
import com.orijua.mitofus.feature.skill.SkillDefinition;
import net.minecraft.client.Minecraft;
import com.orijua.mitofus.feature.view.Observation;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntFunction;

/** Classes (one per open slot, chosen once), then the professions with their masteries, earned titles below. As in the original design, a title stays secret until it is earned. */
public class ProfileTab extends MitofusTab {
    private static final int TITLE_ROW = 12;
    /** A section heading and its rule, up to the first line under it. */
    private static final int HEADING = 14;
    /** Space between two sections. */
    private static final int SECTION_GAP = 10;
    /** Space between a title's name and its bonus column. */
    private static final int NAME_GAP = 6;
    private static final int RULE = 0x8080643E;
    /** The journal's panel color, under the combination's name where it sits on the rule. */
    private static final int PANEL = 0xFF241E18;

    private final ScrollList titleScroll = new ScrollList(9);

    public ProfileTab() {
        super(Component.translatable("tab.mitofus.profile"));
    }

    private static PlayerIdentity identity() {
        return player().getData(ModAttachments.PLAYER_IDENTITY);
    }

    private static List<Definitions.Entry<TitleDefinition>> earnedTitles() {
        PlayerIdentity identity = identity();
        return Definitions.all(player().level(), ModDatapackRegistries.TITLE).stream()
                .filter(entry -> identity.hasTitle(entry.id()))
                .toList();
    }

    private static final int LINE = 11;
    private static final int BUTTON_HEIGHT = 18;

    /** What the widgets were built for: the classes, the open slots and the masteries; a change rebuilds the tab. */
    private String builtFor = "";

    private static PlayerClasses classes() {
        return player().getData(ModAttachments.PLAYER_CLASSES);
    }

    private String signature() {
        PlayerStats stats = ProgressionService.get(player());
        // The slot line counts by the rows it wraps into: they move the buttons under it.
        return lines(slotHelp(), width) + "/" + classes() + "/" + ClassSlotRules.unlockedSlots(stats.level()) + "/" + ProfessionService.get(player()).masteries()
                + "/" + masteryChoices().size() + "/" + professions().size()
                + "/" + stats.freeRespecUsed() + "/" + (stats.investedPoints() > 0) + "/" + respecScrolls();
    }

    private static int freeSlot() {
        return ClassSlotRules.firstFreeSlot(classes(), ProgressionService.get(player()).level());
    }

    /**
     * Vertical offsets (from the top of the tab) of each section: a heading with a rule, a short muted help where the
     * player has something to do, then its content. The buttons are built where the render draws the labels.
     */
    private record Layout(int classLines, int classHelp, int classButtons, int professionHeading, int professionRows, int masteryHelp,
                          int masteryButtons, int respecHeading, int respecHelp, int respecButton, int paidRespecButton, int defenseHeading, int viewHeading, int titles) {
    }

    private Layout layout() {
        return layout(width);
    }

    /** The lines {@code text} takes in a view {@code width} wide. */
    private static int lines(Component text, int width) {
        return Math.max(1, font().split(text, Math.max(1, width)).size());
    }

    /** The line under the classes: the free slot to fill now, the character level that opens the next one, or that all are filled. */
    private static Component slotHelp() {
        int level = ProgressionService.get(player()).level();
        ClassSlotRules.NextSlot next = ClassSlotRules.nextSlot(classes(), level);
        return switch (next.step()) {
            case CHOOSE -> Component.translatable("screen.mitofus.choose_class", next.slot() + 1);
            case LEVEL_UP -> Component.translatable("screen.mitofus.class_slot_next", level, next.level());
            case ALL_FILLED -> Component.translatable("screen.mitofus.class_slots_filled");
        };
    }

    /** How the masteries work while there is nothing to choose; else what the buttons under it do and cost. */
    private static Component masteryHelp() {
        MasteryBalance balance = MasteryBalance.current();
        if (masteryChoices().isEmpty()) {
            return Component.translatable("screen.mitofus.mastery.help", balance.capWithoutMastery(), balance.masteries());
        }
        return MasteryRules.placeFree(ProfessionService.get(player()), balance) ? Component.translatable("screen.mitofus.mastery.take")
                : Component.translatable("screen.mitofus.mastery.change", MasteryChangeScreen.price(player()));
    }

    /** Whether the one free attribute respec is still there to use. */
    private static boolean freeRespecAvailable() {
        return !ProgressionService.get(player()).freeRespecUsed();
    }

    /** The Respec Scrolls in the inventory: the paid respec button needs one. */
    private static int respecScrolls() {
        return player().getInventory().countItem(com.orijua.mitofus.core.registry.ModItems.RESPEC_SCROLL.get());
    }

    private static Component respecHelp() {
        return Component.translatable(freeRespecAvailable() ? "screen.mitofus.free_respec_help" : "screen.mitofus.free_respec_spent");
    }

    /** The sections for a view {@code width} wide: help wraps and the choice buttons wrap into rows when they do not fit in one. */
    private Layout layout(int width) {
        int y = HEADING;
        int classLines = y;
        y += classes().slots().size() * LINE;
        int classHelp = y;
        y += lines(slotHelp(), width) * LINE;
        int classButtons = -1;
        if (freeSlot() >= 0) {
            y += 2;
            classButtons = y;
            y += rowsHeight(classChoices().size(), perRow(names(classChoices(), PlayerClassDefinition::name), width));
        }
        int professionHeading = y + SECTION_GAP;
        y = professionHeading + HEADING;
        int professionRows = y;
        // The blacksmith has a second line, its perks.
        y += (professions().size() + (int) professions().stream().filter(job -> job.id().equals(ClassService.BLACKSMITH)).count()) * LINE;
        int masteryHelp = y;
        y += lines(masteryHelp(), width) * LINE + 2;
        int masteryButtons = y;
        if (!masteryChoices().isEmpty()) {
            y += rowsHeight(masteryChoices().size(), perRow(names(masteryChoices(), JobDefinition::name), width));
        }
        // The attribute respec: what the free one does, and its button while it is unused.
        int respecHeading = y + SECTION_GAP;
        y = respecHeading + HEADING;
        int respecHelp = y;
        y += lines(respecHelp(), width) * LINE + 2;
        int respecButton = -1;
        int paidRespecButton;
        if (freeRespecAvailable()) {
            respecButton = y;
            y += BUTTON_HEIGHT + 4;
        }
        paidRespecButton = y;
        y += BUTTON_HEIGHT;
        int defenseHeading = y + SECTION_GAP;
        // The defense: its heading, the armor line and the line of where it comes from.
        int viewHeading = defenseHeading + HEADING + 2 * LINE + SECTION_GAP;
        // The view: its value, then how it grows.
        int titlesHeading = viewHeading + HEADING + LINE + lines(Component.translatable("screen.mitofus.view.help"), width) * LINE + SECTION_GAP;
        return new Layout(classLines, classHelp, classButtons, professionHeading, professionRows, masteryHelp, masteryButtons, respecHeading, respecHelp,
                respecButton, paidRespecButton, defenseHeading,
                viewHeading, titlesHeading + HEADING);
    }

    /** The classes that can fill the open slot. */
    private static List<Definitions.Entry<PlayerClassDefinition>> classChoices() {
        return Definitions.all(player().level(), ModDatapackRegistries.PLAYER_CLASS).stream()
                .filter(entry -> entry.value().selectable() && !classes().hasClass(entry.id()))
                .toList();
    }

    /** The professions that could be a mastery now. */
    private static List<Definitions.Entry<JobDefinition>> masteryChoices() {
        return ProfessionService.all(player()).stream().filter(entry -> ProfessionService.ready(player(), entry.id())).toList();
    }

    /** The professions with a level: the blacksmith, and those with their own XP data. */
    private static List<Definitions.Entry<JobDefinition>> professions() {
        return ProfessionService.all(player()).stream()
                .filter(entry -> entry.id().equals(ClassService.BLACKSMITH) || ProfessionService.balance(player(), entry.id()).isPresent())
                .toList();
    }

    private static <T> List<Component> names(List<Definitions.Entry<T>> entries, Function<T, Component> name) {
        return entries.stream().map(entry -> name.apply(entry.value())).toList();
    }

    /** How many buttons fit side by side, each wide enough for the longest label. */
    private static int perRow(List<Component> labels, int width) {
        int widest = labels.stream().mapToInt(label -> font().width(label)).max().orElse(0) + 10;
        return Math.clamp((width + 4) / (widest + 4), 1, Math.max(1, labels.size()));
    }

    private static int rowsHeight(int count, int perRow) {
        int rows = Math.max(1, (count + perRow - 1) / perRow);
        return rows * BUTTON_HEIGHT + (rows - 1) * 4;
    }

    /** The whole view scrolls on a short window, with every earned title listed. */
    @Override
    public int contentHeight(int width, int visible) {
        int titles = earnedTitles().size();
        return layout(width).titles() + (titles == 0 ? lines(Component.translatable("screen.mitofus.no_titles"), width) * LINE : titles * TITLE_ROW) + 2;
    }

    @Override
    protected void addWidgets(Consumer<AbstractWidget> addWidget) {
        builtFor = signature();
        Layout layout = layout();
        int slot = freeSlot();
        if (slot >= 0) {
            List<Definitions.Entry<PlayerClassDefinition>> classes = classChoices();
            addRow(addWidget, names(classes, PlayerClassDefinition::name), layout.classButtons(), i -> {
                Definitions.Entry<PlayerClassDefinition> entry = classes.get(i);
                return Button.builder(entry.value().name(), b -> confirm(Component.translatable("screen.mitofus.class_choice_title", entry.value().name()),
                                classChoiceText(entry.value()), () -> PacketDistributor.sendToServer(new ChooseClassPayload(slot, entry.id()))))
                        .tooltip(Tooltip.create(classTooltip(entry.value())));
            });
        }
        List<Definitions.Entry<JobDefinition>> choices = masteryChoices();
        if (!choices.isEmpty()) {
            addRow(addWidget, names(choices, JobDefinition::name), layout.masteryButtons(), i -> {
                Definitions.Entry<JobDefinition> entry = choices.get(i);
                return Button.builder(entry.value().name(), b -> chooseMastery(entry))
                        .tooltip(Tooltip.create(masteryText(entry)));
            });
        }
        if (layout.respecButton() >= 0) {
            int invested = ProgressionService.get(player()).investedPoints();
            Button respec = Button.builder(Component.translatable("screen.mitofus.free_respec"), b -> confirm(
                            Component.translatable("screen.mitofus.free_respec_title"),
                            Component.translatable("screen.mitofus.free_respec_confirm", invested),
                            () -> PacketDistributor.sendToServer(FreeRespecPayload.INSTANCE)))
                    .bounds(left, top + layout.respecButton(), Math.min(width, 160), BUTTON_HEIGHT).build(MitofusButton::new);
            respec.active = invested > 0;
            if (!respec.active) {
                respec.setTooltip(Tooltip.create(Component.translatable("message.mitofus.respec_nothing")));
            }
            addWidget.accept(respec);
        }
        int scrolls = respecScrolls();
        int invested = ProgressionService.get(player()).investedPoints();
        Button paid = Button.builder(Component.translatable("screen.mitofus.paid_respec"), b -> confirm(
                        Component.translatable("screen.mitofus.paid_respec_title"),
                        Component.translatable("screen.mitofus.paid_respec_confirm", invested),
                        () -> PacketDistributor.sendToServer(PaidRespecPayload.INSTANCE)))
                .bounds(left, top + layout.paidRespecButton(), Math.min(width, 160), BUTTON_HEIGHT).build(MitofusButton::new);
        paid.active = invested > 0 && scrolls > 0;
        paid.setTooltip(Tooltip.create(Component.translatable(invested <= 0 ? "message.mitofus.respec_nothing"
                : scrolls <= 0 ? "message.mitofus.respec_no_scroll" : "screen.mitofus.paid_respec_tooltip", scrolls)));
        addWidget.accept(paid);
    }

    /** A free place asks for a yes; with none, the player first picks the mastery that leaves. */
    private static void chooseMastery(Definitions.Entry<JobDefinition> entry) {
        if (MasteryRules.placeFree(ProfessionService.get(player()), MasteryBalance.current())) {
            confirm(Component.translatable("screen.mitofus.mastery.take_title", entry.value().name()),
                    masteryText(entry).copy().append("\n\n").append(Component.translatable("screen.mitofus.mastery.take_free")),
                    () -> PacketDistributor.sendToServer(new MasteryPayload(entry.id(), Optional.empty())));
        } else {
            Minecraft.getInstance().setScreen(new MasteryChangeScreen(Minecraft.getInstance().screen, entry.id(), masteryText(entry)));
        }
    }

    /**
     * Equal buttons across the view from {@code y} below the top, one per label, in as many rows as they need. The
     * builder gets each button's label already shortened to fit; its full name is in its tooltip.
     */
    private void addRow(Consumer<AbstractWidget> addWidget, List<Component> labels, int y, IntFunction<Button.Builder> button) {
        int count = labels.size();
        int perRow = perRow(labels, width);
        int buttonWidth = (width - (perRow - 1) * 4) / perRow;
        for (int i = 0; i < count; i++) {
            Button built = button.apply(i).bounds(left + (i % perRow) * (buttonWidth + 4), top + y + (i / perRow) * (BUTTON_HEIGHT + 4),
                    buttonWidth, BUTTON_HEIGHT).build(MitofusButton::new);
            built.setMessage(UiStyle.ellipsize(font(), labels.get(i), buttonWidth - 6));
            addWidget.accept(built);
        }
    }

    @Override
    public boolean mouseScrolled(double wheel) {
        return titleScroll.scroll(wheel, earnedTitles().size());
    }

    @Override
    public boolean needsRebuild() {
        return !builtFor.equals(signature());
    }

    /** Asks before a choice: the window shows everything the player gets, so nobody picks by mistake. */
    private static void confirm(Component title, Component message, Runnable choose) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.setScreen(new MitofusConfirmScreen(minecraft.screen, title, message, choose));
    }

    /** Everything a class gives, visible before choosing it: role, bonuses, first skills and passives, and that the chief can change it later. */
    static Component classChoiceText(PlayerClassDefinition definition) {
        MutableComponent text = definition.description().copy();
        if (!definition.bonusStats().isEmpty()) {
            text.append("\n\n").append(Component.translatable("screen.mitofus.choice_bonuses")).append(" ").append(bonusText(definition.bonusStats()));
        }
        text.append("\n").append(Component.translatable("screen.mitofus.choice_skills")).append(" ").append(names(ModDatapackRegistries.SKILL, definition.skills(), SkillDefinition::name));
        text.append("\n").append(Component.translatable("screen.mitofus.choice_passives")).append(" ").append(names(ModDatapackRegistries.PASSIVE, definition.passives(), PassiveDefinition::name));
        return text.append("\n\n").append(Component.translatable("screen.mitofus.class_choice_change"));
    }

    /** What {@code entry} gives as a mastery: a higher maximum and, if it has any, its blacksmith levels, skills and attributes. */
    private static Component masteryText(Definitions.Entry<JobDefinition> entry) {
        JobDefinition form = ProfessionService.legendaryForm(player(), entry.id()).map(Definitions.Entry::value).orElse(entry.value());
        MutableComponent text = form.description().copy().append("\n").append(Component.translatable("screen.mitofus.mastery.rises", entry.value().maxLevel()));
        if (form.smithingBonus() > 0) {
            text.append("\n").append(Component.translatable("screen.mitofus.mastery.smithing_bonus", form.smithingBonus()));
        }
        if (!form.skills().isEmpty()) {
            text.append("\n").append(Component.translatable("screen.mitofus.choice_skills")).append(" ")
                    .append(names(ModDatapackRegistries.SKILL, form.skills(), SkillDefinition::name));
        }
        if (!form.bonusStats().isEmpty()) {
            text.append("\n").append(Component.translatable("screen.mitofus.choice_bonuses")).append(" ").append(bonusText(form.bonusStats()));
        }
        return text;
    }

    /** The names of {@code ids} in {@code registry}, joined with commas, or "none". */
    private static <T> Component names(ResourceKey<Registry<T>> registry, List<ResourceLocation> ids, Function<T, Component> name) {
        if (ids.isEmpty()) {
            return Component.translatable("screen.mitofus.choice_none");
        }
        MutableComponent text = Component.empty();
        for (int i = 0; i < ids.size(); i++) {
            ResourceLocation id = ids.get(i);
            if (i > 0) {
                text.append(", ");
            }
            text.append(Definitions.get(player().level(), registry, id).map(name).orElse(Component.literal(id.getPath())));
        }
        return text;
    }

    /** The class description and bonuses. */
    private static Component classTooltip(PlayerClassDefinition definition) {
        MutableComponent text = definition.description().copy();
        if (!definition.bonusStats().isEmpty()) {
            text.append("\n").append(bonusText(definition.bonusStats()));
        }
        return text;
    }

    private static Component bonusText(Map<StatType, Integer> bonuses) {
        MutableComponent text = Component.empty();
        bonuses.forEach((stat, value) -> text.append(Component.literal((value > 0 ? "+" : "") + value + " ")).append(stat.displayName()).append("  "));
        return text;
    }

    /** A title's stat bonuses, then its smithing experience bonus if it has one. */
    private static Component titleBonusText(TitleDefinition title) {
        MutableComponent text = bonusText(title.bonusStats()).copy();
        if (title.smithingXpBonus() > 0) {
            text.append(Component.translatable("screen.mitofus.smithing_xp_bonus", Math.round(title.smithingXpBonus() * 100)));
        }
        return text;
    }

    /** A defense value with no useless ".0": 12 or 12.5. */
    private static String number(double value) {
        return Math.abs(value - Math.rint(value)) < 0.05 ? String.valueOf((long) Math.rint(value)) : String.format(java.util.Locale.ROOT, "%.1f", value);
    }

    private static Component sourceName(DefenseRules.Source source) {
        return Component.translatable("screen.mitofus.defense.source." + source.name().toLowerCase(java.util.Locale.ROOT));
    }

    /** The total armor and toughness of the player, live, and where they come from; the hover lists the pieces. */
    private void renderDefense(GuiGraphics graphics, int headingY, int mouseX, int mouseY) {
        DefenseRules.Breakdown armor = DefenseRules.of(player(), Attributes.ARMOR);
        DefenseRules.Breakdown toughness = DefenseRules.of(player(), Attributes.ARMOR_TOUGHNESS);
        heading(graphics, Component.translatable("screen.mitofus.defense"), top + headingY);
        int y = top + headingY + HEADING;
        UiStyle.text(graphics, font(), Component.translatable("screen.mitofus.defense.total", number(armor.total()), number(toughness.total())),
                left, y, armor.total() > 0 ? UiStyle.TEXT : UiStyle.MUTED);
        MutableComponent sources = Component.empty();
        for (DefenseRules.Source source : DefenseRules.Source.values()) {
            double value = armor.of(source);
            if (Math.abs(value) >= 0.05) {
                if (!sources.getSiblings().isEmpty()) {
                    sources.append(Component.literal("  ·  "));
                }
                sources.append(Component.translatable("screen.mitofus.defense.part", sourceName(source), (value > 0 ? "+" : "") + number(value)));
            }
        }
        if (sources.getSiblings().isEmpty()) {
            sources.append(Component.translatable("screen.mitofus.defense.none"));
        }
        UiStyle.text(graphics, font(), UiStyle.ellipsize(font(), Component.translatable("screen.mitofus.defense.from", sources), width),
                left, y + LINE, UiStyle.MUTED);
        if (mouseX >= left && mouseX < left + width && mouseY >= y - 1 && mouseY < y + 2 * LINE) {
            deferTooltip(defenseTooltip(armor, toughness).stream().map(Component::getVisualOrderText).toList());
        }
    }

    /** Every part of armor and toughness, and each piece worn with the armor it gives. */
    private static List<Component> defenseTooltip(DefenseRules.Breakdown armor, DefenseRules.Breakdown toughness) {
        List<Component> lines = new java.util.ArrayList<>();
        lines.add(Component.translatable("screen.mitofus.defense.tip.armor", number(armor.total())).withStyle(net.minecraft.ChatFormatting.GOLD));
        for (DefenseRules.Source source : DefenseRules.Source.values()) {
            if (Math.abs(armor.of(source)) >= 0.05) {
                lines.add(Component.translatable("screen.mitofus.defense.part", sourceName(source), number(armor.of(source))));
            }
        }
        lines.add(Component.translatable("screen.mitofus.defense.tip.toughness", number(toughness.total())).withStyle(net.minecraft.ChatFormatting.GOLD));
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack worn = player().getItemBySlot(slot);
            if (worn.isEmpty()) {
                continue;
            }
            double base = worn.getAttributeModifiers().modifiers().stream()
                    .filter(entry -> entry.attribute().equals(Attributes.ARMOR) && entry.slot().test(slot)
                            && entry.modifier().operation() == AttributeModifier.Operation.ADD_VALUE)
                    .mapToDouble(entry -> entry.modifier().amount()).sum();
            lines.add(Component.translatable("screen.mitofus.defense.tip.piece", worn.getHoverName(), number(base)));
        }
        return lines;
    }

    /** The view: what it is now (with the sword's bonus), how it grows; the hover gives the details. */
    private void renderView(GuiGraphics graphics, int headingY, int mouseX, int mouseY) {
        heading(graphics, Component.translatable("screen.mitofus.view.heading"), top + headingY);
        int y = top + headingY + HEADING;
        int swordBonus = Observation.effectiveView(player()) - Observation.view(player());
        Component view = Component.translatable("screen.mitofus.view", Observation.view(player()))
                .append(swordBonus > 0 ? Component.literal(" +" + swordBonus).withColor(UiStyle.GOOD) : Component.empty());
        UiStyle.text(graphics, font(), view, left, y, UiStyle.TEXT);
        Component help = Component.translatable("screen.mitofus.view.help");
        help(graphics, help, y + LINE);
        if (mouseX >= left && mouseX < left + width && mouseY >= y - 1 && mouseY < y + LINE * (1 + lines(help, width))) {
            deferTooltip(font().split(Component.translatable("screen.mitofus.view.tooltip",
                    String.format("%.1f", Observation.observeTicks(player()) / 20.0)), 200));
        }
    }

    /**
     * Over the name of a final class with talents of its own: each one, earned or still to earn (see combination.LegendService).
     * The detailed layout waits for the UI review.
     */
    private void finalClassTooltip(Component name) {
        com.orijua.mitofus.feature.combination.LegendService.held(player()).filter(entry -> !entry.value().talents().isEmpty()).ifPresent(entry -> {
            var legends = com.orijua.mitofus.feature.combination.LegendService.get(player());
            List<Component> lines = new ArrayList<>(List.of(name, Component.translatable("screen.mitofus.final_class_talents")));
            for (var talent : entry.value().talents()) {
                boolean earned = legends.owns(entry.id(), talent.id());
                lines.add(Component.translatable(earned ? "screen.mitofus.final_class_talent_earned" : "screen.mitofus.final_class_talent_missing",
                        talent.name()).withColor(earned ? UiStyle.GOOD : UiStyle.MUTED));
                if (earned) {
                    lines.add(talent.description().copy().withColor(UiStyle.MUTED));
                }
            }
            deferTooltip(lines.stream().flatMap(line -> font().split(line, 200).stream()).toList());
        });
    }

    /** One line per profession: its level, XP and milestone or stage; a mastery has a star and is gold. The hover explains it. */
    private void renderProfessions(GuiGraphics graphics, int y, int mouseX, int mouseY) {
        for (Definitions.Entry<JobDefinition> job : professions()) {
            boolean mastery = ProfessionService.get(player()).mastered(job.id());
            Component name = job.value().name();
            Optional<Component> legendary = ProfessionService.legendaryForm(player(), job.id()).filter(form -> mastery).map(form -> form.value().name());
            boolean smith = job.id().equals(ClassService.BLACKSMITH);
            BlacksmithLevel blacksmith = ProgressionService.blacksmith(player());
            Optional<ProfessionLevel> level = ProfessionService.level(player(), job.id());
            Component summary = smith ? blacksmith.summary() : level.map(earned -> earned.summary(name)).orElse(name);
            MutableComponent line = Component.literal(mastery ? "★ " : "");
            legendary.ifPresent(form -> line.append(form).append(" · "));
            line.append(summary);
            UiStyle.text(graphics, font(), UiStyle.ellipsize(font(), line, width), left, y, mastery ? UiStyle.GOLD : UiStyle.TEXT);
            int height = LINE;
            JobPerkBalance perks = JobPerkBalance.blacksmith();
            if (smith) {
                UiStyle.text(graphics, font(), UiStyle.ellipsize(font(), BlacksmithPerks.summary(perks, blacksmith.base()), width), left, y + LINE,
                        perks.earned(blacksmith.base()) > 0 ? UiStyle.GOOD : UiStyle.MUTED);
                height += LINE;
            }
            if (mouseX >= left && mouseX < left + width && mouseY >= y - 1 && mouseY < y + height - 1) {
                List<Component> tooltip = new ArrayList<>(smith ? blacksmith.tooltip() : level.map(earned -> earned.tooltip(name)).orElse(List.of(name)));
                if (mastery) {
                    tooltip.add(Component.translatable("screen.mitofus.mastery.held", legendary.orElse(name)));
                } else if (smith ? blacksmith.maxed() : level.filter(ProfessionLevel::maxed).isPresent()) {
                    tooltip.add(Component.translatable("screen.mitofus.mastery.waits", ProfessionService.cap(player(), job.id())));
                }
                ProfessionService.balance(player(), job.id()).ifPresent(balance -> balance.activities().forEach((activity, reward) ->
                        tooltip.add(Component.translatable("screen.mitofus.profession.activity." + activity.getSerializedName(), reward.xp(), reward.per()))));
                if (smith) {
                    tooltip.addAll(BlacksmithPerks.tooltip(perks, blacksmith.base()));
                }
                deferTooltip(tooltip.stream().flatMap(text -> font().split(text, 200).stream()).toList());
            }
            y += height;
        }
    }

    /** A section heading in gold with a thin rule to the right edge. */
    private void heading(GuiGraphics graphics, Component text, int y) {
        UiStyle.heading(graphics, font(), text, left, y);
        int ruleLeft = left + font().width(text) + 6;
        if (ruleLeft < left + width) {
            graphics.fill(ruleLeft, y + 4, left + width, y + 5, RULE);
        }
    }

    /** Muted help wrapped to the view's width from {@code y}. */
    private void help(GuiGraphics graphics, Component text, int y) {
        for (var line : font().split(text, width)) {
            graphics.drawString(font(), line, left, y, UiStyle.MUTED);
            y += LINE;
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY) {
        Layout layout = layout();
        Component heading = Component.translatable("screen.mitofus.class");
        heading(graphics, heading, top);
        if (!classes().slots().isEmpty()) {
            // The combination's name over the rule, on a patch of panel so the line does not cross it.
            Component combination = CombinationText.name(player());
            int comboX = left + font().width(heading) + 6;
            Component shown = UiStyle.ellipsize(font(), combination, left + width - comboX);
            graphics.fill(comboX - 2, top, comboX + font().width(shown) + 2, top + 9, PANEL);
            UiStyle.text(graphics, font(), shown, comboX, top, UiStyle.GOLD);
            if (mouseX >= comboX && mouseX < comboX + font().width(shown) && mouseY >= top - 1 && mouseY < top + 9) {
                finalClassTooltip(combination);
            }
        }
        int classY = top + layout.classLines();
        for (ClassSlot placed : classes().slots()) {
            Component name = PlayerClassDefinition.nameOf(player().level(), placed.classId());
            Component xp = Component.translatable("screen.mitofus.class_xp", placed.classXp(),
                    ProgressionRules.xpToNextLevel(Balance.current(), placed.classLevel()));
            int xpWidth = font().width(xp);
            UiStyle.text(graphics, font(), UiStyle.ellipsize(font(), Component.translatable("screen.mitofus.class_slot_level", placed.slot() + 1, name,
                    placed.classLevel(), placed.grade().displayName()), width - xpWidth - 6), left, classY, UiStyle.TEXT);
            UiStyle.text(graphics, font(), xp, left + width - xpWidth, classY, UiStyle.MUTED);
            if (mouseX >= left && mouseX < left + width && mouseY >= classY - 1 && mouseY < classY + LINE - 1) {
                deferTooltip(GradeGuidance.of(player(), placed).tooltip(name).stream().flatMap(line -> font().split(line, 200).stream()).toList());
            }
            classY += LINE;
        }
        help(graphics, slotHelp(), top + layout.classHelp());
        heading(graphics, Component.translatable("screen.mitofus.professions", ProfessionService.get(player()).masteries().size(),
                MasteryBalance.current().masteries()), top + layout.professionHeading());
        renderProfessions(graphics, top + layout.professionRows(), mouseX, mouseY);
        help(graphics, masteryHelp(), top + layout.masteryHelp());
        heading(graphics, Component.translatable("screen.mitofus.respec"), top + layout.respecHeading());
        help(graphics, respecHelp(), top + layout.respecHelp());
        renderDefense(graphics, layout.defenseHeading(), mouseX, mouseY);
        renderView(graphics, layout.viewHeading(), mouseX, mouseY);
        int titlesTop = layout.titles();

        heading(graphics, Component.translatable("screen.mitofus.titles"), top + titlesTop - HEADING);
        List<Definitions.Entry<TitleDefinition>> titles = earnedTitles();
        if (titles.isEmpty()) {
            help(graphics, Component.translatable("screen.mitofus.no_titles"), top + titlesTop);
            return;
        }
        int visibleTitles = (height - titlesTop) / TITLE_ROW;
        titleScroll.setVisibleRows(visibleTitles);
        titleScroll.clamp(titles.size());
        for (int i = titleScroll.first(); i < titleScroll.end(titles.size()); i++) {
            TitleDefinition title = titles.get(i).value();
            int y = top + titlesTop + (i - titleScroll.first()) * TITLE_ROW;
            // A long name is cut before the bonus column; the tooltip gives it whole.
            Component name = UiStyle.ellipsize(font(), Component.literal("✔ ").append(title.name()), width / 2 - NAME_GAP);
            UiStyle.text(graphics, font(), name, left, y, UiStyle.GOLD);
            UiStyle.text(graphics, font(), titleBonusText(title), left + width / 2, y, title.bonusStats().values().stream().anyMatch(v -> v < 0) ? UiStyle.BAD : UiStyle.GOOD);
            if (mouseX >= left && mouseX < left + width && mouseY >= y - 1 && mouseY < y + TITLE_ROW - 1) {
                deferTooltip(List.of(title.name().getVisualOrderText(), title.description().getVisualOrderText(), title.goal().describe().getVisualOrderText()));
            }
        }
        titleScroll.renderBar(graphics, left + width + 3, top + titlesTop - 1, visibleTitles * TITLE_ROW, titles.size());
    }
}
