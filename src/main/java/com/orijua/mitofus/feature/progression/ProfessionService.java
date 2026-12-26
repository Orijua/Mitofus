package com.orijua.mitofus.feature.progression;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.JobXpBalance;
import com.orijua.mitofus.core.config.MasteryBalance;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.save.PreservedAttachments;
import com.orijua.mitofus.feature.economy.Money;
import com.orijua.mitofus.feature.economy.Wallet;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.feature.skill.SkillService;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The professions: every one is open to everybody and earns XP by its work up to {@link MasteryBalance#capWithoutMastery}; the few that
 * are masteries go on to their own maximum. A mastery also gives what its {@link JobDefinition} says (skills, blacksmith levels), in its
 * legendary form if the player earned it. The only place that writes {@link PlayerProfessions}.
 */
public final class ProfessionService {
    /** Work took a profession to one of its milestones. Only the player who did it hears it. */
    public static final ResourceLocation MILESTONE_CUE = Mitofus.id("profession/milestone");

    private static final String ATTACHMENT = "player_professions";

    private ProfessionService() {
    }

    public static PlayerProfessions get(Player player) {
        return player.getData(ModAttachments.PLAYER_PROFESSIONS);
    }

    /** Every profession, in data order; the legendary forms are not professions of their own. */
    public static List<Definitions.Entry<JobDefinition>> all(Player player) {
        return Definitions.all(player.level(), ModDatapackRegistries.JOB).stream().filter(entry -> !entry.value().legendary()).toList();
    }

    public static Optional<JobXpBalance> balance(Player player, ResourceLocation profession) {
        return Definitions.get(player.level(), ModDatapackRegistries.JOB_XP, profession);
    }

    private static Optional<JobDefinition> definition(Player player, ResourceLocation profession) {
        return Definitions.get(player.level(), ModDatapackRegistries.JOB, profession);
    }

    /** The level {@code profession} stops at now: its own maximum as a mastery, no more than the common cap otherwise. */
    public static int cap(Player player, ResourceLocation profession) {
        int max = definition(player, profession).map(JobDefinition::maxLevel).orElse(JobDefinition.DEFAULT_MAX_LEVEL);
        return get(player).mastered(profession) ? max : Math.min(max, MasteryBalance.current().capWithoutMastery());
    }

    /** Where the XP of a profession that works up to {@code cap} stops: a mastery's never does, so what it earns past its maximum is kept. */
    private static int xpLimit(PlayerProfessions professions, ResourceLocation profession, int xpAtCap) {
        return professions.mastered(profession) ? Integer.MAX_VALUE : xpAtCap;
    }

    /** The smithing XP the player cannot pass now. */
    static int smithingXpLimit(Player player) {
        return xpLimit(get(player), ClassService.BLACKSMITH, ProgressionRules.smithingXpFor(cap(player, ClassService.BLACKSMITH)));
    }

    /** The earned level of a profession with a {@code job_xp} file; empty without one (the blacksmith, or missing data). Works on both sides. */
    public static Optional<ProfessionLevel> level(Player player, ResourceLocation profession) {
        PlayerProfessions professions = get(player);
        return balance(player, profession).filter(balance -> definition(player, profession).isPresent())
                .map(balance -> ProfessionLevel.of(professions.xp(profession), cap(player, profession), professions.mastered(profession), balance));
    }

    /** The level any profession works at, the blacksmith too (without what its mastery adds); 0 if it has none. */
    public static int workingLevel(Player player, ResourceLocation profession) {
        return profession.equals(ClassService.BLACKSMITH) ? ProgressionService.blacksmith(player).base()
                : level(player, profession).map(ProfessionLevel::level).orElse(0);
    }

    /** The legendary form of {@code profession} the player earned, if any. */
    public static Optional<Definitions.Entry<JobDefinition>> legendaryForm(Player player, ResourceLocation profession) {
        return get(player).legendary().stream()
                .flatMap(id -> definition(player, id).map(form -> new Definitions.Entry<>(id, form)).stream())
                .filter(entry -> entry.value().legendaryFormOf().filter(profession::equals).isPresent())
                .findFirst();
    }

    /** What the player's masteries give now, each in its legendary form if they earned it. */
    public static List<JobDefinition> activeForms(Player player) {
        return get(player).masteries().stream().flatMap(profession -> form(player, profession).stream()).toList();
    }

    private static Optional<JobDefinition> form(Player player, ResourceLocation profession) {
        return legendaryForm(player, profession).map(Definitions.Entry::value).or(() -> definition(player, profession));
    }

    /** Whether the player may make what asks for {@code job}: a mastery they hold, or a legendary form, whose right is never lost. */
    public static boolean holds(Player player, ResourceLocation job) {
        PlayerProfessions professions = get(player);
        // The job saved before the masteries counts too, so the right holds even while the professions cannot be read.
        return professions.mastered(job) || professions.legendary().contains(job)
                || player.getData(ModAttachments.PLAYER_CLASSES).job().filter(job::equals).flatMap(old -> definition(player, old))
                        .filter(JobDefinition::legendary).isPresent();
    }

    // ---- Masteries ----

    public static MasteryRules.Check check(Player player, ResourceLocation profession, Optional<ResourceLocation> leaving) {
        return MasteryRules.check(get(player), profession, leaving, workingLevel(player, profession), legendaryForm(player, profession).isPresent(),
                MasteryBalance.current());
    }

    /** Whether {@code profession} could be a mastery now, in a free place or in another's. */
    public static boolean ready(Player player, ResourceLocation profession) {
        MasteryRules.Check check = check(player, profession, Optional.empty());
        return check == MasteryRules.Check.OK || check == MasteryRules.Check.NO_PLACE && MasteryBalance.current().masteries() > 0;
    }

    /**
     * Makes {@code profession} a mastery: in a free place at no cost, or in the place of {@code leaving}, which keeps its XP and works up
     * to the common cap again. The first changes are free, later ones cost gold.
     *
     * @return false if it is refused or the purse cannot pay it (the player is told why); nothing changes then
     */
    public static boolean master(ServerPlayer player, ResourceLocation profession, Optional<ResourceLocation> leaving) {
        Optional<JobDefinition> definition = definition(player, profession).filter(job -> !job.legendary());
        if (definition.isEmpty() || PreservedAttachments.blocked(player, ATTACHMENT)) {
            return false;
        }
        MasteryRules.Check check = check(player, profession, leaving);
        if (check == MasteryRules.Check.LEVEL_TOO_LOW) {
            player.displayClientMessage(Component.translatable("message.mitofus.mastery_level_too_low", definition.get().name(),
                    MasteryBalance.current().capWithoutMastery()), false);
        }
        if (check != MasteryRules.Check.OK) {
            return false;
        }
        PlayerProfessions before = get(player);
        int gold = leaving.isEmpty() ? 0 : MasteryRules.changeCost(before, MasteryBalance.current());
        if (gold > 0 && !Wallet.pay(player, Money.iron(gold))) {
            player.displayClientMessage(Component.translatable("message.mitofus.mastery_poor"), false);
            return false;
        }
        store(player, leaving.map(old -> before.withChangedMastery(old, profession)).orElseGet(() -> before.withMastery(profession)));
        leaving.ifPresent(old -> forgetSkills(player, old));
        learnSkills(player);
        ProgressionService.refreshEffects(player);
        announce(player, "message.mitofus.mastery_taken", form(player, profession).orElse(definition.get()).name());
        return true;
    }

    /**
     * A legendary form earned (a quest's {@code job_reward}): kept for good. It is the mastery of its profession, so it takes a free place
     * at once, whatever the level; with every place taken it waits until the player gives it one.
     *
     * @return false if {@code form} is not a legendary form, or the saved professions cannot be read (the next login gives it then)
     */
    public static boolean grantLegendary(ServerPlayer player, ResourceLocation form) {
        Optional<JobDefinition> definition = definition(player, form);
        Optional<ResourceLocation> profession = definition.flatMap(JobDefinition::legendaryFormOf);
        if (profession.isEmpty() || PreservedAttachments.unresolved(player, ATTACHMENT)) {
            return false;
        }
        PlayerProfessions earned = get(player).withLegendary(form);
        if (MasteryRules.placeFree(earned, MasteryBalance.current())) {
            earned = earned.withMastery(profession.get());
        }
        store(player, earned);
        learnSkills(player);
        ProgressionService.refreshEffects(player);
        announce(player, earned.mastered(profession.get()) ? "message.mitofus.legendary_form" : "message.mitofus.legendary_form_waits",
                definition.get().name());
        return true;
    }

    /**
     * At login: a character from before the masteries who was a legendary blacksmith, or had completed the quest that makes one, has
     * earned that form. No other mastery is assigned and nothing is charged.
     */
    static void recognizeLegendary(ServerPlayer player) {
        Set<ResourceLocation> earned = new HashSet<>();
        player.getData(ModAttachments.PLAYER_CLASSES).job().ifPresent(earned::add);
        Definitions.all(player.level(), ModDatapackRegistries.QUEST).stream()
                .filter(quest -> QuestService.get(player).isCompleted(quest.id()))
                .forEach(quest -> quest.value().jobReward().ifPresent(earned::add));
        earned.removeAll(get(player).legendary());
        earned.forEach(form -> grantLegendary(player, form));
        // Those that had to wait for skills that could not be read.
        learnSkills(player);
    }

    /** The skills the player's masteries give. */
    static Set<ResourceLocation> skills(Player player) {
        Set<ResourceLocation> skills = new HashSet<>();
        activeForms(player).forEach(form -> skills.addAll(form.skills()));
        return skills;
    }

    /** Not beside saved skills that could not be read: the login after they come back teaches what is missing. */
    private static void learnSkills(ServerPlayer player) {
        if (PreservedAttachments.unresolved(player, "player_skills")) {
            return;
        }
        skills(player).forEach(skill -> SkillService.learn(player, skill));
    }

    /** Forgets what only the mastery that was left taught, in either of its forms. */
    private static void forgetSkills(ServerPlayer player, ResourceLocation left) {
        Set<ResourceLocation> keep = skills(player);
        keep.addAll(ClassService.heldSkills(player));
        Set<ResourceLocation> taught = new HashSet<>();
        definition(player, left).ifPresent(job -> taught.addAll(job.skills()));
        legendaryForm(player, left).ifPresent(form -> taught.addAll(form.value().skills()));
        taught.stream().filter(skill -> !keep.contains(skill)).forEach(skill -> SkillService.forget(player, skill));
    }

    private static void announce(ServerPlayer player, String key, Component name) {
        player.displayClientMessage(Component.translatable(key, name), false);
        player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0f, 0.8f);
    }

    /** For operators: {@code profession} takes a free place whatever its level. */
    public static boolean forceMastery(ServerPlayer player, ResourceLocation profession) {
        PlayerProfessions before = get(player);
        if (definition(player, profession).filter(job -> !job.legendary()).isEmpty() || !MasteryRules.placeFree(before, MasteryBalance.current())
                || !store(player, before.withMastery(profession))) {
            return false;
        }
        learnSkills(player);
        ProgressionService.refreshEffects(player);
        return true;
    }

    /** For operators: no masteries and the free changes back. XP and legendary forms stay. */
    public static void resetMasteries(ServerPlayer player) {
        List<ResourceLocation> held = get(player).masteries();
        store(player, get(player).withoutMasteries());
        held.forEach(profession -> forgetSkills(player, profession));
        ProgressionService.refreshEffects(player);
    }

    /** For operators: the XP at which {@code level} starts. @return false for a profession with no level of this kind */
    public static boolean setLevel(ServerPlayer player, ResourceLocation profession, int level) {
        Optional<JobXpBalance> balance = balance(player, profession);
        if (definition(player, profession).isEmpty() || balance.isEmpty()) {
            return false;
        }
        store(player, get(player).withXp(profession, ProgressionRules.quadraticXpFor(level, balance.get().xpPerLevelSquared())));
        return true;
    }

    // ---- XP ----

    /** Only a real player in Survival or Adventure earns profession XP, not a machine acting as one. */
    public static boolean earnsXp(ServerPlayer player) {
        return !(player instanceof FakePlayer) && player.gameMode.isSurvival();
    }

    /** A finished piece of work: its XP goes to every profession whose reward {@code counts} it, the same in every world. */
    public static void worked(ServerPlayer player, JobXpBalance.Activity activity, Predicate<JobXpBalance.Reward> counts) {
        worked(player, activity, 1, counts);
    }

    /** The same for work that is measured: {@code amount} of it was done (see {@link JobXpBalance.Reward#xpFor}). */
    public static void worked(ServerPlayer player, JobXpBalance.Activity activity, int amount, Predicate<JobXpBalance.Reward> counts) {
        credit(player, all(player).stream().map(Definitions.Entry::id).toList(), activity, amount, false, counts);
    }

    /**
     * Like {@link #worked} for {@code profession} alone, for work that is paid only once and has to be marked as paid.
     *
     * @return whether it was paid, always in full: with no room for all of it under the cap, the pay waits
     */
    public static boolean workedAs(ServerPlayer player, ResourceLocation profession, JobXpBalance.Activity activity, Predicate<JobXpBalance.Reward> counts) {
        return credit(player, List.of(profession), activity, 1, true, counts);
    }

    /** Whether {@code player} can earn by this work and it is work of {@code profession}, even if at its cap it pays nothing. */
    public static boolean counts(ServerPlayer player, ResourceLocation profession, JobXpBalance.Activity activity, Predicate<JobXpBalance.Reward> counts) {
        return earnsXp(player) && balance(player, profession).map(balance -> balance.activities().get(activity)).filter(counts).isPresent();
    }

    private static boolean credit(ServerPlayer player, List<ResourceLocation> earners, JobXpBalance.Activity activity, int amount,
                                  boolean onlyInFull, Predicate<JobXpBalance.Reward> counts) {
        if (!earnsXp(player)) {
            return false;
        }
        PlayerProfessions before = get(player);
        PlayerProfessions professions = before;
        for (ResourceLocation profession : earners) {
            JobXpBalance balance = balance(player, profession).filter(xp -> definition(player, profession).isPresent()).orElse(null);
            JobXpBalance.Reward reward = balance == null ? null : balance.activities().get(activity);
            if (reward != null && counts.test(reward)) {
                int xpAtCap = ProgressionRules.quadraticXpFor(cap(player, profession), balance.xpPerLevelSquared());
                int limit = xpLimit(professions, profession, xpAtCap);
                if (!onlyInFull || (long) professions.xp(profession) + reward.xpFor(amount) <= limit) {
                    professions = professions.addXp(profession, reward.xpFor(amount), limit);
                }
            }
        }
        if (!store(player, professions)) {
            return false;
        }
        boolean milestone = false;
        for (ResourceLocation profession : earners) {
            Optional<JobXpBalance> balance = balance(player, profession);
            if (professions.xp(profession) != before.xp(profession) && balance.isPresent()) {
                int levelBefore = ProgressionRules.quadraticLevel(before.xp(profession), balance.get().xpPerLevelSquared());
                int level = workingLevel(player, profession);
                milestone |= balance.get().milestones().stream().anyMatch(at -> at > levelBefore && at <= level);
                tellIfReady(player, profession, levelBefore);
            }
        }
        if (milestone) {
            VfxEvents.toSelf(player, MILESTONE_CUE);
        }
        return true;
    }

    /** Tells the player once, when {@code profession} rises from {@code levelBefore} to the level at which it can become a mastery. */
    static void tellIfReady(ServerPlayer player, ResourceLocation profession, int levelBefore) {
        int cap = MasteryBalance.current().capWithoutMastery();
        if (levelBefore < cap && workingLevel(player, profession) >= cap && !get(player).mastered(profession)) {
            definition(player, profession).ifPresent(job ->
                    player.displayClientMessage(Component.translatable("message.mitofus.mastery_ready", job.name(), cap), false));
        }
    }

    /**
     * Saves a change, unless the original could not be read: nothing may be written beside a value that is not the real one.
     *
     * @return whether anything changed
     */
    private static boolean store(ServerPlayer player, PlayerProfessions professions) {
        if (professions.equals(get(player)) || PreservedAttachments.unresolved(player, ATTACHMENT)) {
            return false;
        }
        player.setData(ModAttachments.PLAYER_PROFESSIONS, professions);
        return true;
    }
}
