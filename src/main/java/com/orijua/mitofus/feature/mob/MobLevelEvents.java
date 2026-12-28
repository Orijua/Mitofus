package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.core.config.BiomeLevelBalance;
import com.orijua.mitofus.core.config.MobBalance;
import com.orijua.mitofus.core.config.OutsideBalance;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.world.MitofusWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import com.orijua.mitofus.core.registry.ModAttachments;
import java.util.Optional;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

/**
 * Levels every hostile mob when it spawns: in Mitofus by the tier of its biome ({@link BiomeLevelBalance}, whoever is near),
 * elsewhere by the zone (distance from spawn, the Nether, the End) capped a little above the nearest player. Bosses
 * ({@link BossMob}), mobs that already have a level and camp creatures ({@link CampMobs}) keep their own rules.
 */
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
        if (!(mob instanceof Enemy) || BossMob.is(mob) || MobLevelService.get(mob).isLeveled() || mob.getTags().contains(CampMobs.CAMP)) {
            return;
        }
        ServerLevel level = event.getLevel().getLevel();
        MobBalance balance = MobBalance.current();
        MobLevel rolled;
        if (MitofusWorld.is(level)) {
            rolled = rollInMitofus(level, BlockPos.containing(event.getX(), event.getY(), event.getZ()), mob.getRandom());
        } else {
            Player nearest = event.getLevel().getNearestPlayer(event.getX(), event.getY(), event.getZ(), PLAYER_RANGE, false);
            int playerLevel = nearest != null ? ProgressionService.get(nearest).level() : 0;
            OutsideBalance outside = OutsideBalance.current();
            rolled = MobLevelRules.rollOutside(balance, outside, zone(outside, level, event.getX(), event.getZ()), playerLevel, mob.getRandom());
        }
        MobLevelService.assign(mob, rolled, balance);
    }

    /** The level of a fresh ordinary hostile mob at {@code pos} in Mitofus, from the tier of the biome there. */
    public static MobLevel rollInMitofus(ServerLevel level, BlockPos pos, RandomSource random) {
        return MobLevelRules.rollInMitofus(MobBalance.current(), BiomeLevelBalance.current(), tierAt(level, pos), random);
    }

    /** The tier of the biome at {@code pos}, as Mitofus counts it. */
    public static BiomeLevelBalance.Tier tierAt(ServerLevel level, BlockPos pos) {
        Holder<Biome> biome = level.getBiome(pos);
        return BiomeLevelBalance.current().tier(biome.unwrapKey().map(ResourceKey::location),
                tag -> biome.is(TagKey.create(Registries.BIOME, tag)));
    }

    /**
     * Levels {@code mob} from the nearest player once (a level it already has is kept): the rule of authored camps and
     * encounters, which the biome table leaves as they were.
     */
    public static void levelByNearestPlayer(Mob mob) {
        levelByNearestPlayer(mob, true);
    }

    /** As {@link #levelByNearestPlayer(Mob)}; without {@code canBeElite} an elite roll keeps its level and loses the elite. */
    static void levelByNearestPlayer(Mob mob, boolean canBeElite) {
        if (MobLevelService.get(mob).isLeveled()) {
            return;
        }
        Player nearest = mob.level().getNearestPlayer(mob, PLAYER_RANGE);
        int playerLevel = nearest != null ? ProgressionService.get(nearest).level() : 0;
        MobBalance balance = MobBalance.current();
        MobLevel rolled = MobLevelRules.roll(balance, playerLevel, mob.getRandom());
        MobLevelService.assign(mob, canBeElite ? rolled : new MobLevel(rolled.level(), false), balance);
    }

    /**
     * A leveled hostile mob that joins the world with no element (saved before #403, or spawned by a path that skipped the
     * biome lookup) takes the element of where it stands now, so every hostile mob shows its type. An elite saved when elites
     * used the vanilla glow, which shows through walls, loses it: the client draws the rim of an elite now.
     */
    private static void onJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Mob mob) || !(mob instanceof Enemy) || BossMob.is(mob)) {
            return;
        }
        MobLevel level = MobLevelService.get(mob);
        if (level.elite()) {
            mob.setGlowingTag(false);
        }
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
