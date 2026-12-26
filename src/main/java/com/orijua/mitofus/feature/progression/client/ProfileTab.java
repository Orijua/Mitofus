package com.orijua.mitofus.feature.progression.client;

import com.orijua.mitofus.core.client.MitofusButton;
import com.orijua.mitofus.core.client.MitofusConfirmScreen;
import com.orijua.mitofus.core.client.MitofusTab;
import com.orijua.mitofus.core.client.ScrollList;
import com.orijua.mitofus.core.client.UiStyle;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.config.Balance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.combination.CombinationText;
import com.orijua.mitofus.feature.economy.Money;
import com.orijua.mitofus.feature.economy.MoneyText;
import com.orijua.mitofus.feature.synergy.client.SynergyText;
import com.orijua.mitofus.feature.progression.ChangeJobPayload;
import com.orijua.mitofus.feature.progression.ChooseClassPayload;
import com.orijua.mitofus.feature.progression.ChooseJobPayload;
import com.orijua.mitofus.feature.progression.FreeRespecPayload;
import com.orijua.mitofus.feature.progression.PaidRespecPayload;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.progression.ClassSlot;
import com.orijua.mitofus.feature.progression.DefenseRules;
import com.orijua.mitofus.feature.progression.ProgressionRules;
import com.orijua.mitofus.feature.progression.ClassSlotRules;
import com.orijua.mitofus.feature.progression.JobDefinition;
import com.orijua.mitofus.feature.progression.JobInvitations;
import com.orijua.mitofus.feature.progression.BlacksmithLevel;
import com.orijua.mitofus.feature.progression.PlayerClassDefinition;
import com.orijua.mitofus.feature.progression.PlayerClasses;
import com.orijua.mitofus.feature.progression.PlayerIdentity;
import com.orijua.mitofus.feature.progression.ProfessionService;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.progression.StatType;
import com.orijua.mitofus.feature.progression.TitleDefinition;
import com.orijua.mitofus.feature.effect.PassiveDefinition;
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
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntFunction;

