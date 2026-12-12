package com.orijua.mitofus.feature.region;

import com.orijua.mitofus.feature.world.MitofusWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * Where a region mob may appear (#403): only in the Mitofus dimension, in the dark like any monster. Which biomes and how
 * many come from the biome modifier; the vanilla biomes it names exist in other worlds too, so this check keeps the region
 * mobs inside Mitofus.
 */
public final class RegionSpawns {
    private RegionSpawns() {
    }

    public static boolean canSpawn(EntityType<? extends Mob> type, ServerLevelAccessor level, MobSpawnType spawnType, BlockPos pos, RandomSource random) {
        if (MobSpawnType.ignoresLightRequirements(spawnType) || spawnType == MobSpawnType.SPAWN_EGG || spawnType == MobSpawnType.COMMAND) {
            return true;
        }
        return MitofusWorld.is(level.getLevel()) && level.getDifficulty() != Difficulty.PEACEFUL
                && Monster.isDarkEnoughToSpawn(level, pos, random) && Mob.checkMobSpawnRules(type, level, spawnType, pos, random);
    }
}
