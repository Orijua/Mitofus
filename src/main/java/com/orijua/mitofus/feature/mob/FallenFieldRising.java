package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.BossBalance;
import com.orijua.mitofus.core.config.MobBalance;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.feature.progression.ProgressionEvents;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.quest.goal.GoalTracker;
import com.orijua.mitofus.feature.world.FallenField;
import com.orijua.mitofus.feature.world.MitofusWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The Lord of the Bones rising on the Field of the Fallen ({@link FallenField}, #392 of the design repository): at night,
 * when a player comes near the cracked stone, the ground shakes and, after a short warning, it rises with a level above the
 * player's. One at a time per stone; after its defeat the stone rests a day. Left alone and healed, it sinks back. The
 * numbers are the {@code rising} part of {@code boss/bone_lord.json}. The stone's state is kept on its marker entity.
 */
public final class FallenFieldRising {
    /** Entity tag of a Lord of the Bones that rose from a stone (and may sink back into it). */
    public static final String RISEN_TAG = Mitofus.MODID + ".risen";
    /** Reached by every player credited with a Lord of the Bones kill; it solves the field's rumour. */
    public static final ResourceLocation DEFEATED = Mitofus.id("bone_lord_defeated");
    static final String REST_UNTIL = "mitofus_rest_until";
    static final String RISING_AT = "mitofus_rising_at";
    static final String BOSS = "mitofus_boss";
    private static final String STONE = "mitofus_stone";
    /** Players this close to the stone hear the warning. */
    private static final double HEAR_RANGE = 32.0;
    /** A risen boss with no player this close may sink back. */
    private static final double SINK_RANGE = 32.0;
    private static final int CHECK_TICKS = 20;

    private FallenFieldRising() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(FallenFieldRising::onLevelTick);
        gameBus.addListener(FallenFieldRising::onDeath);
    }

    /** Night is from dusk (13000) to dawn (23000) of the day cycle. */
    public static boolean isNight(long dayTime) {
        long time = Math.floorMod(dayTime, 24_000L);
        return time >= 13_000L && time < 23_000L;
    }

    private static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && MitofusWorld.is(level) && level.getGameTime() % CHECK_TICKS == 0) {
            tick(level, level.players(), isNight(level.getDayTime()));
        }
    }

    /** One check of every stone near {@code players} (the level's, or a test's), with {@code night} as the time of day. */
    public static void tick(ServerLevel level, List<? extends Player> players, boolean night) {
        BossBalance.Rising rising = BossBalance.boneLord().rising();
        Set<Marker> stones = new LinkedHashSet<>();
        for (Player player : players) {
            if (player.isAlive() && !player.isSpectator() && player.level() == level) {
                stones.addAll(stonesNear(level, player.position().x, player.position().y, player.position().z, rising.radius()));
            }
        }
        for (Marker stone : stones) {
            tickStone(level, stone, players, rising, night);
        }
    }

    /** The field stones within {@code radius} blocks of a spot. */
    public static List<Marker> stonesNear(ServerLevel level, double x, double y, double z, double radius) {
        AABB box = new AABB(x - radius, y - radius, z - radius, x + radius, y + radius, z + radius);
        return level.getEntitiesOfClass(Marker.class, box, marker -> marker.getTags().contains(FallenField.STONE_TAG)
                && marker.distanceToSqr(x, y, z) <= radius * radius);
    }

    private static void tickStone(ServerLevel level, Marker stone, List<? extends Player> players, BossBalance.Rising rising,
                                  boolean night) {
        CompoundTag data = stone.getPersistentData();
        long now = level.getGameTime();
        if (data.contains(RISING_AT)) {
            if (now >= data.getLong(RISING_AT)) {
                data.remove(RISING_AT);
                rise(level, stone, players, rising);
            }
            return;
        }
        if (bossOf(level, stone).isPresent() || !night || now < data.getLong(REST_UNTIL)) {
            return;
        }
        data.putLong(RISING_AT, now + rising.warningSeconds() * 20L);
        level.playSound(null, stone.blockPosition(), SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 2.0f, 0.6f);
        level.sendParticles(ParticleTypes.SOUL, stone.getX(), stone.getY() + 0.2, stone.getZ(), 30, 1.5, 0.2, 1.5, 0.02);
        for (Player player : players) {
            if (player.level() == level && player.distanceToSqr(stone) <= HEAR_RANGE * HEAR_RANGE) {
                player.displayClientMessage(Component.translatable("message.mitofus.fallen_field_tremble"), true);
            }
        }
    }

    /** The Lord of the Bones that rose from {@code stone}, if it is alive and loaded. */
    public static Optional<BoneLord> bossOf(ServerLevel level, Marker stone) {
        CompoundTag data = stone.getPersistentData();
        if (!data.hasUUID(BOSS)) {
            return Optional.empty();
        }
        return level.getEntity(data.getUUID(BOSS)) instanceof BoneLord boss && boss.isAlive() ? Optional.of(boss) : Optional.empty();
    }

    private static void rise(ServerLevel level, Marker stone, List<? extends Player> players, BossBalance.Rising rising) {
        BoneLord boss = ModEntities.BONE_LORD.get().create(level);
        if (boss == null) {
            return;
        }
        BlockPos pos = stone.blockPosition();
        boss.moveTo(stone.getX(), stone.getY(), stone.getZ(), level.random.nextFloat() * 360.0f, 0.0f);
        EventHooks.finalizeMobSpawn(boss, level, level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null);
        Player nearest = nearest(level, stone, players);
        int playerLevel = nearest != null ? ProgressionService.get(nearest).level() : 0;
        MobLevelService.assign(boss, new MobLevel(rising.level(playerLevel), false), MobBalance.current());
        boss.addTag(RISEN_TAG);
        boss.getPersistentData().putUUID(STONE, stone.getUUID());
        if (!level.addFreshEntity(boss)) {
            return;
        }
        stone.getPersistentData().putUUID(BOSS, boss.getUUID());
        level.playSound(null, pos, SoundEvents.WITHER_SKELETON_AMBIENT, SoundSource.HOSTILE, 2.0f, 0.5f);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, stone.getX(), stone.getY() + 1.0, stone.getZ(), 40, 0.6, 1.0, 0.6, 0.03);
        for (Player player : players) {
            if (player.level() == level && player.distanceToSqr(stone) <= HEAR_RANGE * HEAR_RANGE) {
                player.displayClientMessage(Component.translatable("message.mitofus.fallen_field_rises", boss.getDisplayName()), true);
            }
        }
    }

    private static @Nullable Player nearest(ServerLevel level, Marker stone, List<? extends Player> players) {
        Player best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Player player : players) {
            double distance = player.distanceToSqr(stone);
            if (player.level() == level && player.isAlive() && distance < bestDistance) {
                best = player;
                bestDistance = distance;
            }
        }
        return best;
    }

    /**
     * Called by a risen boss once a second: fully healed, unhurt for the sink time and with no player near, it sinks back
     * into its stone, which can raise it again at once (only a defeat makes the stone rest). Returns whether it sank.
     */
    public static boolean sinkIfLeft(BoneLord boss, int ticksSinceHurt) {
        if (!boss.getTags().contains(RISEN_TAG) || boss.getHealth() < boss.getMaxHealth()
                || ticksSinceHurt < BossBalance.boneLord().rising().sinkSeconds() * 20
                || boss.level().getNearestPlayer(boss, SINK_RANGE) != null) {
            return false;
        }
        ServerLevel level = (ServerLevel) boss.level();
        level.sendParticles(ParticleTypes.SOUL, boss.getX(), boss.getY() + 1.0, boss.getZ(), 30, 0.5, 1.0, 0.5, 0.02);
        for (Entity minion : new ArrayList<Entity>(boss.raisedGuards())) {
            minion.discard();
        }
        boss.discard();
        return true;
    }

    private static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof BoneLord boss) || !(boss.level() instanceof ServerLevel level)) {
            return;
        }
        ServerPlayer killer = ProgressionEvents.creditedKiller(boss, event.getSource());
        if (killer != null) {
            GoalTracker.milestone(killer, DEFEATED);
        }
        defeated(level, boss);
    }

    /** A risen boss fell: its stone rests (for tests too, which kill it with /kill). */
    public static void defeated(ServerLevel level, BoneLord boss) {
        CompoundTag bossData = boss.getPersistentData();
        if (!bossData.hasUUID(STONE) || !(level.getEntity(bossData.getUUID(STONE)) instanceof Marker stone)) {
            return;
        }
        CompoundTag data = stone.getPersistentData();
        data.remove(BOSS);
        data.putLong(REST_UNTIL, level.getGameTime() + BossBalance.boneLord().rising().restSeconds() * 20L);
    }
}
