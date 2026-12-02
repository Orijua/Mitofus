package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;

/**
 * The tunable numbers of mobs: their level and elites, the elite equipment drop, the level of the named NPCs and the
 * Bone Lord. Rules take it as a parameter so they stay pure; the game passes {@link #current()} (the data, see
 * {@link BalanceData}), tests pass {@link #DEFAULT}. The mod's own design.
 *
 * @param levelSpread                hostile mobs spawn at the nearest player's level, plus or minus up to this many levels
 * @param healthPerLevel             extra max health per level above 1, as a fraction of the base (0.08 = +8%)
 * @param damagePerLevel             extra attack damage per level above 1, as a fraction of the base
 * @param eliteChance                chance (0 to 1) for a hostile mob to be an elite
 * @param eliteStatBonus             extra health and damage of an elite, as a fraction (1.0 = +100%)
 * @param eliteXpMultiplier          what the kill XP of an elite is multiplied by
 * @param eliteEquipmentChance       chance (0 to 1) at level 1 for an elite killed by a player to drop a rated piece
 * @param eliteDropMinChance         the chance of that drop that very high levels tend to (0 to 1), see {@code EliteDropRules.chance}
 * @param eliteDropDecay             what the excess of the drop chance over that floor is multiplied by per level (0.5 to 1; 1 = no decay)
 * @param smithLevel                 the level of Smith, the village blacksmith (shown by Jade and the name tag)
 * @param chiefLevel                 the same for the village chief
 * @param velascoLevel               the same for Velasco
 * @param menciaLevel                the same for Mencia
 * @param boneLordMinions            skeletons the Bone Lord summons once
 * @param boneLordRegenPercent       percent of its max health the Bone Lord heals per second when left alone
 * @param boneLordOutOfCombatSeconds seconds without being hurt before the Bone Lord starts healing
 */
