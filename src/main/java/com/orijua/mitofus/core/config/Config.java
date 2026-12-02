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
        BUILDER.pop().push("skills");
    }

    private static final ModConfigSpec.IntValue SKILL_GLOBAL_COOLDOWN_TICKS = BUILDER
            .comment("Ticks after casting an active skill before any other one can be cast (20 = 1 second). 0 = no pause. Passives and the cooldown of each skill are not affected.")
            .defineInRange("globalCooldownTicks", SkillBalance.DEFAULT_TICKS, 0, SkillBalance.MAX_TICKS);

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

    private static final Cached<PassiveXpBalance> PASSIVE_XP_BALANCE_CACHE = cache(Config::buildPassiveXpBalance);
    private static final Cached<SkillBalance> SKILL_BALANCE_CACHE = cache(() -> new SkillBalance(SKILL_GLOBAL_COOLDOWN_TICKS.get()));
    private static final Cached<Balance> BALANCE_CACHE = cache(Config::buildBalance);


    static PassiveXpBalance passiveXpBalance() {
        return PASSIVE_XP_BALANCE_CACHE.get();
    }

    static SkillBalance skillBalance() {
        return SKILL_BALANCE_CACHE.get();
    }

    static Balance balance() {
        return BALANCE_CACHE.get();
    }

    static boolean isLoaded() {
        return SPEC.isLoaded();
    }

    private static PassiveXpBalance buildPassiveXpBalance() {
        return new PassiveXpBalance(PASSIVE_FULL_XP_UNTIL_LEVEL.get(), PASSIVE_ONE_XP_FROM_LEVEL.get());
    }

    private static Balance buildBalance() {
        return new Balance(
                STAT_POINTS_PER_LEVEL.get(), KILL_XP_MULTIPLIER.get(), KILL_XP_PER_ATTACK_DAMAGE.get(), KILL_XP_PER_ARMOR.get(),
                SPAWNER_XP_MULTIPLIER.get(), XP_BASE.get(), XP_PER_LEVEL.get(),
                BASE_MANA.get().floatValue(), MANA_PER_INTELLIGENCE.get().floatValue(),
                BASE_MANA_REGEN.get().floatValue(), MANA_REGEN_PER_INTELLIGENCE.get().floatValue());
    }
}
