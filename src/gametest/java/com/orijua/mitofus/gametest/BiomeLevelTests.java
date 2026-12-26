package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.BiomeLevelBalance;
import com.orijua.mitofus.core.config.MobBalance;
import com.orijua.mitofus.core.config.OutsideBalance;
import com.orijua.mitofus.feature.mob.CampMobs;
import com.orijua.mitofus.feature.mob.MobLevel;
import com.orijua.mitofus.feature.mob.MobLevelService;
import com.orijua.mitofus.feature.world.MitofusWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.Map;

/**
 * Ordinary hostile mobs inside Mitofus take the level range of their biome's tier, whoever is near (#111); mobs that
 * already have a level, camp creatures and the real world keep their own rules.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class BiomeLevelTests {
    private static final int ROLLS = 60;
    /** The factory numbers with every ordinary roll an elite, so a starter biome proves it has none. */
    private static final MobBalance ALWAYS_ELITE = new MobBalance(2, 0.08, 0.05, 1.0, 0.5, 3.0, 0.25, 0.00005, 0.92, 15, 30, 25, 50);
    private static final MobBalance NO_ELITES = new MobBalance(2, 0.08, 0.05, 0.0, 0.5, 3.0, 0.25, 0.00005, 0.92, 15, 30, 25, 50);

    private BiomeLevelTests() {
    }

    /** The test level's biome id at the test corner, so a table can name it. */
    private static String biomeHere(GameTestHelper helper) {
        return helper.getLevel().getBiome(helper.absolutePos(new BlockPos(1, 1, 1))).unwrapKey().map(ResourceKey::location).orElseThrow().toString();
    }

    /** The pilot tiers with the test biome put in {@code tier} (or left unmapped when {@code tier} is null). */
    private static BiomeLevelBalance tableWithHereAs(GameTestHelper helper, String tier) {
        BiomeLevelBalance d = BiomeLevelBalance.DEFAULT;
        return new BiomeLevelBalance(d.tiers(), d.defaultTier(), tier == null ? Map.of() : Map.of(biomeHere(helper), tier),
                d.eliteHeadroomPercent(), d.eliteHeadroomMinLevels());
    }

    /** A zombie spawned through the spawn event at the test corner (never added to the world). */
    private static MobLevel spawned(GameTestHelper helper, CompoundTag tags) {
        ServerLevel level = helper.getLevel();
        Zombie zombie = EntityType.ZOMBIE.create(level);
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        zombie.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        if (tags != null) {
            zombie.load(tags);
            zombie.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        }
        EventHooks.finalizeMobSpawn(zombie, level, level.getCurrentDifficultyAt(pos), MobSpawnType.NATURAL, null);
        return MobLevelService.get((Mob) zombie);
    }

    /** An online player of {@code level} next to the test corner, so the nearest-player lookup finds them. */
    private static ServerPlayer online(GameTestHelper helper, int level) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        TestSupport.characterLevel(player, level);
        helper.getLevel().players().add(player);
        return player;
    }

    /** A starter biome rolls 1-5 with no random elites, the same with a newcomer or a veteran next to the spawn. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aStarterBiomeIgnoresNearbyPlayersAndHasNoRandomElites(GameTestHelper helper) {
        helper.assertTrue(MitofusWorld.is(helper.getLevel()), "the test level plays Mitofus here");
        BiomeLevelBalance.withOverride(tableWithHereAs(helper, "starter"), () -> MobBalance.withOverride(ALWAYS_ELITE, () -> {
            for (int playerLevel : new int[]{1, 200}) {
                ServerPlayer player = online(helper, playerLevel);
                try {
                    for (int i = 0; i < ROLLS; i++) {
                        MobLevel mob = spawned(helper, null);
                        helper.assertTrue(mob.level() >= 1 && mob.level() <= 5,
                                "starter is 1-5 next to a level " + playerLevel + " player: " + mob);
                        helper.assertFalse(mob.elite(), "no random elites in a starter biome: " + mob);
                    }
                } finally {
                    helper.getLevel().players().remove(player);
                }
            }
        }));
        helper.succeed();
    }

    /** A rough biome rolls 13-20 for normals and up to 22 for elites; an unmapped biome falls back to ordinary 6-12. */
    @GameTest(template = TestSupport.EMPTY)
    public static void otherTiersObeyTheirRangeAndTheEliteCeiling(GameTestHelper helper) {
        ServerPlayer veteran = online(helper, 200);
        try {
            BiomeLevelBalance.withOverride(tableWithHereAs(helper, "rough"), () -> {
                MobBalance.withOverride(NO_ELITES, () -> {
                    for (int i = 0; i < ROLLS; i++) {
                        MobLevel mob = spawned(helper, null);
                        helper.assertTrue(!mob.elite() && mob.level() >= 13 && mob.level() <= 20, "rough normals are 13-20: " + mob);
                    }
                });
                MobBalance.withOverride(ALWAYS_ELITE, () -> {
                    for (int i = 0; i < ROLLS; i++) {
                        MobLevel mob = spawned(helper, null);
                        helper.assertTrue(mob.elite() && mob.level() >= 13 && mob.level() <= 22, "rough elites are 13-22: " + mob);
                    }
                });
            });
            BiomeLevelBalance.withOverride(tableWithHereAs(helper, null), () -> MobBalance.withOverride(NO_ELITES, () -> {
                for (int i = 0; i < ROLLS; i++) {
                    MobLevel mob = spawned(helper, null);
                    helper.assertTrue(mob.level() >= 6 && mob.level() <= 12, "an unmapped biome is ordinary, 6-12: " + mob);
                }
            }));
        } finally {
            helper.getLevel().players().remove(veteran);
        }
        helper.succeed();
    }

    /** A mob that already has a level (a saved one, a named or fixed-level mob) keeps it and its elite flag. */
    @GameTest(template = TestSupport.EMPTY)
    public static void anAssignedLevelIsKeptOnSpawnAndOnReload(GameTestHelper helper) {
        BiomeLevelBalance.withOverride(tableWithHereAs(helper, "starter"), () -> {
            Zombie saved = EntityType.ZOMBIE.create(helper.getLevel());
            MobLevelService.assign(saved, new MobLevel(30, true), MobBalance.DEFAULT);
            CompoundTag disk = saved.saveWithoutId(new CompoundTag());
            MobLevel reloaded = spawned(helper, disk);
            helper.assertTrue(reloaded.level() == 30 && reloaded.elite(), "a saved level 30 elite stays one in a starter biome: " + reloaded);
        });
        helper.succeed();
    }

    /** Camp creatures keep the nearest-player roll of the camps; the biome table is for ordinary spawns. */
    @GameTest(template = TestSupport.EMPTY)
    public static void campCreaturesKeepTheirOwnRule(GameTestHelper helper) {
        ServerPlayer veteran = online(helper, 100);
        try {
            BiomeLevelBalance.withOverride(tableWithHereAs(helper, "starter"), () -> MobBalance.withOverride(NO_ELITES, () -> {
                Zombie camp = EntityType.ZOMBIE.create(helper.getLevel());
                camp.addTag(CampMobs.CAMP);
                CompoundTag tags = camp.saveWithoutId(new CompoundTag());
                MobLevel atSpawn = spawned(helper, tags);
                helper.assertFalse(atSpawn.isLeveled(), "the spawn event leaves a camp creature to the camps: " + atSpawn);

                Zombie joined = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, 1, 1, 1);
                joined.addTag(CampMobs.CAMP);
                CampMobs.prepare(joined);
                int level = MobLevelService.get((Mob) joined).level();
                helper.assertTrue(level >= 98 && level <= 102, "a camp creature scales with the level 100 player: " + level);
                joined.discard();
            }));
        } finally {
            helper.getLevel().players().remove(veteran);
        }
        helper.succeed();
    }

    /** Outside Mitofus the zone still decides (#333), whatever the biome table says. */
    @GameTest(template = TestSupport.EMPTY)
    public static void theRealWorldKeepsItsZoneLevels(GameTestHelper helper) {
        OutsideBalance.LevelRange range = new OutsideBalance.LevelRange(40, 40);
        OutsideBalance.Rewards rewards = new OutsideBalance.Rewards(0.6, 0.5);
        OutsideBalance outside = new OutsideBalance(java.util.List.of(new OutsideBalance.Band(0, range)), range, range, 1000,
                new OutsideBalance.RewardTable(rewards, rewards, rewards));
        TestSupport.inWorld(helper, false, () -> BiomeLevelBalance.withOverride(tableWithHereAs(helper, "starter"),
                () -> OutsideBalance.withOverride(outside, () -> {
                    MobLevel mob = spawned(helper, null);
                    helper.assertTrue(mob.level() == 40, "outside Mitofus the zone gives level 40, not the starter range: " + mob);
                })));
        helper.succeed();
    }
}
