package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.BossBalance;
import com.orijua.mitofus.core.config.MobBalance;
import com.orijua.mitofus.feature.progression.ProgressionEvents;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.quest.goal.GoalTracker;
import com.orijua.mitofus.feature.world.MitofusWorld;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;

/**
 * How a region boss rises at its fixed place in the world, shared by every boss that has one (#403): when a player comes near
 * its stone (at night only, or at any time), the ground shakes and, after a short warning, the boss rises with a level above
 * the player's. One at a time per stone; after its defeat the stone rests; left alone and healed, the boss sinks back. The
 * numbers are the {@code rising} part of the boss's JSON. A stone is a marker entity with the site's tag, and keeps its state
 * in its persistent data.
 */
public final class BossRising {
    /** Entity tag of a boss that rose from a stone (and may sink back into it). */
    public static final String RISEN_TAG = Mitofus.MODID + ".risen";
    static final String REST_UNTIL = "mitofus_rest_until";
    static final String RISING_AT = "mitofus_rising_at";
    static final String BOSS = "mitofus_boss";
    private static final String STONE = "mitofus_stone";
    /** Players this close to the stone hear the warning. */
    private static final double HEAR_RANGE = 32.0;
    /** A risen boss with no player this close may sink back. */
    private static final double SINK_RANGE = 32.0;
    private static final int CHECK_TICKS = 20;

    /**
     * One boss's place: the tag of its stone marker, the boss's type and rising numbers, whether it rises only at night, the
     * messages of the warning and the rising (both take the boss's name as their argument), the milestone a kill gives, and
     * its sounds and particles. With a {@code sleepRange} above 0 the boss is a {@link Sleeper}: it lies asleep at its stone
     * when a player is that close, and rising is waking up.
     */
    public record Site(String stoneTag, Supplier<? extends EntityType<? extends Mob>> type, Supplier<BossBalance.Rising> rising,
                       boolean nightOnly, String trembleKey, String risesKey, ResourceLocation milestone,
                       SoundEvent warningSound, SoundEvent risingSound, ParticleOptions warningParticle, ParticleOptions risingParticle,
                       double sleepRange) {
        /** A boss that comes out of its stone when it rises. */
        public Site(String stoneTag, Supplier<? extends EntityType<? extends Mob>> type, Supplier<BossBalance.Rising> rising,
                    boolean nightOnly, String trembleKey, String risesKey, ResourceLocation milestone, SoundEvent warningSound,
                    SoundEvent risingSound, ParticleOptions warningParticle, ParticleOptions risingParticle) {
            this(stoneTag, type, rising, nightOnly, trembleKey, risesKey, milestone, warningSound, risingSound, warningParticle, risingParticle, 0.0);
        }
    }

    /** A boss that stays at its stone, asleep until somebody comes near and again once it is left alone. */
    public interface Sleeper {
        /** It has just been made for {@code stone}: it lies down there, asleep. */
        void layDown(Marker stone);

        boolean isAsleep();

        /** The warning before it wakes. */
        void stir();

        void wakeUp();
    }

    private static final List<Site> SITES = new CopyOnWriteArrayList<>();

    private BossRising() {
    }

    /** Listens for the players near the stones of {@code sites}, and for the deaths of their bosses. */
    public static void register(IEventBus gameBus, Site... sites) {
        SITES.addAll(List.of(sites));
        gameBus.addListener(BossRising::onLevelTick);
        gameBus.addListener(BossRising::onDeath);
    }

    /** Night is from dusk (13000) to dawn (23000) of the day cycle. */
    public static boolean isNight(long dayTime) {
        long time = Math.floorMod(dayTime, 24_000L);
        return time >= 13_000L && time < 23_000L;
    }

