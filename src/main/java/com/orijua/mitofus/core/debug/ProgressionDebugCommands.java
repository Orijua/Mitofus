package com.orijua.mitofus.core.debug;

import com.orijua.mitofus.feature.progression.BlacksmithLevel;
import com.orijua.mitofus.feature.progression.JobDefinition;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.orijua.mitofus.core.config.Balance;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.economy.Money;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.feature.progression.ClassSlotRules;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.progression.ProgressionRules;
import com.orijua.mitofus.feature.progression.ProfessionService;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.progression.StatType;
import com.orijua.mitofus.feature.progression.XpRate;
import com.orijua.mitofus.feature.progression.XpRateRules;
import com.orijua.mitofus.feature.progression.XpRateService;
import com.orijua.mitofus.feature.progression.XpRateText;
import com.orijua.mitofus.feature.quest.PlayerQuests;
import com.orijua.mitofus.feature.quest.QuestCompletedEvent;
import com.orijua.mitofus.feature.quest.QuestDefinition;
import com.orijua.mitofus.feature.quest.QuestService;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;
import com.orijua.mitofus.feature.talent.TalentRules;
import com.orijua.mitofus.feature.talent.TalentService;

/** Level, stats, XP, classes, resets and quests: subcommands of {@code /mitofus} for operators ({@link DebugCommands} lists them all). */
public final class ProgressionDebugCommands {
    private static final SuggestionProvider<CommandSourceStack> STATS = (ctx, builder) -> SharedSuggestionProvider.suggest(
            Arrays.stream(StatType.values()).map(StatType::getSerializedName), builder);

    private static final SuggestionProvider<CommandSourceStack> PROFESSIONS = (ctx, builder) -> SharedSuggestionProvider.suggest(
            Definitions.all(ctx.getSource().getLevel(), ModDatapackRegistries.JOB).stream().map(entry -> entry.id().getPath()), builder);

    private ProgressionDebugCommands() {
    }

