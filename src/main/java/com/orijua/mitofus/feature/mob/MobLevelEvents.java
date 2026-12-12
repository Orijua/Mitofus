package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.core.config.MobBalance;
import com.orijua.mitofus.core.config.OutsideBalance;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.world.MitofusWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import com.orijua.mitofus.core.registry.ModAttachments;
import java.util.Optional;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

/**
 * Levels every hostile mob when it spawns: in Mitofus by the nearest player, elsewhere by the zone (distance from spawn,
 * the Nether, the End) capped a little above the nearest player. Bosses ({@link BossMob}) keep their fixed strength. */
public final class MobLevelEvents {
    /** How far to look for the player a new mob scales with. */
    private static final double PLAYER_RANGE = 128.0;

    private MobLevelEvents() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(MobLevelEvents::onMobSpawn);
        gameBus.addListener(MobLevelEvents::onJoinLevel);
    }

    private static void onMobSpawn(FinalizeSpawnEvent event) {
        Mob mob = event.getEntity();
        if (!(mob instanceof Enemy) || BossMob.is(mob) || MobLevelService.get(mob).isLeveled()) {
            return;
        }
        ServerLevel level = event.getLevel().getLevel();
        Player nearest = event.getLevel().getNearestPlayer(event.getX(), event.getY(), event.getZ(), PLAYER_RANGE, false);
        int playerLevel = nearest != null ? ProgressionService.get(nearest).level() : 0;
        MobBalance balance = MobBalance.current();
        MobLevel rolled;
        if (MitofusWorld.is(level)) {
            rolled = MobLevelRules.roll(balance, playerLevel, mob.getRandom());
        } else {
            OutsideBalance outside = OutsideBalance.current();
            rolled = MobLevelRules.rollOutside(balance, outside, zone(outside, level, event.getX(), event.getZ()), playerLevel, mob.getRandom());
        }
        MobLevelService.assign(mob, rolled, balance);
    }

    /**
     * A leveled hostile mob that joins the world with no element (saved before #403, or spawned by a path that skipped the
     * biome lookup) takes the element of where it stands now, so every hostile mob shows its type.
     */
    private static void onJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Mob mob) || !(mob instanceof Enemy) || BossMob.is(mob)) {
            return;
        }
        MobLevel level = MobLevelService.get(mob);
        if (level.isLeveled() && level.element().isEmpty()) {
            MobElements.forSpawn(mob).ifPresent(element -> mob.setData(ModAttachments.MOB_LEVEL, level.withElement(Optional.of(element))));
        }
    }

    /** The level range for a spot outside Mitofus: the Nether's, the End's, or the overworld band for its distance from spawn. */
    public static OutsideBalance.LevelRange zone(OutsideBalance outside, ServerLevel level, double x, double z) {
        if (level.dimension() == Level.NETHER) {
            return outside.nether();
        }
        if (level.dimension() == Level.END) {
            return outside.end();
        }
        BlockPos spawn = level.getSharedSpawnPos();
        return outside.overworldAt(Math.hypot(x - spawn.getX(), z - spawn.getZ()));
    }
}