    private static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && MitofusWorld.is(level) && level.getGameTime() % CHECK_TICKS == 0) {
            boolean night = isNight(level.getDayTime());
            for (Site site : SITES) {
                tick(site, level, level.players(), night);
            }
        }
    }

    /** One check of every stone of {@code site} near {@code players} (the level's, or a test's), with {@code night} as the time. */
    public static void tick(Site site, ServerLevel level, List<? extends Player> players, boolean night) {
        BossBalance.Rising rising = site.rising().get();
        Set<Marker> stones = new LinkedHashSet<>();
        for (Player player : players) {
            if (player.isAlive() && !player.isSpectator() && player.level() == level) {
                stones.addAll(stonesNear(site, level, player.position().x, player.position().y, player.position().z,
                        Math.max(rising.radius(), site.sleepRange())));
            }
        }
        for (Marker stone : stones) {
            if (site.sleepRange() > 0) {
                tickSleeper(site, level, stone, players, rising, night);
                continue;
            }
            tickStone(site, level, stone, players, rising, night);
        }
    }

    /** The stones of {@code site} within {@code radius} blocks of a spot. */
    public static List<Marker> stonesNear(Site site, ServerLevel level, double x, double y, double z, double radius) {
        AABB box = new AABB(x - radius, y - radius, z - radius, x + radius, y + radius, z + radius);
        return level.getEntitiesOfClass(Marker.class, box, marker -> marker.getTags().contains(site.stoneTag())
                && marker.distanceToSqr(x, y, z) <= radius * radius);
    }

    private static void tickStone(Site site, ServerLevel level, Marker stone, List<? extends Player> players, BossBalance.Rising rising,
                                  boolean night) {
        CompoundTag data = stone.getPersistentData();
        long now = level.getGameTime();
        if (data.contains(RISING_AT)) {
            if (now >= data.getLong(RISING_AT)) {
                data.remove(RISING_AT);
                rise(site, level, stone, players, rising);
            }
            return;
        }
        if (bossOf(level, stone).isPresent() || (site.nightOnly() && !night) || now < data.getLong(REST_UNTIL)) {
            return;
        }
        warn(site, level, stone, players, rising);
    }

    /** As {@link #tickStone}, for a boss that is there asleep: it is laid down first, and rising only wakes it. */
    private static void tickSleeper(Site site, ServerLevel level, Marker stone, List<? extends Player> players, BossBalance.Rising rising,
                                    boolean night) {
        CompoundTag data = stone.getPersistentData();
        long now = level.getGameTime();
        Mob boss = bossOf(level, stone).orElse(null);
        if (boss == null) {
            data.remove(RISING_AT);
            if (now >= data.getLong(REST_UNTIL) && level.getDifficulty() != Difficulty.PEACEFUL && entitiesLoadedAround(level, stone)) {
                boss = place(site, level, stone);
                if (boss instanceof Sleeper sleeper) {
                    sleeper.layDown(stone);
                }
            }
            return;
        }
        if (!(boss instanceof Sleeper sleeper) || !sleeper.isAsleep()) {
            data.remove(RISING_AT);
            return;
        }
        if (data.contains(RISING_AT)) {
            if (now >= data.getLong(RISING_AT)) {
                data.remove(RISING_AT);
                level(boss, level, stone, players, rising);
                sleeper.wakeUp();
                announceRise(site, level, stone, players, boss);
            }
            return;
        }
        boolean near = players.stream().anyMatch(player -> player.isAlive() && !player.isSpectator() && player.level() == level
                && player.distanceToSqr(stone) <= rising.radius() * rising.radius());
        if (!near || (site.nightOnly() && !night)) {
            return;
        }
        sleeper.stir();
        warn(site, level, stone, players, rising);
    }

    /** Whether a boss saved near {@code stone} would be loaded by now, so a second one is never made while the first is on its way. */
    private static boolean entitiesLoadedAround(ServerLevel level, Marker stone) {
        ChunkPos middle = stone.chunkPosition();
        return ChunkPos.rangeClosed(middle, 1).allMatch(chunk -> level.areEntitiesLoaded(chunk.toLong()));
    }

    private static void warn(Site site, ServerLevel level, Marker stone, List<? extends Player> players, BossBalance.Rising rising) {
        CompoundTag data = stone.getPersistentData();
        long now = level.getGameTime();
        data.putLong(RISING_AT, now + rising.warningSeconds() * 20L);
        level.playSound(null, stone.blockPosition(), site.warningSound(), SoundSource.HOSTILE, 2.0f, 0.6f);
        level.sendParticles(site.warningParticle(), stone.getX(), stone.getY() + 0.2, stone.getZ(), 30, 1.5, 0.2, 1.5, 0.02);
        tell(level, stone, players, Component.translatable(site.trembleKey()));
    }

    /** The boss that rose from {@code stone}, if it is alive and loaded. */
    public static Optional<Mob> bossOf(ServerLevel level, Marker stone) {
        CompoundTag data = stone.getPersistentData();
        if (!data.hasUUID(BOSS)) {
            return Optional.empty();
        }
        return level.getEntity(data.getUUID(BOSS)) instanceof Mob boss && boss.isAlive() ? Optional.of(boss) : Optional.empty();
    }

    private static void rise(Site site, ServerLevel level, Marker stone, List<? extends Player> players, BossBalance.Rising rising) {
        Mob boss = place(site, level, stone);
        if (boss != null) {
            level(boss, level, stone, players, rising);
            announceRise(site, level, stone, players, boss);
        }
    }

    /** Makes the boss of {@code stone} at its place; null if the world does not take it. */
    private static @Nullable Mob place(Site site, ServerLevel level, Marker stone) {
        Mob boss = site.type().get().create(level);
        if (boss == null) {
            return null;
        }
        boss.moveTo(stone.getX(), stone.getY(), stone.getZ(), level.random.nextFloat() * 360.0f, 0.0f);
        EventHooks.finalizeMobSpawn(boss, level, level.getCurrentDifficultyAt(stone.blockPosition()), MobSpawnType.EVENT, null);
        boss.addTag(RISEN_TAG);
        boss.getPersistentData().putUUID(STONE, stone.getUUID());
        if (!level.addFreshEntity(boss)) {
            return null;
        }
        stone.getPersistentData().putUUID(BOSS, boss.getUUID());
        return boss;
    }

    private static void level(Mob boss, ServerLevel level, Marker stone, List<? extends Player> players, BossBalance.Rising rising) {
        Player nearest = nearest(level, stone, players);
        int playerLevel = nearest != null ? ProgressionService.get(nearest).level() : 0;
        MobLevelService.assign(boss, new MobLevel(rising.level(playerLevel), false), MobBalance.current());
    }

    private static void announceRise(Site site, ServerLevel level, Marker stone, List<? extends Player> players, Mob boss) {
        level.playSound(null, stone.blockPosition(), site.risingSound(), SoundSource.HOSTILE, 2.0f, 0.5f);
        level.sendParticles(site.risingParticle(), stone.getX(), stone.getY() + 1.0, stone.getZ(), 40, 0.6, 1.0, 0.6, 0.03);
        tell(level, stone, players, Component.translatable(site.risesKey(), boss.getDisplayName()));
    }

    private static void tell(ServerLevel level, Marker stone, List<? extends Player> players, Component message) {
        for (Player player : players) {
            if (player.level() == level && player.distanceToSqr(stone) <= HEAR_RANGE * HEAR_RANGE) {
                player.displayClientMessage(message, true);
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
     * into its stone, which can raise it again at once (only a defeat makes the stone rest); {@code beforeSinking} clears
     * what the boss called. Returns whether it sank.
     */
    public static boolean sinkIfLeft(Site site, Mob boss, int ticksSinceHurt, ParticleOptions particle, Runnable beforeSinking) {
        if (!isLeft(site, boss, ticksSinceHurt)) {
            return false;
        }
        ServerLevel level = (ServerLevel) boss.level();
        level.sendParticles(particle, boss.getX(), boss.getY() + 1.0, boss.getZ(), 30, 0.5, 1.0, 0.5, 0.02);
        beforeSinking.run();
        boss.discard();
        return true;
    }

    /** Whether a risen boss is whole, unhurt for the sink time and with no player near. */
    static boolean isLeft(Site site, Mob boss, int ticksSinceHurt) {
        return boss.getTags().contains(RISEN_TAG) && boss.getHealth() >= boss.getMaxHealth()
                && ticksSinceHurt >= site.rising().get().sinkSeconds() * 20
                && boss.level().getNearestPlayer(boss, SINK_RANGE) == null;
    }

    private static void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof Mob boss) || !(boss.level() instanceof ServerLevel level)) {
            return;
        }
        for (Site site : SITES) {
            if (boss.getType() == site.type().get()) {
                ServerPlayer killer = ProgressionEvents.creditedKiller(boss, event.getSource());
                if (killer != null) {
                    GoalTracker.milestone(killer, site.milestone());
                }
                defeated(site, level, boss);
                return;
            }
        }
    }

    /** A risen boss fell: its stone rests (for tests too, which kill it with /kill). */
    public static void defeated(Site site, ServerLevel level, Mob boss) {
        CompoundTag bossData = boss.getPersistentData();
        if (!bossData.hasUUID(STONE) || !(level.getEntity(bossData.getUUID(STONE)) instanceof Marker stone)) {
            return;
        }
        CompoundTag data = stone.getPersistentData();
        data.remove(BOSS);
        data.putLong(REST_UNTIL, level.getGameTime() + site.rising().get().restSeconds() * 20L);
    }
}
