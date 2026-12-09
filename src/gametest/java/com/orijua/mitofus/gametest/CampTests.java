package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.mob.CampMobs;
import com.orijua.mitofus.feature.mob.MobLevelService;
import com.orijua.mitofus.feature.world.CovadongaCamps;
import com.orijua.mitofus.feature.world.NearSitePlacement;
import com.orijua.mitofus.feature.world.WorldSites;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/** The camps around Covadonga: their pieces, their creatures and where they may generate. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class CampTests {
    private CampTests() {
    }

    private static BlockPos inPiece(int x, int y, int z) {
        return new BlockPos(x, y + 1, z);
    }

    /** The bandits are levelled when they join the world, and named. */
    @GameTest(template = CovadongaCamps.BANDIT_CAMP)
    public static void banditCampHasLevelledBandits(GameTestHelper helper) {
        List<Pillager> pillagers = helper.getEntities(EntityType.PILLAGER);
        helper.assertTrue(pillagers.size() == 3, "three pillagers, got " + pillagers.size());
        helper.assertTrue(helper.getEntities(EntityType.VINDICATOR).size() == 1, "one vindicator");
        for (Pillager bandit : pillagers) {
            helper.assertTrue(MobLevelService.get(bandit).isLeveled(), "a level");
            helper.assertTrue(bandit.getCustomName() != null, "named Bandit");
        }
        helper.assertBlockPresent(Blocks.CHEST, inPiece(2, 1, 9));
        helper.succeed();
    }

    /** Den wolves are levelled and hunt players; their chest is in the den. */
    @GameTest(template = CovadongaCamps.WOLF_DEN)
    public static void denWolvesHuntPlayers(GameTestHelper helper) {
        List<Wolf> wolves = helper.getEntities(EntityType.WOLF);
        helper.assertTrue(wolves.size() == 4, "four wolves, got " + wolves.size());
        for (Wolf wolf : wolves) {
            helper.assertTrue(MobLevelService.get(wolf).isLeveled(), "a level");
            helper.assertTrue(wolf.targetSelector.getAvailableGoals().stream()
                    .anyMatch(goal -> goal.getGoal() instanceof NearestAttackableTargetGoal<?>), "hunts players");
        }
        helper.assertBlockPresent(Blocks.CHEST, inPiece(6, 1, 1));
        helper.succeed();
    }

    /** A wolf that is not from a camp stays vanilla: the camp rules give it no level. */
    @GameTest(template = TestSupport.EMPTY)
    public static void otherWolvesStayVanilla(GameTestHelper helper) {
        Wolf wolf = helper.spawn(EntityType.WOLF, 1, 1, 1);
        helper.assertFalse(wolf.getTags().contains(CampMobs.CAMP), "not from a camp");
        helper.assertFalse(MobLevelService.get(wolf).isLeveled(), "no level");
        helper.succeed();
    }

    /** The graveyard: helmeted, levelled undead outside and a zombie spawner in the crypt. */
    @GameTest(template = CovadongaCamps.UNDEAD_CAMP)
    public static void undeadCampHasItsSpawnerAndUndead(GameTestHelper helper) {
        List<Zombie> zombies = helper.getEntities(EntityType.ZOMBIE);
        helper.assertTrue(zombies.size() >= 2, "two zombies, got " + zombies.size());
        for (Zombie zombie : zombies) {
            helper.assertTrue(MobLevelService.get(zombie).isLeveled(), "a level");
            helper.assertFalse(zombie.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty(), "a helmet");
        }
        helper.assertBlockPresent(Blocks.SPAWNER, inPiece(6, 1, 3));
        helper.assertBlockPresent(Blocks.CHEST, inPiece(4, 1, 2));
        helper.succeed();
    }

    /** The camps' set rings Covadonga, and the real world (the overworld) never places them. */
    @GameTest(template = TestSupport.EMPTY)
    public static void campsAreNeverInTheRealWorld(GameTestHelper helper) {
        StructureSet set = helper.getLevel().registryAccess().registryOrThrow(Registries.STRUCTURE_SET).get(Mitofus.id("covadonga_camps"));
        helper.assertTrue(set != null && set.placement() instanceof NearSitePlacement near && near.site().equals(WorldSites.COVADONGA),
                "the camps ring Covadonga");
        helper.assertTrue(set.structures().size() == 3, "three kinds of camp");
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        long seed = overworld.getSeed();
        boolean had = WorldSites.siteFor(seed, WorldSites.COVADONGA).isPresent();
        if (!had) {
            WorldSites.remember(seed, WorldSites.COVADONGA, new ChunkPos(0, 0));
        }
        try {
            var state = overworld.getChunkSource().getGeneratorState();
            for (int x = -24; x <= 24; x++) {
                for (int z = -24; z <= 24; z++) {
                    helper.assertFalse(set.placement().isStructureChunk(state, x, z), "no camp in the overworld at " + x + ", " + z);
                }
            }
        } finally {
            if (!had) {
                WorldSites.forget(seed, WorldSites.COVADONGA);
            }
        }
        helper.succeed();
    }
}
