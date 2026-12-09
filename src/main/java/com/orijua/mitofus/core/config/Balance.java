package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;

/**
 * Every tunable number of the game rules in one value. Rules take it as a parameter so they stay
 * pure and testable; the game passes {@link #current()} (the data, see {@link BalanceData}), tests pass {@link #DEFAULT}.
 *
 * @param statPointsPerLevel        free stat points granted on each level up
 * @param killXpMultiplier          kill XP = (max health + attack damage * killXpPerAttackDamage + armor * killXpPerArmor) * killXpMultiplier;
 *                                  with the defaults a zombie (20 HP, 3 attack, 2 armor) gives 28
 * @param killXpPerAttackDamage     how much each point of the mob's attack damage adds to its kill XP
 * @param killXpPerArmor            how much each point of the mob's armor adds to its kill XP
 * @param spawnerXpMultiplier       kill XP multiplier for mobs that came from a spawner or trial spawner (anti-farming)
 * @param xpBase                    XP to the next level = xpBase + xpPerLevel * current level
 * @param xpPerLevel                see xpBase
 * @param baseMana                  max mana = baseMana + manaPerIntelligence * INT
 * @param manaPerIntelligence       see baseMana
 * @param baseManaRegen             mana per second = baseManaRegen + manaRegenPerIntelligence * INT
 * @param manaRegenPerIntelligence  see baseManaRegen
 * @param startingStatPoints        free stat points of a new character (level 1)
 * @param outsideXpMultiplier       kill and smithing XP multiplier outside the Mitofus dimension (Mitofus gives the full XP)
 * @param branchChangeCombatSeconds seconds after the last hit dealt or taken before the village chief changes a branch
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
        float manaRegenPerIntelligence,
        int startingStatPoints,
        double outsideXpMultiplier,
        int branchChangeCombatSeconds) {

    public static final Balance DEFAULT = new Balance(
            2, 1.0, 2.0, 1.0, 0.25, 50, 25,
            20.0f, 2.5f, 1.0f, 0.1f,
            2, 0.75, 3);

    public Balance {
        whole("statPointsPerLevel", statPointsPerLevel, 0, 100);
        between("killXpMultiplier", killXpMultiplier, 0, 100);
        between("killXpPerAttackDamage", killXpPerAttackDamage, 0, 100);
        between("killXpPerArmor", killXpPerArmor, 0, 100);
        between("spawnerXpMultiplier", spawnerXpMultiplier, 0, 1);
        whole("xpBase", xpBase, 1, 100_000);
        whole("xpPerLevel", xpPerLevel, 0, 100_000);
        between("baseMana", baseMana, 0, 10_000);
        between("manaPerIntelligence", manaPerIntelligence, 0, 1_000);
        between("baseManaRegen", baseManaRegen, 0, 1_000);
        between("manaRegenPerIntelligence", manaRegenPerIntelligence, 0, 100);
        whole("startingStatPoints", startingStatPoints, 0, 100);
        between("outsideXpMultiplier", outsideXpMultiplier, 0, 1);
        whole("branchChangeCombatSeconds", branchChangeCombatSeconds, 0, 60);
    }

    private static void whole(String name, int value, int min, int max) {
        if (value < min || value > max) {
            throw new IllegalArgumentException(name + " must be between " + min + " and " + max + ": " + value);
        }
    }

    private static void between(String name, double value, double min, double max) {
        if (!(value >= min && value <= max)) {
            throw new IllegalArgumentException(name + " must be between " + min + " and " + max + ": " + value);
        }
    }

    /**
     * A mana number checked as written, before it becomes a float: 10000.0001 would round to 10000 as a float and slip under
     * the limit, as the old config (which checked doubles) never let it.
     */
    private static Codec<Float> mana(double max) {
        return Codec.DOUBLE.comapFlatMap(value -> value >= 0 && value <= max
                        ? com.mojang.serialization.DataResult.success(value.floatValue())
                        : com.mojang.serialization.DataResult.error(() -> "must be between 0 and " + max + ": " + value),
                Float::doubleValue);
    }

    /** The shape of {@code data/mitofus/mitofus/progression/default.json}. */
    public static final Codec<Balance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            BalanceData.WHOLE.fieldOf("stat_points_per_level").forGetter(Balance::statPointsPerLevel),
            Codec.DOUBLE.fieldOf("kill_xp_multiplier").forGetter(Balance::killXpMultiplier),
            Codec.DOUBLE.fieldOf("kill_xp_per_attack_damage").forGetter(Balance::killXpPerAttackDamage),
            Codec.DOUBLE.fieldOf("kill_xp_per_armor").forGetter(Balance::killXpPerArmor),
            Codec.DOUBLE.fieldOf("spawner_xp_multiplier").forGetter(Balance::spawnerXpMultiplier),
            BalanceData.WHOLE.fieldOf("xp_base").forGetter(Balance::xpBase),
            BalanceData.WHOLE.fieldOf("xp_per_level").forGetter(Balance::xpPerLevel),
            mana(10_000).fieldOf("base_mana").forGetter(Balance::baseMana),
            mana(1_000).fieldOf("mana_per_intelligence").forGetter(Balance::manaPerIntelligence),
            mana(1_000).fieldOf("base_mana_regen").forGetter(Balance::baseManaRegen),
            mana(100).fieldOf("mana_regen_per_intelligence").forGetter(Balance::manaRegenPerIntelligence),
            BalanceData.WHOLE.fieldOf("starting_stat_points").forGetter(Balance::startingStatPoints),
            Codec.DOUBLE.fieldOf("outside_xp_multiplier").forGetter(Balance::outsideXpMultiplier),
            BalanceData.WHOLE.fieldOf("branch_change_combat_seconds").forGetter(Balance::branchChangeCombatSeconds)
    ).apply(instance, Balance::new)));

    /** Set only inside {@link #withOverride}; read by {@link #current()} before the data. */
    private static volatile Balance override;

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded (e.g. on the title screen). */
    public static Balance current() {
        if (override != null) {
            return override;
        }
        return BalanceData.current(ModDatapackRegistries.PROGRESSION, DEFAULT);
    }

    /**
     * For game tests: {@link #current()} returns {@code balance} while {@code action} runs, then the data again.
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
