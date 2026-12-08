package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.core.config.MobBalance;
import com.orijua.mitofus.core.config.OutsideBalance;
import net.minecraft.util.RandomSource;

/**
 * Pure rules for mob levels: in Mitofus mobs scale with the nearest player (± {@code levelSpread}); outside, their level
 * comes from the zone they spawn in ({@link OutsideBalance}). Each level adds a percentage of base health and damage. Elites add a flat bonus on top.
 */
public final class MobLevelRules {
    private MobLevelRules() {
    }

    /** @param playerLevel level of the nearest player, or 0 if there is none (the mob is then level 1). */
    public static MobLevel roll(MobBalance balance, int playerLevel, RandomSource random) {
        int spread = balance.levelSpread();
        int level = Math.max(1, playerLevel + random.nextIntBetweenInclusive(-spread, spread));
        return new MobLevel(level, random.nextDouble() < balance.eliteChance());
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
