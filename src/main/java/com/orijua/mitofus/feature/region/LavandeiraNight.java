package com.orijua.mitofus.feature.region;

import com.orijua.mitofus.core.config.RegionMobBalance;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.feature.mob.BossRising;
import com.orijua.mitofus.feature.world.MitofusWorld;
import com.orijua.mitofus.feature.world.WashingPlace;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.List;

/**
 * Brings the lavandeira to her washing place ({@link WashingPlace}): once a night, when a player comes near. The marker at
 * the basin keeps the number of the last night she came, so a restart or a reload never brings a second one.
 */
public final class LavandeiraNight {
    private static final String LAST_NIGHT = "mitofus_last_night";
    private static final int CHECK_TICKS = 20;

    private LavandeiraNight() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(LavandeiraNight::onLevelTick);
    }

    private static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !MitofusWorld.is(level)) {
            return;
        }
        boolean night = BossRising.isNight(level.getDayTime());
        MitofusNights nights = MitofusNights.of(level);
        nights.observe(night);
        if (night && level.getGameTime() % CHECK_TICKS == 0) {
            tick(level, level.players(), nights.count());
        }
    }

    /** One check, at night, of the washing places near {@code players} (the level's, or a test's); {@code night} is its number. */
    public static void tick(ServerLevel level, List<? extends Player> players, int night) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            return;
        }
        double radius = RegionMobBalance.current().lavandeira().appearRadius();
        for (Player player : players) {
            if (player.isAlive() && !player.isSpectator() && !player.isCreative() && player.level() == level) {
                level.getEntitiesOfClass(Marker.class, AABB.ofSize(player.position(), 2 * radius, 2 * radius, 2 * radius),
                                marker -> marker.getTags().contains(WashingPlace.BASIN_TAG) && marker.distanceToSqr(player) <= radius * radius)
                        .forEach(marker -> appear(level, marker, night));
            }
        }
    }

    private static void appear(ServerLevel level, Marker marker, int night) {
        CompoundTag data = marker.getPersistentData();
        if (data.contains(LAST_NIGHT) && data.getInt(LAST_NIGHT) == night) {
            return;
        }
        Lavandeira washer = ModEntities.LAVANDEIRA.get().create(level);
        if (washer == null) {
            return;
        }
        washer.moveTo(marker.getX(), marker.getY(), marker.getZ(), marker.getYRot(), 0.0f);
        washer.bindTo(night, marker.getYRot());
        EventHooks.finalizeMobSpawn(washer, level, level.getCurrentDifficultyAt(marker.blockPosition()), MobSpawnType.EVENT, null);
        if (level.addFreshEntity(washer)) {
            data.putInt(LAST_NIGHT, night);
            level.sendParticles(ParticleTypes.CLOUD, marker.getX(), marker.getY() + 0.9, marker.getZ(), 15, 0.3, 0.6, 0.3, 0.01);
        }
    }
}
