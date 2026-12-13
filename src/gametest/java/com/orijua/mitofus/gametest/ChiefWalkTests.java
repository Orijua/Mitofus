package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.CovadongaBalance;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.feature.npc.ChiefWalk;
import com.orijua.mitofus.feature.npc.VillageChiefNpc;
import com.orijua.mitofus.feature.world.Covadonga;
import com.orijua.mitofus.feature.world.CovadongaFixtures;
import com.orijua.mitofus.feature.world.CovadongaFixtures.Stop;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;

/**
 * The chief's optional welcome walk (#426): only asking starts it, one walk at a time, every newcomer can ask, and it ends
 * when the player who asked is gone or it takes too long. The walk tests share {@link CovadongaBalance#testOverride}, so
 * the tests that change it each run in a batch of their own.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class ChiefWalkTests {
    /** Short pauses and a short time limit, so a walk ends within a test. */
    private static final CovadongaBalance QUICK = new CovadongaBalance(1, CovadongaBalance.MIN_WALK, 24.0, 0.7, 48.0, CovadongaBalance.MAX_STUCK);

    private ChiefWalkTests() {
    }

    /** Two stops on the square, near each other. */
    private static List<Stop> stops(GameTestHelper helper) {
        return List.of(new Stop("board", helper.absolutePos(new BlockPos(3, 2, 12))),
                new Stop("blacksmith", helper.absolutePos(new BlockPos(6, 2, 12))));
    }

    private static VillageChiefNpc chief(GameTestHelper helper) {
        return helper.spawn(ModEntities.VILLAGE_CHIEF.get(), 3, 2, 3);
    }

    private static ServerPlayer player(GameTestHelper helper, double x, double z) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.moveTo(helper.absoluteVec(new Vec3(x, 2, z)));
        return player;
    }

    /** Standing next to the chief starts nothing. */
    @GameTest(template = Covadonga.PLAZA, timeoutTicks = 100)
    public static void beingNearTheChiefStartsNothing(GameTestHelper helper) {
        VillageChiefNpc chief = chief(helper);
        player(helper, 4.5, 3.5);
        helper.runAfterDelay(60, () -> {
            helper.assertTrue(chief.walk() == null, "no walk without asking");
            helper.succeed();
        });
    }

    /**
     * Two newcomers: while A's walk is on, B's request gets the busy answer and starts nothing; once A's walk is over, B's
     * starts; and A can ask again after B's.
     */
    @GameTest(template = Covadonga.PLAZA, timeoutTicks = 700, batch = "chief_walk_1")
    public static void twoNewcomersNeverGetOverlappingWalks(GameTestHelper helper) {
        CovadongaBalance.testOverride(QUICK);
        VillageChiefNpc chief = chief(helper);
        ServerPlayer a = player(helper, 4.5, 4.5);
        ServerPlayer b = player(helper, 5.5, 4.5);
        helper.startSequence()
                .thenExecute(() -> {
                    helper.assertTrue(ChiefWalk.start(chief, a, stops(helper)), "A's walk starts");
                    helper.assertTrue(ChiefWalk.request(chief, b) == ChiefWalk.Answer.BUSY, "B hears he is busy");
                    helper.assertTrue(!ChiefWalk.start(chief, b, stops(helper)), "and no second walk starts");
                    helper.assertTrue(chief.walk().asker().equals(a.getUUID()), "still A's walk");
                })
                .thenWaitUntil(() -> helper.assertTrue(chief.walk() == null, "A's walk ends"))
                .thenExecute(() -> {
                    helper.assertTrue(ChiefWalk.start(chief, b, stops(helper)), "now B's walk starts");
                    helper.assertTrue(ChiefWalk.request(chief, a) == ChiefWalk.Answer.BUSY, "A waits in turn");
                })
                .thenWaitUntil(() -> helper.assertTrue(chief.walk() == null, "B's walk ends"))
                .thenExecute(() -> helper.assertTrue(ChiefWalk.start(chief, a, stops(helper)), "A can ask again"))
                .thenExecute(() -> CovadongaBalance.testOverride(null))
                .thenSucceed();
    }

    /** The walk ends at once when the player who asked goes too far, and when they are gone (logged out). */
    @GameTest(template = Covadonga.PLAZA, timeoutTicks = 200, batch = "chief_walk_2")
    public static void theWalkEndsWhenThePlayerLeaves(GameTestHelper helper) {
        CovadongaBalance.testOverride(QUICK);
        VillageChiefNpc chief = chief(helper);
        ServerPlayer far = player(helper, 4.5, 4.5);
        ServerPlayer gone = player(helper, 5.5, 4.5);
        helper.startSequence()
                .thenExecute(() -> {
                    ChiefWalk.start(chief, far, stops(helper));
                    far.moveTo(far.getX() + 40, far.getY(), far.getZ());
                })
                .thenWaitUntil(() -> helper.assertTrue(chief.walk() == null, "too far: over"))
                .thenExecute(() -> {
                    helper.assertTrue(ChiefWalk.start(chief, gone, stops(helper)), "another walk");
                    gone.discard();
                })
                .thenWaitUntil(() -> helper.assertTrue(chief.walk() == null, "gone: over"))
                .thenExecute(() -> CovadongaBalance.testOverride(null))
                .thenSucceed();
    }

    /** A walk that takes longer than its time limit ends; here the stops are out of reach, so it can only time out or give up. */
    @GameTest(template = Covadonga.PLAZA, timeoutTicks = CovadongaBalance.MIN_WALK * 20 + 200, batch = "chief_walk_3")
    public static void aWalkThatTakesTooLongEnds(GameTestHelper helper) {
        CovadongaBalance.testOverride(new CovadongaBalance(CovadongaBalance.MAX_PAUSE, CovadongaBalance.MIN_WALK, 24.0, 0.7, 48.0, CovadongaBalance.MAX_STUCK));
        VillageChiefNpc chief = chief(helper);
        ServerPlayer player = player(helper, 4.5, 4.5);
        long started = helper.getLevel().getGameTime();
        helper.startSequence()
                .thenExecute(() -> ChiefWalk.start(chief, player, stops(helper)))
                .thenWaitUntil(() -> helper.assertTrue(chief.walk() == null, "over"))
                .thenExecute(() -> helper.assertTrue(helper.getLevel().getGameTime() - started >= CovadongaBalance.MIN_WALK * 20L,
                        "only at the time limit (the pauses are longer than the walk)"))
                .thenExecute(() -> CovadongaBalance.testOverride(null))
                .thenSucceed();
    }

    /** A chief saved away from home (a walk cut short by an unloading chunk) is back home when he loads again. */
    @GameTest(template = Covadonga.PLAZA, timeoutTicks = 100)
    public static void aChiefLoadedAwayFromHomeIsBackHome(GameTestHelper helper) {
        VillageChiefNpc chief = chief(helper);
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    BlockPos home = chief.home();
                    chief.moveTo(chief.getX() + 6, chief.getY(), chief.getZ() + 6);
                    CompoundTag saved = new CompoundTag();
                    chief.saveAsPassenger(saved);
                    chief.discard();
                    ServerLevel level = helper.getLevel();
                    Entity loaded = EntityType.loadEntityRecursive(saved, level, entity -> entity);
                    helper.assertTrue(loaded instanceof VillageChiefNpc, "a chief again");
                    level.addFreshEntity(loaded);
                    helper.runAfterDelay(5, () -> {
                        helper.assertTrue(loaded.blockPosition().closerToCenterThan(home.getCenter(), 2.0), "back home");
                        helper.assertTrue(((VillageChiefNpc) loaded).home().equals(home), "the same home");
                        helper.succeed();
                    });
                });
    }

    /**
     * The chief walks out of his own house: he opens his door (#426 real-client test, 2026-12-13: he could not leave). He
     * stands on the carpet in front of it, so his height must fit the doorway from there. The stuck limit is longer than the
     * test, so only walking gets him out.
     */
    @GameTest(template = Covadonga.CHIEF_HOUSE, timeoutTicks = 400, batch = "chief_walk_4")
    public static void theChiefWalksOutOfHisHouse(GameTestHelper helper) {
        CovadongaBalance.testOverride(new CovadongaBalance(1, 60, 24.0, 0.7, 48.0, CovadongaBalance.MAX_STUCK));
        // The piece's own chief may be anywhere by now: a fresh one at his spot in the house.
        helper.getEntities(ModEntities.VILLAGE_CHIEF.get()).forEach(Entity::discard);
        VillageChiefNpc chief = helper.spawn(ModEntities.VILLAGE_CHIEF.get(), 4, 2, 5);
        ServerPlayer player = player(helper, 4.5, 9.5);
        // Just outside the door, on the front path.
        BlockPos outside = helper.absolutePos(new BlockPos(4, 2, 9));
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> helper.assertTrue(ChiefWalk.start(chief, player, List.of(new Stop("board", outside))), "the walk starts"))
                .thenWaitUntil(() -> helper.assertTrue(chief.blockPosition().closerToCenterThan(outside.getCenter(), 2.0), "out of the door, over the carpet"))
                .thenExecute(() -> CovadongaBalance.testOverride(null))
                .thenSucceed();
    }

    /** A chief who cannot reach a stop (walled in) is moved there after the stuck limit; walled in at home, he is put back home. */
    @GameTest(template = Covadonga.PLAZA, timeoutTicks = 800, batch = "chief_walk_5")
    public static void aStuckChiefIsMovedOn(GameTestHelper helper) {
        CovadongaBalance.testOverride(new CovadongaBalance(1, 120, 24.0, 0.7, 48.0, CovadongaBalance.MIN_STUCK));
        VillageChiefNpc chief = chief(helper);
        for (BlockPos wall : List.of(new BlockPos(2, 2, 3), new BlockPos(4, 2, 3), new BlockPos(3, 2, 2), new BlockPos(3, 2, 4))) {
            helper.setBlock(wall, net.minecraft.world.level.block.Blocks.BARRIER);
            helper.setBlock(wall.above(), net.minecraft.world.level.block.Blocks.BARRIER);
        }
        ServerPlayer player = player(helper, 6.5, 6.5);
        List<Stop> stops = stops(helper);
        BlockPos home = helper.absolutePos(new BlockPos(3, 2, 3));
        helper.startSequence()
                .thenIdle(2)
                .thenExecute(() -> helper.assertTrue(ChiefWalk.start(chief, player, stops), "the walk starts"))
                .thenWaitUntil(() -> helper.assertTrue(chief.blockPosition().closerToCenterThan(stops.getFirst().pos().getCenter(), 2.0),
                        "moved to the first stop"))
                .thenWaitUntil(() -> helper.assertTrue(chief.walk() == null, "the walk goes on and ends"))
                .thenWaitUntil(() -> helper.assertTrue(chief.blockPosition().closerToCenterThan(home.getCenter(), 2.0), "put back home"))
                .thenExecute(() -> CovadongaBalance.testOverride(null))
                .thenSucceed();
    }

    /** Without a village to show (a chief outside Covadonga), asking only gets an answer. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aChiefWithNoVillageHasNothingToShow(GameTestHelper helper) {
        VillageChiefNpc chief = TestSupport.chief(helper);
        helper.assertTrue(ChiefWalk.request(chief, TestSupport.fakePlayer(helper)) == ChiefWalk.Answer.NOTHING, "nothing to show");
        helper.assertTrue(chief.walk() == null, "no walk");
        helper.succeed();
    }

    /** In a real Covadonga the walk goes to the board, then to a workplace of each of the five jobs. */
    @GameTest(template = TestSupport.EMPTY)
    public static void covadongasWalkVisitsEveryJob(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(Covadonga.STRUCTURE);
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        StructureStart start = structure.generate(level.registryAccess(), generator, generator.getBiomeSource(),
                level.getChunkSource().randomState(), level.getStructureManager(), 12345L, new ChunkPos(400, 400), 0, level,
                biome -> true);
        helper.assertTrue(start.isValid(), "Covadonga assembles");
        List<String> jobs = CovadongaFixtures.route(start, Optional.empty()).stream().map(Stop::key).toList();
        helper.assertTrue(jobs.equals(CovadongaFixtures.JOB_STOPS), "the five jobs: " + jobs);
        BlockPos board = new BlockPos(1, 2, 3);
        List<Stop> withBoard = CovadongaFixtures.route(start, Optional.of(board));
        helper.assertTrue(withBoard.getFirst().equals(new Stop(CovadongaFixtures.BOARD, board)) && withBoard.size() == 6, "the board first");
        helper.succeed();
    }
}