    /** The {@code /mitofus} subcommands of this topic (Level, stats, XP, classes, resets and quests); the caller makes them operator-only. */
    static List<LiteralArgumentBuilder<CommandSourceStack>> nodes(CommandBuildContext context) {
        return List.of(
                Commands.literal("set")
                                .then(Commands.literal("blacksmith")
                                        .then(Commands.argument("level", IntegerArgumentType.integer(0, JobDefinition.MAX_LEVEL_LIMIT))
                                                .executes(ctx -> setBlacksmith(ctx, IntegerArgumentType.getInteger(ctx, "level")))))
                                .then(Commands.literal("level")
                                        .then(Commands.argument("level", IntegerArgumentType.integer(1, 1000))
                                                .executes(ctx -> setLevel(ctx, IntegerArgumentType.getInteger(ctx, "level")))))
                                .then(Commands.literal("class")
                                        .then(Commands.argument("class", StringArgumentType.word())
                                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(
                                                        Definitions.all(ctx.getSource().getLevel(), ModDatapackRegistries.PLAYER_CLASS).stream()
                                                                .map(entry -> entry.id().getPath()), builder))
                                                .executes(ctx -> setClass(ctx, OptionalInt.empty(), StringArgumentType.getString(ctx, "class")))
                                                .then(Commands.argument("slot", IntegerArgumentType.integer(1, ClassSlotRules.MAX_SLOTS))
                                                        .executes(ctx -> setClass(ctx, OptionalInt.of(IntegerArgumentType.getInteger(ctx, "slot") - 1),
                                                                StringArgumentType.getString(ctx, "class"))))))
                                .then(Commands.literal("classlevel")
                                        .then(Commands.argument("class", StringArgumentType.word())
                                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(placedClasses(ctx), builder))
                                                .then(Commands.argument("level", IntegerArgumentType.integer(1, 10_000))
                                                        .executes(ctx -> setClassLevelByName(ctx, StringArgumentType.getString(ctx, "class"),
                                                                IntegerArgumentType.getInteger(ctx, "level"))))))
                                .then(Commands.literal("grade")
                                        .then(Commands.argument("class", StringArgumentType.word())
                                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(placedClasses(ctx), builder))
                                                .then(Commands.argument("grade", IntegerArgumentType.integer(1, 5))
                                                        .executes(ctx -> setGrade(ctx, StringArgumentType.getString(ctx, "class"),
                                                                IntegerArgumentType.getInteger(ctx, "grade"))))))
                                .then(Commands.literal("profession")
                                        .then(Commands.argument("profession", StringArgumentType.word())
                                                .suggests(PROFESSIONS)
                                                .then(Commands.argument("level", IntegerArgumentType.integer(0, JobDefinition.MAX_LEVEL_LIMIT))
                                                        .executes(ctx -> setProfession(ctx, StringArgumentType.getString(ctx, "profession"),
                                                                IntegerArgumentType.getInteger(ctx, "level"))))))
                                .then(Commands.literal("mastery")
                                        .then(Commands.argument("profession", StringArgumentType.word())
                                                .suggests(PROFESSIONS)
                                                .executes(ctx -> setMastery(ctx, StringArgumentType.getString(ctx, "profession")))))
                                .then(Commands.literal("stat")
                                        .then(Commands.argument("stat", StringArgumentType.word())
                                                .suggests(STATS)
                                                .then(Commands.argument("value", IntegerArgumentType.integer(0, 100_000))
                                                        .executes(ctx -> setStat(ctx, IntegerArgumentType.getInteger(ctx, "value"))))))
                                .then(Commands.literal("iron")
                                        .then(Commands.argument("amount", LongArgumentType.longArg(0))
                                                .executes(ctx -> {
                                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                                    long amount = LongArgumentType.getLong(ctx, "amount");
                                                    player.setData(ModAttachments.PURSE.get(), new com.orijua.mitofus.feature.economy.Purse(amount));
                                                    ctx.getSource().sendSuccess(() -> Component.translatable("message.mitofus.debug_iron", Money.format(amount)), false);
                                                    return 1;
                                                })))
                                .then(Commands.literal("view")
                                        .then(Commands.argument("value", IntegerArgumentType.integer(0, 10_000))
                                                .executes(ctx -> {
                                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                                    int value = IntegerArgumentType.getInteger(ctx, "value");
                                                    player.setData(ModAttachments.VIEW, value);
                                                    ctx.getSource().sendSuccess(() -> Component.translatable("message.mitofus.debug_view", value), false);
                                                    return 1;
                                                }))),
                Commands.literal("xp")
                                .executes(ctx -> {
                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                    ProgressionRules.XpProgress progress = ProgressionRules.progress(Balance.current(), ProgressionService.get(player));
                                    XpRate rate = XpRateService.get(player);
                                    java.util.OptionalLong rawPerHour = XpRateRules.xpPerHour(rate);
                                    String perHour = rawPerHour.isPresent() ? String.valueOf(rawPerHour.getAsLong()) : "-";
                                    java.util.OptionalLong eta = XpRateText.etaMinutes(rate, progress.remaining());
                                    Component etaText = eta.isPresent() ? XpRateText.duration(eta.getAsLong()) : Component.literal("-");
                                    ctx.getSource().sendSuccess(() -> Component.translatable("message.mitofus.debug_xp",
                                            progress.level(), progress.xp(), progress.needed(), progress.remaining(), etaText, perHour,
                                            XpRateRules.coveredSeconds(rate), XpRateRules.WINDOW_MINUTES), false);
                                    ctx.getSource().sendSuccess(() -> ProgressionService.blacksmith(player).summary(), false);
                                    return 1;
                                }),
                Commands.literal("give")
                                .then(Commands.literal("grade")
                                        .then(Commands.argument("class", StringArgumentType.word())
                                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(placedClasses(ctx), builder))
                                                .executes(ctx -> gradeUp(ctx, StringArgumentType.getString(ctx, "class")))))
                                .then(Commands.literal("talents")
                                        .then(Commands.argument("class", StringArgumentType.word())
                                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(placedClasses(ctx), builder))
                                                .executes(ctx -> buyAllTalents(ctx, StringArgumentType.getString(ctx, "class")))))
                                .then(Commands.literal("talent")
                                        .then(Commands.argument("class", StringArgumentType.word())
                                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(placedClasses(ctx), builder))
                                                .then(Commands.argument("talent", ResourceLocationArgument.id())
                                                        .executes(ctx -> buyTalent(ctx, StringArgumentType.getString(ctx, "class"),
                                                                ResourceLocationArgument.getId(ctx, "talent"))))))
                                .then(Commands.literal("quest")
                                        .then(Commands.argument("quest", ResourceLocationArgument.id())
                                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggestResource(
                                                        Definitions.all(ctx.getSource().getLevel(), ModDatapackRegistries.QUEST).stream()
                                                                .map(Definitions.Entry::id), builder))
                                                .executes(ProgressionDebugCommands::completeQuest)))
                                .then(Commands.literal("xp")
                                        .then(Commands.argument("amount", IntegerArgumentType.integer(1))
                                                .executes(ctx -> {
                                                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                                                    ProgressionService.awardXp(player, IntegerArgumentType.getInteger(ctx, "amount"));
                                                    return 1;
                                                })))
                                .then(Commands.literal("gear")
                                        .then(Commands.argument("stat", StringArgumentType.word())
                                                .suggests(STATS)
                                                .then(Commands.argument("requirement", IntegerArgumentType.integer(1, 100_000))
                                                        .executes(ctx -> giveGear(ctx, OptionalInt.empty()))
                                                        .then(Commands.argument("bonus", IntegerArgumentType.integer(1, 100_000))
                                                                .executes(ctx -> giveGear(ctx, OptionalInt.of(IntegerArgumentType.getInteger(ctx, "bonus")))))))),
                Commands.literal("reset")
                                .then(Commands.literal("masteries")
                                        .executes(ctx -> {
                                            ProfessionService.resetMasteries(ctx.getSource().getPlayerOrException());
                                            ctx.getSource().sendSuccess(() -> Component.translatable("message.mitofus.debug_masteries_reset"), false);
                                            return 1;
                                        }))
                                .then(Commands.literal("talents")
                                        .executes(ctx -> {
                                            int refunded = TalentService.refundAll(ctx.getSource().getPlayerOrException());
                                            ctx.getSource().sendSuccess(() -> Component.translatable("message.mitofus.debug_talent_reset", refunded), false);
                                            return refunded;
                                        }))
                                .then(Commands.literal("xp")
                                        .executes(ctx -> {
                                            XpRateService.reset(ctx.getSource().getPlayerOrException());
                                            ctx.getSource().sendSuccess(() -> Component.translatable("message.mitofus.debug_xp_reset"), false);
                                            return 1;
                                        }))
                                .then(Commands.literal("all")
                                        .executes(ctx -> {
                                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                                            ModAttachments.resetAll(player);
                                            com.orijua.mitofus.feature.bag.BagService.confirm(player);
                                            ProgressionService.set(player, PlayerStats.starting(com.orijua.mitofus.core.config.Balance.current()));
                                            ctx.getSource().sendSuccess(() -> Component.translatable("message.mitofus.reset"), false);
                                            return 1;
                                        }))
                                .then(Commands.literal("quests")
                                        .executes(ctx -> {
                                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                                            player.setData(ModAttachments.PLAYER_QUESTS, PlayerQuests.EMPTY);
                                            ctx.getSource().sendSuccess(() -> Component.translatable("message.mitofus.quests_reset"), false);
                                            return 1;
                                        })));
    }

    /** Sets the blacksmith level (its smithing XP); the reply gives the level every screen shows, with what the mastery adds. */
    private static int setBlacksmith(CommandContext<CommandSourceStack> ctx, int level) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ProgressionService.set(player, ProgressionService.get(player).withSmithingXp(ProgressionRules.smithingXpFor(level)));
        BlacksmithLevel now = ProgressionService.blacksmith(player);
        ctx.getSource().sendSuccess(() -> Component.translatable("message.mitofus.debug_smithing", now.base(), now.total()), false);
        return now.total();
    }

    /** Puts any class (basic or hidden) in a slot whatever the player's level, for testing; it keeps the skills already learned. */
    private static int setClass(CommandContext<CommandSourceStack> ctx, OptionalInt chosenSlot, String name) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ResourceLocation id = com.orijua.mitofus.Mitofus.id(name);
        // With no slot given: the class's own slot if it has one, else the first free slot, else the first.
        int slot = chosenSlot.orElseGet(() -> ClassService.slotOf(player, id).orElseGet(() -> {
            for (int i = 0; i < ClassSlotRules.MAX_SLOTS; i++) {
                if (ClassService.classes(player).slot(i).isEmpty()) {
                    return i;
                }
            }
            return 0;
        }));
        if (!ClassService.forceClass(player, slot, id)) {
            ctx.getSource().sendFailure(Component.translatable("message.mitofus.debug_no_class", name));
            return 0;
        }
        return 1;
    }

    /** Sets the level of the class in a slot (its XP back to 0). */
    private static int setClassLevel(CommandContext<CommandSourceStack> ctx, int slot, int level) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        if (!ClassService.setClassLevel(player, slot, level)) {
            ctx.getSource().sendFailure(Component.translatable("message.mitofus.debug_no_class_slot", slot + 1));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.translatable("message.mitofus.debug_class_level", slot + 1, level), false);
        return level;
    }

    /** The classes the command's player has placed, as the names the commands take. */
    private static java.util.List<String> placedClasses(CommandContext<CommandSourceStack> ctx) {
        if (!(ctx.getSource().getEntity() instanceof ServerPlayer player)) {
            return java.util.List.of();
        }
        return ClassService.classes(player).slots().stream().map(slot -> slot.classId().getPath()).toList();
    }

    /** Like {@code classlevel <slot>} but by class name, so the Profile's slot numbers (from 1) cannot be confused with the command's (from 0). */
    private static int setClassLevelByName(CommandContext<CommandSourceStack> ctx, String name, int level) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        var slot = ClassService.slotOf(player, com.orijua.mitofus.Mitofus.id(name));
        if (slot.isEmpty()) {
            ctx.getSource().sendFailure(Component.translatable("message.mitofus.debug_class_not_placed", name));
            return 0;
        }
        return setClassLevel(ctx, slot.get(), level);
    }

    /** Raises the class level (enough points for the whole tree) and buys every node of its tree, for testing grades. */
    private static int buyAllTalents(CommandContext<CommandSourceStack> ctx, String name) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        var slot = ClassService.slotOf(player, com.orijua.mitofus.Mitofus.id(name));
        if (slot.isEmpty()) {
            ctx.getSource().sendFailure(Component.translatable("message.mitofus.debug_class_not_placed", name));
            return 0;
        }
        var all = TalentService.all(player.level());
        int bought = 0;
        boolean progress = true;
        while (progress) {
            progress = false;
            for (ResourceLocation node : all.keySet()) {
                var placed = ClassService.classes(player).slot(slot.get()).orElseThrow();
                var check = TalentRules.check(all, placed, node);
                if (check == TalentRules.Buy.POINTS) {
                    ClassService.setClassLevel(player, slot.get(), placed.classLevel() + all.get(node).cost());
                } else if (check == TalentRules.Buy.GRADE) {
                    player.setData(ModAttachments.PLAYER_CLASSES, ClassService.classes(player).withSlot(placed.withGrade(all.get(node).minGrade())));
                }
                if (TalentService.buy(player, slot.get(), node) == TalentRules.Buy.OK) {
                    bought++;
                    progress = true;
                }
            }
        }
        int total = bought;
        ctx.getSource().sendSuccess(() -> Component.translatable("message.mitofus.debug_talent_buyall", name, total), false);
        return total;
    }

    /** Buys a talent node for the class in a slot, through the same checks as the screen. */
    private static int buyTalent(CommandContext<CommandSourceStack> ctx, String className, ResourceLocation node) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        var slot = ClassService.slotOf(player, com.orijua.mitofus.Mitofus.id(className));
        if (slot.isEmpty()) {
            ctx.getSource().sendFailure(Component.translatable("message.mitofus.debug_class_not_placed", className));
            return 0;
        }
        if (TalentService.buy(player, slot.get(), node) != TalentRules.Buy.OK) {
            ctx.getSource().sendFailure(Component.translatable("message.mitofus.debug_talent_failed", node.toString()));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.translatable("message.mitofus.debug_talent_bought", node.toString()), false);
        return 1;
    }

    /** Raises the grade of the class in a slot by one, if the class level and the grade requirements allow it. */
    private static int gradeUp(CommandContext<CommandSourceStack> ctx, String className) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        var found = ClassService.slotOf(player, com.orijua.mitofus.Mitofus.id(className));
        if (found.isEmpty()) {
            ctx.getSource().sendFailure(Component.translatable("message.mitofus.debug_class_not_placed", className));
            return 0;
        }
        int slot = found.get() + 1;
        ClassSlotRules.Advance result = ClassService.advanceGrade(player, slot - 1);
        String failure = switch (result) {
            case OK -> null;
            case NO_CLASS -> "message.mitofus.debug_grade_no_class";
            case MAX_GRADE -> "message.mitofus.debug_grade_max";
            case LEVEL_TOO_LOW -> "message.mitofus.debug_grade_level";
            case JOB_TOO_LOW -> "message.mitofus.debug_grade_job";
        };
        if (failure != null) {
            ctx.getSource().sendFailure(Component.translatable(failure, slot));
            return 0;
        }
        return 1;
    }

    /** Debug: puts a placed class at grade 1 (Apprentice) to 5 (Grand Master) with no requirements, to test grades and their quests. */
    private static int setGrade(CommandContext<CommandSourceStack> ctx, String name, int grade) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        var slot = ClassService.slotOf(player, com.orijua.mitofus.Mitofus.id(name));
        if (slot.isEmpty()) {
            ctx.getSource().sendFailure(Component.translatable("message.mitofus.debug_class_not_placed", name));
            return 0;
        }
        var placed = ClassService.classes(player).slot(slot.get()).orElseThrow();
        var newGrade = com.orijua.mitofus.feature.progression.ClassGrade.values()[grade - 1];
        player.setData(ModAttachments.PLAYER_CLASSES, ClassService.classes(player).withSlot(placed.withGrade(newGrade)));
        ProgressionService.refreshEffects(player);
        ctx.getSource().sendSuccess(() -> Component.translatable("message.mitofus.debug_grade_set", name, newGrade.displayName()), false);
        return grade;
    }

    /** Sets the level of a profession (its XP), as {@code set blacksmith} does for that one. A profession that is no mastery works up to its cap. */
    private static int setProfession(CommandContext<CommandSourceStack> ctx, String name, int level) throws CommandSyntaxException {
        ResourceLocation id = com.orijua.mitofus.Mitofus.id(name);
        if (id.equals(ClassService.BLACKSMITH)) {
            return setBlacksmith(ctx, level);
        }
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        if (!ProfessionService.setLevel(player, id, level)) {
            ctx.getSource().sendFailure(Component.translatable("message.mitofus.debug_no_profession", name));
            return 0;
        }
        int now = ProfessionService.workingLevel(player, id);
        ctx.getSource().sendSuccess(() -> Component.translatable("message.mitofus.debug_profession", name, now), false);
        return Math.max(1, now);
    }

    /** Makes a profession a mastery whatever its level, or gives a legendary form as its quest would. */
    private static int setMastery(CommandContext<CommandSourceStack> ctx, String name) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ResourceLocation id = com.orijua.mitofus.Mitofus.id(name);
        if (ProfessionService.grantLegendary(player, id)) {
            return 1;
        }
        if (!ProfessionService.forceMastery(player, id)) {
            ctx.getSource().sendFailure(Component.translatable("message.mitofus.debug_no_mastery", name));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.translatable("message.mitofus.debug_mastery", name), false);
        return 1;
    }

    /** Raising the level also brings the stat points those levels give, as levelling up would. */
    private static int setLevel(CommandContext<CommandSourceStack> ctx, int level) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        PlayerStats stats = ProgressionService.get(player);
        int gained = Math.max(0, level - stats.level()) * Balance.current().statPointsPerLevel();
        ProgressionService.set(player, stats.withProgress(level, 0, stats.freePoints() + gained));
        player.setHealth(player.getMaxHealth());
        ctx.getSource().sendSuccess(() -> Component.translatable("message.mitofus.debug_level", level, gained), false);
        return level;
    }

    /** The stat named by the {@code stat} argument; fails with {@code debug_bad_stat} if there is none by that name. */
    private static StatType statArg(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        String name = StringArgumentType.getString(ctx, "stat");
        return StatType.byName(name)
                .orElseThrow(() -> new SimpleCommandExceptionType(Component.translatable("message.mitofus.debug_bad_stat", name)).create());
    }

    private static int setStat(CommandContext<CommandSourceStack> ctx, int value) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        StatType stat = statArg(ctx);
        ProgressionService.set(player, ProgressionService.get(player).with(stat, value));
        ctx.getSource().sendSuccess(() -> Component.translatable("message.mitofus.debug_stat", stat.displayName(), value), false);
        return value;
    }

    /** Gives a sword that requires points of a stat and, with a bonus, a chestplate that gives points of it. */
    private static int giveGear(CommandContext<CommandSourceStack> ctx, OptionalInt bonus) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        StatType stat = statArg(ctx);
        int requirement = IntegerArgumentType.getInteger(ctx, "requirement");
        int given = DebugGear.give(player, stat, requirement, bonus);
        ctx.getSource().sendSuccess(() -> bonus.isPresent()
                ? Component.translatable("message.mitofus.debug_gear_bonus", stat.displayName(), requirement, bonus.getAsInt())
                : Component.translatable("message.mitofus.debug_gear", stat.displayName(), requirement), false);
        return given;
    }

    /**
     * Marks the quest done along with every quest before it in its chain ({@code requires_quest}), and tells the
     * listeners as if each had been claimed. Hidden ones count as discovered. Gives the item and XP rewards ({@link QuestService#giveRewards})
     * of the named quest only, and only if it was not done yet (so repeating the command does not duplicate them); the earlier quests of the
     * chain give nothing. It does not grant the class reward (it changes the class without the confirmation the window asks for) nor touch loans.
     */
    private static int completeQuest(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer player = ctx.getSource().getPlayerOrException();
        ResourceLocation id = ResourceLocationArgument.getId(ctx, "quest");
        List<ResourceLocation> chain = new ArrayList<>();
        Optional<ResourceLocation> next = Optional.of(id);
        while (next.isPresent() && !chain.contains(next.get())) {
            ResourceLocation current = next.get();
            QuestDefinition quest = Definitions.get(player.level(), ModDatapackRegistries.QUEST, current)
                    .orElseThrow(() -> new SimpleCommandExceptionType(Component.translatable("message.mitofus.debug_bad_quest", current)).create());
            chain.addFirst(current);
            next = quest.requiresQuest();
        }
        PlayerQuests quests = QuestService.get(player);
        List<ResourceLocation> done = chain.stream().filter(quest -> !quests.isCompleted(quest)).toList();
        PlayerQuests updated = quests;
        for (ResourceLocation quest : done) {
            updated = updated.discover(quest).complete(quest);
        }
        player.setData(ModAttachments.PLAYER_QUESTS, updated);
        if (done.contains(id)) {
            QuestDefinition requested = Definitions.get(player.level(), ModDatapackRegistries.QUEST, id).orElseThrow();
            QuestService.giveRewards(player, requested);
            requested.talentReward().ifPresent(reward ->
                    com.orijua.mitofus.feature.combination.LegendService.grantTalent(player, reward.combination(), reward.talent()));
        }
        done.forEach(quest -> NeoForge.EVENT_BUS.post(new QuestCompletedEvent(player, quest)));
        QuestService.checkDiscoveries(player);
        ctx.getSource().sendSuccess(() -> Component.translatable("message.mitofus.debug_quest_complete", id.toString(), done.size()), false);
        return done.size();
    }
}