/** Classes (one per open slot, chosen once) and job (chosen once) on top, earned titles below. As in the original design, a title stays secret until it is earned. */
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

    /** What the widgets were built for: the classes, the job and the open slots; a change rebuilds the tab. */
    private String builtFor = "";

    private static PlayerClasses classes() {
        return player().getData(ModAttachments.PLAYER_CLASSES);
    }

    private static String signature() {
        PlayerStats stats = ProgressionService.get(player());
        return classes() + "/" + ClassSlotRules.unlockedSlots(stats.level()) + "/" + jobChoices().size() + "/" + professions().size()
                + "/" + stats.freeRespecUsed() + "/" + (stats.investedPoints() > 0) + "/" + respecScrolls();
    }

    private static int freeSlot() {
        return ClassSlotRules.firstFreeSlot(classes(), ProgressionService.get(player()).level());
    }

    /**
     * Vertical offsets (from the top of the tab) of each section: a heading with a rule, a short muted help where the
     * player has something to do, then its content. The buttons are built where the render draws the labels.
     */
    private record Layout(int classLines, int classHelp, int classButtons, int jobHeading, int jobRow, int blacksmithRow, int professionRows, int jobHelp,
                          int jobButtons, int respecHeading, int respecHelp, int respecButton, int paidRespecButton, int defenseHeading, int viewHeading, int titles) {
    }

    private Layout layout() {
        return layout(width);
    }

    /** The lines {@code text} takes in a view {@code width} wide. */
    private static int lines(Component text, int width) {
        return Math.max(1, font().split(text, Math.max(1, width)).size());
    }

    private static Component chooseClassHelp() {
        return Component.translatable("screen.mitofus.choose_class", freeSlot() + 1);
    }

    /** The help over the job buttons, then where to learn each job an artisan still has to teach the player. */
    private static Component jobHelp() {
        MutableComponent help = Component.translatable(classes().job().isEmpty() ? "screen.mitofus.choose_job"
                : classes().jobFreeUsed() ? "screen.mitofus.job_change_paid" : "screen.mitofus.job_change_first_free");
        Definitions.all(player().level(), ModDatapackRegistries.JOB).stream()
                .filter(entry -> entry.value().selectable() && !JobInvitations.invited(player(), entry.value())
                        && classes().job().map(current -> !current.equals(entry.id())).orElse(true))
                .forEach(entry -> help.append("\n").append(JobInvitations.hint(entry.id())));
        return help;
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
        int classHelp = -1;
        int classButtons = -1;
        if (freeSlot() >= 0) {
            classHelp = y;
            y += lines(chooseClassHelp(), width) * LINE + 2;
            classButtons = y;
            y += rowsHeight(classChoices().size(), perRow(names(classChoices(), PlayerClassDefinition::name), width));
        }
        int jobHeading = y + SECTION_GAP;
        y = jobHeading + HEADING;
        int jobRow = y;
        if (classes().job().isPresent()) {
            // Its name and what it gives, then the other jobs to change to.
            y += 2 * LINE;
        }
        // The blacksmith level, whatever the job: everyone earns it at the forge and the smelter.
        int blacksmithRow = y;
        y += LINE;
        int professionRows = y;
        y += professions().size() * LINE;
        int jobHelp = y;
        y += lines(jobHelp(), width) * LINE + 2;
        int jobButtons = y;
        y += rowsHeight(jobChoices().size(), perRow(names(jobChoices(), JobDefinition::name), width));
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
        return new Layout(classLines, classHelp, classButtons, jobHeading, jobRow, blacksmithRow, professionRows, jobHelp, jobButtons, respecHeading, respecHelp,
                respecButton, paidRespecButton, defenseHeading,
                viewHeading, titlesHeading + HEADING);
    }

    /** The classes that can fill the open slot. */
    private static List<Definitions.Entry<PlayerClassDefinition>> classChoices() {
        return Definitions.all(player().level(), ModDatapackRegistries.PLAYER_CLASS).stream()
                .filter(entry -> entry.value().selectable() && !classes().hasClass(entry.id()))
                .toList();
    }

    /** The jobs to choose, or to change to when one is chosen; a job an artisan teaches only once they have invited the player. */
    private static List<Definitions.Entry<JobDefinition>> jobChoices() {
        return Definitions.all(player().level(), ModDatapackRegistries.JOB).stream()
                .filter(entry -> entry.value().selectable() && classes().job().map(current -> !current.equals(entry.id())).orElse(true))
                .filter(entry -> JobInvitations.invited(player(), entry.value()))
                .toList();
    }

    /** The jobs that are learned once and keep their own level, learned or not. */
    private static List<Definitions.Entry<JobDefinition>> professions() {
        return Definitions.all(player().level(), ModDatapackRegistries.JOB).stream()
                .filter(entry -> ProfessionService.balance(player(), entry.id()).isPresent())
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
                        .tooltip(Tooltip.create(classTooltip(entry.id(), entry.value())));
            });
        }
        classes().job().ifPresent(current -> {
            List<Definitions.Entry<JobDefinition>> others = jobChoices();
            addRow(addWidget, names(others, JobDefinition::name), layout.jobButtons(), i -> {
                Definitions.Entry<JobDefinition> entry = others.get(i);
                return Button.builder(entry.value().name(), b -> confirm(Component.translatable("screen.mitofus.job_change_title", entry.value().name()),
                                jobChoiceText(entry.value()).copy().append("\n").append(Component.translatable("screen.mitofus.job_change_price",
                                        jobChangePrice(entry.value()))), () -> PacketDistributor.sendToServer(new ChangeJobPayload(entry.id()))))
                        .tooltip(Tooltip.create(jobTooltip(entry.id(), entry.value())));
            });
        });
        if (classes().job().isEmpty()) {
            List<Definitions.Entry<JobDefinition>> jobs = jobChoices();
            addRow(addWidget, names(jobs, JobDefinition::name), layout.jobButtons(), i -> {
                Definitions.Entry<JobDefinition> entry = jobs.get(i);
                return Button.builder(entry.value().name(), b -> confirm(Component.translatable("screen.mitofus.job_choice_title", entry.value().name()),
                                jobChoiceText(entry.value()), () -> PacketDistributor.sendToServer(new ChooseJobPayload(entry.id()))))
                        .tooltip(Tooltip.create(jobTooltip(entry.id(), entry.value())));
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

    /** Everything a job gives, visible before choosing it. */
    static Component jobChoiceText(JobDefinition definition) {
        MutableComponent text = definition.description().copy();
        if (!definition.bonusStats().isEmpty()) {
            text.append("\n\n").append(Component.translatable("screen.mitofus.choice_bonuses")).append(" ").append(bonusText(definition.bonusStats()));
        }
        text.append("\n").append(Component.translatable("screen.mitofus.choice_skills")).append(" ").append(names(ModDatapackRegistries.SKILL, definition.skills(), SkillDefinition::name));
        return text.append("\n\n").append(Component.translatable("screen.mitofus.job_choice_once"));
    }

    /** What a job gives, in one line: its bonuses, the blacksmith levels it adds and its skills. No perks yet (phase F). */
    static Component jobGives(JobDefinition definition) {
        MutableComponent text = Component.translatable("screen.mitofus.job_gives").append(" ");
        if (!definition.bonusStats().isEmpty()) {
            text.append(bonusText(definition.bonusStats()));
        }
        if (definition.smithingBonus() > 0) {
            text.append(Component.translatable("screen.mitofus.job_smithing_bonus", definition.smithingBonus())).append("  ");
        }
        return text.append(Component.translatable("screen.mitofus.choice_skills")).append(" ")
                .append(names(ModDatapackRegistries.SKILL, definition.skills(), SkillDefinition::name));
    }

    /** What changing to {@code job} costs now: "free" for the first change, else its price. */
    private static Component jobChangePrice(JobDefinition job) {
        int gold = ClassSlotRules.jobChangeCost(classes(), job.changeCost());
        return gold == 0 ? Component.translatable("screen.mitofus.job_change_free") : MoneyText.iron(Money.iron(gold));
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

    /** The class description and bonuses, then what it would give with the player's job at each step. */
    private static Component classTooltip(ResourceLocation id, PlayerClassDefinition definition) {
        MutableComponent text = definition.description().copy();
        if (!definition.bonusStats().isEmpty()) {
            text.append("\n").append(bonusText(definition.bonusStats()));
        }
        classes().job().ifPresent(job -> text.append(SynergyText.synergyLines(player().level(), id, job)));
        return text;
    }

    /** The job description, then what each class the player has placed would give with it at each step. */
    private static Component jobTooltip(ResourceLocation id, JobDefinition definition) {
        MutableComponent text = definition.description().copy().append("\n").append(jobGives(definition));
        for (ClassSlot placed : classes().slots()) {
            text.append(SynergyText.synergyLines(player().level(), placed.classId(), id));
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

    /** The blacksmith level with its stage and XP; the tooltip gives what makes it up. */
    private void renderBlacksmith(GuiGraphics graphics, int y, int mouseX, int mouseY) {
        BlacksmithLevel level = ProgressionService.blacksmith(player());
        UiStyle.text(graphics, font(), UiStyle.ellipsize(font(), level.summary(), width), left, y, UiStyle.TEXT);
        if (mouseX >= left && mouseX < left + width && mouseY >= y - 1 && mouseY < y + LINE - 1) {
            deferTooltip(level.tooltip().stream().flatMap(line -> font().split(line, 200).stream()).toList());
        }
    }

    /** One line per job with a level of its own: its level, XP and milestone, or that it is still to be learned. */
    private void renderProfessions(GuiGraphics graphics, int y, int mouseX, int mouseY) {
        for (Definitions.Entry<JobDefinition> job : professions()) {
            Component name = job.value().name();
            var level = ProfessionService.level(player(), job.id());
            Component line = level.map(earned -> earned.summary(name))
                    .orElseGet(() -> Component.translatable("screen.mitofus.profession.unlearned", name));
            UiStyle.text(graphics, font(), UiStyle.ellipsize(font(), line, width), left, y, level.isPresent() ? UiStyle.TEXT : UiStyle.MUTED);
            if (mouseX >= left && mouseX < left + width && mouseY >= y - 1 && mouseY < y + LINE - 1) {
                List<Component> tooltip = new ArrayList<>(level.map(earned -> earned.tooltip(name))
                        .orElseGet(() -> List.of(line, Component.translatable("screen.mitofus.profession.how_to_learn"))));
                ProfessionService.balance(player(), job.id()).ifPresent(balance -> balance.activities().forEach((activity, reward) ->
                        tooltip.add(Component.translatable("screen.mitofus.profession.activity." + activity.getSerializedName(), reward.xp()))));
                deferTooltip(tooltip.stream().flatMap(text -> font().split(text, 200).stream()).toList());
            }
            y += LINE;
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
            Component name = SynergyText.className(player().level(), placed.classId());
            Component xp = Component.translatable("screen.mitofus.class_xp", placed.classXp(),
                    ProgressionRules.xpToNextLevel(Balance.current(), placed.classLevel()));
            int xpWidth = font().width(xp);
            UiStyle.text(graphics, font(), UiStyle.ellipsize(font(), Component.translatable("screen.mitofus.class_slot_level", placed.slot() + 1, name,
                    placed.classLevel(), placed.grade().displayName()), width - xpWidth - 6), left, classY, UiStyle.TEXT);
            UiStyle.text(graphics, font(), xp, left + width - xpWidth, classY, UiStyle.MUTED);
            classY += LINE;
        }
        if (layout.classHelp() >= 0) {
            help(graphics, chooseClassHelp(), top + layout.classHelp());
        }
        heading(graphics, Component.translatable("screen.mitofus.job"), top + layout.jobHeading());
        classes().job().ifPresent(id -> {
            UiStyle.text(graphics, font(), Definitions.get(player().level(), ModDatapackRegistries.JOB, id)
                    .map(JobDefinition::name).orElse(Component.literal(id.toString())), left, top + layout.jobRow(), UiStyle.TEXT);
            Definitions.get(player().level(), ModDatapackRegistries.JOB, id).ifPresent(job -> {
                Component gives = jobGives(job);
                UiStyle.text(graphics, font(), UiStyle.ellipsize(font(), gives, width), left, top + layout.jobRow() + LINE, UiStyle.GOOD);
            });
        });
        renderBlacksmith(graphics, top + layout.blacksmithRow(), mouseX, mouseY);
        renderProfessions(graphics, top + layout.professionRows(), mouseX, mouseY);
        help(graphics, jobHelp(), top + layout.jobHelp());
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
