package com.orijua.mitofus.core.config;

/**
 * Every tunable number of the game rules in one value. Rules take it as a parameter so they stay
 * pure and testable; the game passes {@link #current()} (the server config), tests pass {@link #DEFAULT}.
 */
public record Balance(
        int statPointsPerLevel,
        double killXpMultiplier,
        double killXpPerAttackDamage,
        double killXpPerArmor,
        double spawnerXpMultiplier,
        int xpBase,
        int xpPerLevel,
        float baseMana,
        float manaPerIntelligence,
        float baseManaRegen,
        float manaRegenPerIntelligence) {

    public static final Balance DEFAULT = new Balance(
            // 10 points per level , each worth half of what it was with 5: the same power per level.
            10, 1.0, 2.0, 1.0, 0.25, 50, 25,
            20.0f, 2.5f, 1.0f, 0.1f);

    /** Set only inside {@link #withOverride}; read by {@link #current()} before the config. */
    private static volatile Balance override;

    /** The active server config, or the defaults before a world is loaded (e.g. on the title screen). */
    public static Balance current() {
        if (override != null) {
            return override;
        }
        return Config.isLoaded() ? Config.balance() : DEFAULT;
    }

    /**
     * For game tests: {@link #current()} returns {@code balance} while {@code action} runs, then the config again.
     * Safe because a game test runs from start to end on the server thread, with no other test in between.
     */
    public static void withOverride(Balance balance, Runnable action) {
        Balance previous = override;
        override = balance;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }
}
