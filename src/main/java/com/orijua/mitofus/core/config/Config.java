package com.orijua.mitofus.core.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Balance knobs, in config/mitofus-server.toml (a world can override them in
 * saves/<world>/serverconfig/mitofus-server.toml).
 * A server config is synced to clients, so screens show the same numbers the server uses.
 * Code reads them through {@link Balance#current()}, never directly.
 */
public final class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();
    private static final Balance D = Balance.DEFAULT;

    static {
        BUILDER.push("progression");
    }

    private static final ModConfigSpec.IntValue STAT_POINTS_PER_LEVEL = BUILDER
            .comment("Free stat points granted on each level up.")
            .defineInRange("statPointsPerLevel", D.statPointsPerLevel(), 0, 100);
    private static final ModConfigSpec.DoubleValue KILL_XP_MULTIPLIER = BUILDER
            .comment("Kill XP = (max health + attack damage * killXpPerAttackDamage + armor * killXpPerArmor) * killXpMultiplier.",
                    "With the defaults a zombie (20 HP, 3 attack, 2 armor) gives 28.")
            .defineInRange("killXpMultiplier", D.killXpMultiplier(), 0.0, 100.0);
    private static final ModConfigSpec.DoubleValue KILL_XP_PER_ATTACK_DAMAGE = BUILDER
            .comment("How much each point of the mob's attack damage adds to its kill XP (see killXpMultiplier for the formula).")
            .defineInRange("killXpPerAttackDamage", D.killXpPerAttackDamage(), 0.0, 100.0);
    private static final ModConfigSpec.DoubleValue KILL_XP_PER_ARMOR = BUILDER
            .comment("How much each point of the mob's armor adds to its kill XP (see killXpMultiplier for the formula).")
            .defineInRange("killXpPerArmor", D.killXpPerArmor(), 0.0, 100.0);
    private static final ModConfigSpec.DoubleValue SPAWNER_XP_MULTIPLIER = BUILDER
            .comment("Kill XP multiplier for mobs that came from a spawner or trial spawner (anti-farming).")
            .defineInRange("spawnerXpMultiplier", D.spawnerXpMultiplier(), 0.0, 1.0);
    private static final ModConfigSpec.IntValue XP_BASE = BUILDER
            .comment("XP to the next level = xpBase + xpPerLevel * current level.")
            .defineInRange("xpBase", D.xpBase(), 1, 100_000);
    private static final ModConfigSpec.IntValue XP_PER_LEVEL = BUILDER
            .comment("See xpBase: XP to the next level grows by this much per level you already have.")
            .defineInRange("xpPerLevel", D.xpPerLevel(), 0, 100_000);
    private static final ModConfigSpec.IntValue PASSIVE_FULL_XP_UNTIL_LEVEL = BUILDER
            .comment("Peaceful mobs (animals and the like) give their normal XP up to this player level; from there it falls in a straight line",
                    "to 1 XP at passiveOneXpFromLevel. It does not affect monsters, neutral mobs or bosses. Villagers give no XP.")
            .defineInRange("passiveFullXpUntilLevel", PassiveXpBalance.DEFAULT.fullXpUntilLevel(), 0, PassiveXpBalance.MAX_LEVEL);
    private static final ModConfigSpec.IntValue PASSIVE_ONE_XP_FROM_LEVEL = BUILDER
            .comment("From this player level on, peaceful mobs give 1 XP. If it is not above passiveFullXpUntilLevel the drop is a single step.")
            .defineInRange("passiveOneXpFromLevel", PassiveXpBalance.DEFAULT.oneXpFromLevel(), 1, PassiveXpBalance.MAX_LEVEL);

    static {
        BUILDER.pop().push("mana");
    }

    private static final ModConfigSpec.DoubleValue BASE_MANA = BUILDER
            .comment("Max mana = baseMana + manaPerIntelligence * INT.")
            .defineInRange("baseMana", (double) D.baseMana(), 0.0, 10_000.0);
    private static final ModConfigSpec.DoubleValue MANA_PER_INTELLIGENCE = BUILDER
            .comment("See baseMana: maximum mana added by each point of intelligence.")
            .defineInRange("manaPerIntelligence", (double) D.manaPerIntelligence(), 0.0, 1_000.0);
    private static final ModConfigSpec.DoubleValue BASE_MANA_REGEN = BUILDER
            .comment("Mana per second = baseManaRegen + manaRegenPerIntelligence * INT.")
            .defineInRange("baseManaRegen", (double) D.baseManaRegen(), 0.0, 1_000.0);
    private static final ModConfigSpec.DoubleValue MANA_REGEN_PER_INTELLIGENCE = BUILDER
            .comment("See baseManaRegen: mana per second added by each point of intelligence.")
            .defineInRange("manaRegenPerIntelligence", (double) D.manaRegenPerIntelligence(), 0.0, 100.0);

    static {
        BUILDER.pop().push("stun");
    }

    private static final ModConfigSpec.DoubleValue STUN_LIFE_FRACTION = BUILDER
            .comment("A blow from a creature that takes this fraction of the victim's maximum life at once stuns it, player or mob (0.4 = 40%.")
            .defineInRange("lifeFraction", StunBalance.DEFAULT.lifeFraction(), 0.01, 1.0);
    private static final ModConfigSpec.IntValue STUN_DURATION_SECONDS = BUILDER
            .comment("Seconds a stunned creature cannot move or attack. 0 = stun is off. Duration is the mod's own design.")
            .defineInRange("durationSeconds", StunBalance.DEFAULT.durationSeconds(), 0, StunBalance.MAX_SECONDS);
    private static final ModConfigSpec.IntValue STUN_IMMUNITY_SECONDS = BUILDER
            .comment("Seconds after a stun ends in which the victim cannot be stunned again, so a stun cannot be chained. 0 = no immunity. Mod's own design.")
            .defineInRange("immunitySeconds", StunBalance.DEFAULT_IMMUNITY_SECONDS, 0, StunBalance.MAX_IMMUNITY_SECONDS);

    static {
        BUILDER.pop().push("skills");
    }

    private static final ModConfigSpec.IntValue SKILL_GLOBAL_COOLDOWN_TICKS = BUILDER
            .comment("Ticks after casting an active skill before any other one can be cast (20 = 1 second). 0 = no pause. Passives and the cooldown of each skill are not affected.")
            .defineInRange("globalCooldownTicks", SkillBalance.DEFAULT_TICKS, 0, SkillBalance.MAX_TICKS);

    static {
        BUILDER.pop().push("mobs");
    }

    private static final ModConfigSpec.IntValue MOB_LEVEL_SPREAD = BUILDER
            .comment("Hostile mobs spawn at the nearest player's level, plus or minus up to this many levels.")
            .defineInRange("levelSpread", D.mobLevelSpread(), 0, 100);
    private static final ModConfigSpec.DoubleValue MOB_HEALTH_PER_LEVEL = BUILDER
            .comment("Extra max health per level above 1, as a fraction of the base (0.08 = +8%).")
            .defineInRange("healthPerLevel", D.mobHealthPerLevel(), 0.0, 10.0);
    private static final ModConfigSpec.DoubleValue MOB_DAMAGE_PER_LEVEL = BUILDER
            .comment("Extra attack damage per level above 1, as a fraction of the base.")
            .defineInRange("damagePerLevel", D.mobDamagePerLevel(), 0.0, 10.0);
    private static final ModConfigSpec.DoubleValue ELITE_CHANCE = BUILDER
            .comment("Chance for a hostile mob to be an elite: glowing, +eliteStatBonus health and damage, eliteXpMultiplier XP.")
            .defineInRange("eliteChance", D.eliteChance(), 0.0, 1.0);
    private static final ModConfigSpec.DoubleValue ELITE_STAT_BONUS = BUILDER
            .comment("Extra health and damage of an elite, as a fraction (1.0 = +100%). See eliteChance.")
            .defineInRange("eliteStatBonus", D.eliteStatBonus(), 0.0, 100.0);
    private static final ModConfigSpec.DoubleValue ELITE_XP_MULTIPLIER = BUILDER
            .comment("Kill XP of an elite is multiplied by this. See eliteChance.")
            .defineInRange("eliteXpMultiplier", D.eliteXpMultiplier(), 1.0, 100.0);
    private static final ModConfigSpec.DoubleValue ELITE_EQUIPMENT_CHANCE = BUILDER
            .comment("Chance for an elite killed by a player to drop a rated piece from the #mitofus:elite_drops tag. Its material and quality depend on the elite's level (higher level: better material and a higher minimum rating).")
            .defineInRange("eliteEquipmentChance", D.eliteEquipmentChance(), 0.0, 1.0);
    private static final ModConfigSpec.DoubleValue ELITE_DROP_MIN_CHANCE = BUILDER
            .comment("The chance of an elite's equipment drop falls with its level (there is no level cap) and tends to this floor at very high levels. eliteEquipmentChance is the chance at level 1.")
            .defineInRange("eliteDropMinChance", RuleBalance.DEFAULT.eliteDropMinChance(), 0.0, 1.0);
    private static final ModConfigSpec.DoubleValue ELITE_DROP_DECAY = BUILDER
            .comment("Each level above 1, what is left of the elite drop chance above its floor is multiplied by this (0.92 = 8% less per level; 1.0 = the chance never falls).")
            .defineInRange("eliteDropDecay", RuleBalance.DEFAULT.eliteDropDecay(), 0.5, 1.0);
    private static final ModConfigSpec.IntValue SMITH_LEVEL = BUILDER
            .comment("Level shown for Smith, the village blacksmith (Jade and name tag). The mod's own design.")
            .defineInRange("smithLevel", RuleBalance.DEFAULT.smithLevel(), 1, RuleBalance.MAX_NPC_LEVEL);
    private static final ModConfigSpec.IntValue CHIEF_LEVEL = BUILDER
            .comment("Level shown for the village chief. The mod's own design.")
            .defineInRange("chiefLevel", RuleBalance.DEFAULT.chiefLevel(), 1, RuleBalance.MAX_NPC_LEVEL);
    private static final ModConfigSpec.IntValue VELASCO_LEVEL = BUILDER
            .comment("Level shown for Velasco. The mod's own design.")
            .defineInRange("velascoLevel", RuleBalance.DEFAULT.velascoLevel(), 1, RuleBalance.MAX_NPC_LEVEL);
    private static final ModConfigSpec.IntValue MENCIA_LEVEL = BUILDER
            .comment("Level shown for Mencia. The mod's own design.")
            .defineInRange("menciaLevel", RuleBalance.DEFAULT.menciaLevel(), 1, RuleBalance.MAX_NPC_LEVEL);

    private static final ModConfigSpec.IntValue BONE_LORD_MINIONS = BUILDER
            .comment("Skeletons the Bone Lord summons once. 0 = none.")
            .defineInRange("boneLordMinions", RuleBalance.DEFAULT.boneLordMinions(), 0, RuleBalance.MAX_MINIONS);
    private static final ModConfigSpec.DoubleValue BONE_LORD_REGEN = BUILDER
            .comment("Percent of its max health the Bone Lord heals each second when left alone (see boneLordOutOfCombatSeconds).")
            .defineInRange("boneLordRegenPercent", RuleBalance.DEFAULT.boneLordRegenPercent(), 0.0, 100.0);
    private static final ModConfigSpec.DoubleValue BONE_LORD_OUT_OF_COMBAT = BUILDER
            .comment("Seconds without being hurt before the Bone Lord starts healing.")
            .defineInRange("boneLordOutOfCombatSeconds", RuleBalance.DEFAULT.boneLordOutOfCombatSeconds(), 0.0, RuleBalance.MAX_SECONDS);

    static {
        BUILDER.pop().push("story");
    }

    private static final ModConfigSpec.EnumValue<Balance.ContestLoss> CONTEST_LOSS = BUILDER
            .comment("Losing the production contest against Mencia in Eibar: FAIL closes the quest for good, REMATCH allows",
                    "another try the next game day, AUTO fails it in a single-player world and gives a rematch in a shared one.")
            .defineEnum("contestLoss", D.contestLoss());

    private static final ContestBalance CONTEST = ContestBalance.DEFAULT;
    private static final ModConfigSpec.IntValue CONTEST_TIME_LIMIT_MINUTES = BUILDER
            .comment("Minutes of game time to forge the one piece of the contest against Mencia (the mod's own design).")
            .defineInRange("contestMinutes", CONTEST.timeLimitMinutes(), 1, ContestBalance.MAX_MINUTES);
    private static final ModConfigSpec.IntValue CONTEST_RIVAL_MIN = BUILDER
            .comment("Mencia's score is rolled between these two. A piece scores 100 per rating above Normal plus the precision",
                    "in percent (an Epic at 87% is 287). The defaults go from a fair Rare to a perfect Epic. If min is above max, they swap.")
            .defineInRange("rivalMinScore", CONTEST.rivalMinScore(), 0, ContestBalance.MAX_SCORE);
    private static final ModConfigSpec.IntValue CONTEST_RIVAL_MAX = BUILDER
            .comment("Most points Mencia can score.")
            .defineInRange("rivalMaxScore", CONTEST.rivalMaxScore(), 0, ContestBalance.MAX_SCORE);

    static {
        BUILDER.pop();
    }

    private static final RuleBalance RULE = RuleBalance.DEFAULT;

    static {
        BUILDER.push("apprentices");
    }

    private static final ApprenticeBalance APPRENTICE = ApprenticeBalance.DEFAULT;
    private static final ModConfigSpec.IntValue APPRENTICE_FIRST_LEVEL = BUILDER
            .comment("Apprentice blacksmiths (the mod's own design).",
                    "Effective smithing level that allows the first apprentice.")
            .defineInRange("firstApprenticeLevel", APPRENTICE.firstLevel(), 0, ApprenticeBalance.MAX_LEVEL);
    private static final ModConfigSpec.IntValue APPRENTICE_LEVELS_PER = BUILDER
            .comment("Smithing levels for each apprentice after the first (with the defaults: 1 at 50, 2 at 60... 5 at 90).")
            .defineInRange("levelsPerApprentice", APPRENTICE.levelsPerApprentice(), 1, ApprenticeBalance.MAX_LEVEL);
    private static final ModConfigSpec.IntValue APPRENTICE_MAX = BUILDER
            .comment("Most apprentices a smith may have. 0 turns them off (no new hires; the ones already hired stay).")
            .defineInRange("maxApprentices", APPRENTICE.maxApprentices(), 0, ApprenticeBalance.MAX_APPRENTICES);
    private static final ModConfigSpec.IntValue APPRENTICE_DAILY_WAGE = BUILDER
            .comment("Gold each apprentice costs per Minecraft day.")
            .defineInRange("dailyWage", APPRENTICE.dailyWage(), 1, ApprenticeBalance.MAX_GOLD);
    private static final ModConfigSpec.IntValue APPRENTICE_MAX_PAID_DAYS = BUILDER
            .comment("Days of wage that can be paid ahead.")
            .defineInRange("maxPaidDays", APPRENTICE.maxPaidDays(), 1, ApprenticeBalance.MAX_DAYS);
    private static final ModConfigSpec.IntValue APPRENTICE_CONTRACT_PRICE = BUILDER
            .comment("Gold Smith asks for each apprentice contract after the first, which he gives.")
            .defineInRange("contractPrice", APPRENTICE.contractPrice(), 1, ApprenticeBalance.MAX_GOLD);
    private static final ModConfigSpec.IntValue APPRENTICE_SLOWEST_SECONDS = BUILDER
            .comment("Seconds a beginner apprentice takes per piece; each smithing level takes half a second off, down to the fastest.",
                    "If slowest is below fastest, they swap.")
            .defineInRange("slowestSecondsPerPiece", APPRENTICE.slowestSecondsPerPiece(), 1, ApprenticeBalance.MAX_SECONDS);
    private static final ModConfigSpec.IntValue APPRENTICE_FASTEST_SECONDS = BUILDER
            .comment("Seconds the most skilled apprentice takes per piece.")
            .defineInRange("fastestSecondsPerPiece", APPRENTICE.fastestSecondsPerPiece(), 1, ApprenticeBalance.MAX_SECONDS);

    private static final ModConfigSpec.DoubleValue APPRENTICE_NAMED_CHANCE = BUILDER
            .comment("Chance (0 to 1) that a hired apprentice is a named NPC (grows without limit). With semiNamedChance it never passes 1.")
            .defineInRange("namedChance", RuleBalance.DEFAULT.namedChance(), 0.0, 1.0);
    private static final ModConfigSpec.DoubleValue APPRENTICE_SEMI_NAMED_CHANCE = BUILDER
            .comment("Chance (0 to 1) that a hired apprentice is semi-named (grows further than a normal one). If namedChance + this passes 1, this is cut.")
            .defineInRange("semiNamedChance", RuleBalance.DEFAULT.semiNamedChance(), 0.0, 1.0);

    static {
        BUILDER.pop();
    }

    public static final ModConfigSpec SPEC = BUILDER.build();

    private Config() {
    }

    /**
     * Cached snapshot of one balance. The spec is read once per load or reload, not per call: the HUD layers ask for
     * the balance every frame (BUG-104). {@link #invalidate()} runs from the config events, and the cache is built
     * lazily on the next read.
     */
    static final class Cached<T> {
        private final java.util.function.Supplier<T> builder;
        private volatile T value;

        Cached(java.util.function.Supplier<T> builder) {
            this.builder = builder;
        }

        T get() {
            T v = value;
            if (v == null) {
                v = builder.get();
                value = v;
            }
            return v;
        }

        void invalidate() {
            value = null;
        }
    }

    private static final java.util.List<Cached<?>> CACHES = new java.util.ArrayList<>();

    private static <T> Cached<T> cache(java.util.function.Supplier<T> builder) {
        Cached<T> c = new Cached<>(builder);
        CACHES.add(c);
        return c;
    }

    /** Hooks the cache invalidation to this spec's load, reload and unload events (mod event bus). */
    public static void register(net.neoforged.bus.api.IEventBus modBus) {
        modBus.addListener((net.neoforged.fml.event.config.ModConfigEvent.Loading e) -> invalidateFor(e));
        modBus.addListener((net.neoforged.fml.event.config.ModConfigEvent.Reloading e) -> invalidateFor(e));
        modBus.addListener((net.neoforged.fml.event.config.ModConfigEvent.Unloading e) -> invalidateFor(e));
    }

    private static void invalidateFor(net.neoforged.fml.event.config.ModConfigEvent event) {
        if (event.getConfig().getSpec() == SPEC) {
            invalidateCaches();
        }
    }

    /** Forgets every cached balance; called when the config is loaded, reloaded or unloaded. */
    static void invalidateCaches() {
        for (Cached<?> c : CACHES) {
            c.invalidate();
        }
    }

    private static final Cached<RuleBalance> RULE_BALANCE_CACHE = cache(Config::buildRuleBalance);
    private static final Cached<PassiveXpBalance> PASSIVE_XP_BALANCE_CACHE = cache(Config::buildPassiveXpBalance);
    private static final Cached<StunBalance> STUN_BALANCE_CACHE = cache(Config::buildStunBalance);
    private static final Cached<SkillBalance> SKILL_BALANCE_CACHE = cache(() -> new SkillBalance(SKILL_GLOBAL_COOLDOWN_TICKS.get()));
    private static final Cached<ApprenticeBalance> APPRENTICE_BALANCE_CACHE = cache(Config::buildApprenticeBalance);
    private static final Cached<ContestBalance> CONTEST_BALANCE_CACHE = cache(Config::buildContestBalance);
    private static final Cached<Balance> BALANCE_CACHE = cache(Config::buildBalance);

    static RuleBalance ruleBalance() {
        return RULE_BALANCE_CACHE.get();
    }


    static PassiveXpBalance passiveXpBalance() {
        return PASSIVE_XP_BALANCE_CACHE.get();
    }

    static SkillBalance skillBalance() {
        return SKILL_BALANCE_CACHE.get();
    }

    static StunBalance stunBalance() {
        return STUN_BALANCE_CACHE.get();
    }

    static ApprenticeBalance apprenticeBalance() {
        return APPRENTICE_BALANCE_CACHE.get();
    }

    static ContestBalance contestBalance() {
        return CONTEST_BALANCE_CACHE.get();
    }

    static Balance balance() {
        return BALANCE_CACHE.get();
    }

    static boolean isLoaded() {
        return SPEC.isLoaded();
    }

    private static RuleBalance buildRuleBalance() {
        double named = APPRENTICE_NAMED_CHANCE.get();
        double semi = Math.min(APPRENTICE_SEMI_NAMED_CHANCE.get(), 1.0 - named);
        return new RuleBalance(named, semi,
                BONE_LORD_MINIONS.get(), BONE_LORD_REGEN.get(), BONE_LORD_OUT_OF_COMBAT.get(),
                ELITE_DROP_MIN_CHANCE.get(), ELITE_DROP_DECAY.get(),
                SMITH_LEVEL.get(), CHIEF_LEVEL.get(), VELASCO_LEVEL.get(), MENCIA_LEVEL.get());
    }

    private static PassiveXpBalance buildPassiveXpBalance() {
        return new PassiveXpBalance(PASSIVE_FULL_XP_UNTIL_LEVEL.get(), PASSIVE_ONE_XP_FROM_LEVEL.get());
    }

    private static StunBalance buildStunBalance() {
        return new StunBalance(STUN_LIFE_FRACTION.get(), STUN_DURATION_SECONDS.get(), STUN_IMMUNITY_SECONDS.get());
    }

    private static ApprenticeBalance buildApprenticeBalance() {
        return new ApprenticeBalance(APPRENTICE_FIRST_LEVEL.get(), APPRENTICE_LEVELS_PER.get(), APPRENTICE_MAX.get(),
                APPRENTICE_DAILY_WAGE.get(), APPRENTICE_MAX_PAID_DAYS.get(), APPRENTICE_CONTRACT_PRICE.get(),
                APPRENTICE_SLOWEST_SECONDS.get(), APPRENTICE_FASTEST_SECONDS.get());
    }

    private static ContestBalance buildContestBalance() {
        return new ContestBalance(CONTEST_TIME_LIMIT_MINUTES.get(), CONTEST_RIVAL_MIN.get(), CONTEST_RIVAL_MAX.get());
    }

    private static Balance buildBalance() {
        return new Balance(
                STAT_POINTS_PER_LEVEL.get(), KILL_XP_MULTIPLIER.get(), KILL_XP_PER_ATTACK_DAMAGE.get(), KILL_XP_PER_ARMOR.get(),
                SPAWNER_XP_MULTIPLIER.get(), XP_BASE.get(), XP_PER_LEVEL.get(),
                BASE_MANA.get().floatValue(), MANA_PER_INTELLIGENCE.get().floatValue(),
                BASE_MANA_REGEN.get().floatValue(), MANA_REGEN_PER_INTELLIGENCE.get().floatValue(),
                MOB_LEVEL_SPREAD.get(), MOB_HEALTH_PER_LEVEL.get(), MOB_DAMAGE_PER_LEVEL.get(),
                ELITE_CHANCE.get(), ELITE_STAT_BONUS.get(), ELITE_XP_MULTIPLIER.get(), ELITE_EQUIPMENT_CHANCE.get(),
                CONTEST_LOSS.get());
    }
}
