package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.core.config.BiomeLevelBalance;
import com.orijua.mitofus.core.config.MobBalance;
import com.orijua.mitofus.core.config.OutsideBalance;
import net.minecraft.util.RandomSource;

/**
 * Pure rules for mob levels: in Mitofus an ordinary hostile mob takes the level range of its biome's tier
 * ({@link BiomeLevelBalance}), whoever is near; outside, its level comes from the zone it spawns in ({@link OutsideBalance}).
 * Authored camps scale with the nearest player (± {@code levelSpread}). Each level adds a percentage of base health and damage.
 * Elites add a flat bonus on top.
 */
public final class MobLevelRules {
    private MobLevelRules() {
    }

    /**
     * The nearest-player roll that authored camps and encounters keep (camps, the Covadonga bandit, the Lord of the Bones'
     * skeletons).
     *
     * @param playerLevel level of the nearest player, or 0 if there is none (the mob is then level 1).
     */
    public static MobLevel roll(MobBalance balance, int playerLevel, RandomSource random) {
        int spread = balance.levelSpread();
        int level = Math.max(1, playerLevel + random.nextIntBetweenInclusive(-spread, spread));
        return new MobLevel(level, random.nextDouble() < balance.eliteChance());
    }

    /**
     * The level of an ordinary hostile mob that spawns in Mitofus in a biome of {@code tier}: a normal mob rolls inside the
     * tier's range; a random elite (none where the tier has no random elites) rolls from the tier minimum up to
     * {@link BiomeLevelBalance#eliteCeiling}. Nearby players play no part.
     */
    public static MobLevel rollInMitofus(MobBalance balance, BiomeLevelBalance levels, BiomeLevelBalance.Tier tier, RandomSource random) {
        boolean elite = tier.randomElites() && random.nextDouble() < balance.eliteChance();
        int max = elite ? levels.eliteCeiling(tier.levels().maxLevel()) : tier.levels().maxLevel();
        return new MobLevel(random.nextIntBetweenInclusive(tier.levels().minLevel(), max), elite);
    }

    /**
     * The level of a mob outside Mitofus: drawn from its {@code zone}, never more than
     * {@link OutsideBalance#starterCapAbovePlayer()} above the nearest player, and at least 1. Elites roll as in Mitofus.
     *
     * @param playerLevel level of the nearest player, or 0 if there is none (the zone alone decides).
     */
    public static MobLevel rollOutside(MobBalance balance, OutsideBalance outside, OutsideBalance.LevelRange zone, int playerLevel, RandomSource random) {
        int level = random.nextIntBetweenInclusive(zone.minLevel(), zone.maxLevel());
        if (playerLevel > 0) {
            level = Math.min(level, playerLevel + outside.starterCapAbovePlayer());
        }
        return new MobLevel(Math.max(1, level), random.nextDouble() < balance.eliteChance());
    }

    /** Extra max health as a fraction of the base (0.5 = +50%). */
    public static double healthBonus(MobBalance balance, MobLevel mob) {
        return (mob.level() - 1) * balance.healthPerLevel() + (mob.elite() ? balance.eliteStatBonus() : 0.0);
    }

    /** Extra attack damage as a fraction of the base. */
    public static double damageBonus(MobBalance balance, MobLevel mob) {
        return (mob.level() - 1) * balance.damagePerLevel() + (mob.elite() ? balance.eliteStatBonus() : 0.0);
    }
}