public record MobBalance(
        int levelSpread,
        double healthPerLevel,
        double damagePerLevel,
        double eliteChance,
        double eliteStatBonus,
        double eliteXpMultiplier,
        double eliteEquipmentChance,
        double eliteDropMinChance,
        double eliteDropDecay,
        int smithLevel,
        int chiefLevel,
        int velascoLevel,
        int menciaLevel,
        int boneLordMinions,
        double boneLordRegenPercent,
        double boneLordOutOfCombatSeconds) {

    public static final int MAX_LEVEL_SPREAD = 100;
    public static final double MAX_SECONDS = 600.0;
    public static final int MAX_MINIONS = 8;
    public static final int MAX_NPC_LEVEL = 10_000;

    public static final MobBalance DEFAULT = new MobBalance(2, 0.08, 0.05, 0.05, 0.5, 3.0, 0.25, 0.00005, 0.92,
            15, 30, 25, 50, 2, 2.0, 10.0);

    public MobBalance {
        check("levelSpread", levelSpread, 0, MAX_LEVEL_SPREAD);
        check("healthPerLevel", healthPerLevel, 0.0, 10.0);
        check("damagePerLevel", damagePerLevel, 0.0, 10.0);
        check("eliteChance", eliteChance, 0.0, 1.0);
        check("eliteStatBonus", eliteStatBonus, 0.0, 100.0);
        check("eliteXpMultiplier", eliteXpMultiplier, 1.0, 100.0);
        check("eliteEquipmentChance", eliteEquipmentChance, 0.0, 1.0);
        check("eliteDropMinChance", eliteDropMinChance, 0.0, 1.0);
        check("eliteDropDecay", eliteDropDecay, 0.5, 1.0);
        check("smithLevel", smithLevel, 1, MAX_NPC_LEVEL);
        check("chiefLevel", chiefLevel, 1, MAX_NPC_LEVEL);
        check("velascoLevel", velascoLevel, 1, MAX_NPC_LEVEL);
        check("menciaLevel", menciaLevel, 1, MAX_NPC_LEVEL);
        check("boneLordMinions", boneLordMinions, 0, MAX_MINIONS);
        check("boneLordRegenPercent", boneLordRegenPercent, 0.0, 100.0);
        check("boneLordOutOfCombatSeconds", boneLordOutOfCombatSeconds, 0.0, MAX_SECONDS);
    }

    private static void check(String name, double value, double min, double max) {
        // NaN fails both comparisons, so it is rejected too.
        if (!(value >= min && value <= max)) {
            throw new IllegalArgumentException(name + " must be between " + min + " and " + max + ": " + value);
        }
    }

    /** A copy with a different elite drop chance, floor and decay, e.g. 1.0, 1.0 and 1.0 so a test always gets the drop. */
    public MobBalance withEliteDrop(double chance, double minChance, double decay) {
        return new MobBalance(levelSpread, healthPerLevel, damagePerLevel, eliteChance, eliteStatBonus, eliteXpMultiplier,
                chance, minChance, decay, smithLevel, chiefLevel, velascoLevel, menciaLevel,
                boneLordMinions, boneLordRegenPercent, boneLordOutOfCombatSeconds);
    }

    /** Seconds to whole ticks (20 per second). */
    public int boneLordOutOfCombatTicks() {
        return (int) Math.round(boneLordOutOfCombatSeconds * 20.0);
    }

    /** The shape of {@code data/mitofus/mitofus/mob/default.json}. */
    public static final Codec<MobBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            BalanceData.WHOLE.fieldOf("level_spread").forGetter(MobBalance::levelSpread),
            Codec.DOUBLE.fieldOf("health_per_level").forGetter(MobBalance::healthPerLevel),
            Codec.DOUBLE.fieldOf("damage_per_level").forGetter(MobBalance::damagePerLevel),
            Codec.DOUBLE.fieldOf("elite_chance").forGetter(MobBalance::eliteChance),
            Codec.DOUBLE.fieldOf("elite_stat_bonus").forGetter(MobBalance::eliteStatBonus),
            Codec.DOUBLE.fieldOf("elite_xp_multiplier").forGetter(MobBalance::eliteXpMultiplier),
            Codec.DOUBLE.fieldOf("elite_equipment_chance").forGetter(MobBalance::eliteEquipmentChance),
            Codec.DOUBLE.fieldOf("elite_drop_min_chance").forGetter(MobBalance::eliteDropMinChance),
            Codec.DOUBLE.fieldOf("elite_drop_decay").forGetter(MobBalance::eliteDropDecay),
            BalanceData.WHOLE.fieldOf("smith_level").forGetter(MobBalance::smithLevel),
            BalanceData.WHOLE.fieldOf("chief_level").forGetter(MobBalance::chiefLevel),
            BalanceData.WHOLE.fieldOf("velasco_level").forGetter(MobBalance::velascoLevel),
            BalanceData.WHOLE.fieldOf("mencia_level").forGetter(MobBalance::menciaLevel),
            BalanceData.WHOLE.fieldOf("bone_lord_minions").forGetter(MobBalance::boneLordMinions),
            Codec.DOUBLE.fieldOf("bone_lord_regen_percent").forGetter(MobBalance::boneLordRegenPercent),
            Codec.DOUBLE.fieldOf("bone_lord_out_of_combat_seconds").forGetter(MobBalance::boneLordOutOfCombatSeconds)
    ).apply(instance, MobBalance::new)));

    /** Set only inside {@link #withOverride}; read by {@link #current()} before the data. */
    private static volatile MobBalance override;

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static MobBalance current() {
        if (override != null) {
            return override;
        }
        return BalanceData.current(ModDatapackRegistries.MOB, DEFAULT);
    }

    /** For game tests: {@link #current()} returns {@code balance} while {@code action} runs, then the data again. */
    public static void withOverride(MobBalance balance, Runnable action) {
        MobBalance previous = override;
        override = balance;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }
}
