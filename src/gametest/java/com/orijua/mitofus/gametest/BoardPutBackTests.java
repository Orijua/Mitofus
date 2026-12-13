package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.CovadongaBalance;
import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.board.BoardState;
import com.orijua.mitofus.feature.board.BoardVillages;
import com.orijua.mitofus.feature.board.CommissionBoards;
import com.orijua.mitofus.feature.npc.ChiefWalk;
import com.orijua.mitofus.feature.npc.VillageChiefNpc;
import com.orijua.mitofus.feature.world.CovadongaFixtures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * Putting Covadonga's commission board back (#426): only inside the village and only while it has none standing, never
 * spending the item on a refused board; one board when two are placed in the same tick; a record that disagrees with an
 * unloaded chunk settled once; and a board put back at the same spot is a new try for a chief who gave up on the last one.
 * The board record is one state for the whole server, so each test runs in a batch of its own and leaves no board behind.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class BoardPutBackTests {
    /**
     * The test village: x and z from 0 to 3 (the test area and its wall), with a margin of 2, so x 5 is still inside, past the
     * wall, and x 7 is outside.
     */
    private static final int MARGIN = 2;

    private BoardPutBackTests() {
    }

    /** Makes the test area's corner Covadonga, with a small margin, and forgets any board. */
    private static void village(GameTestHelper helper) {
        BlockPos low = helper.absolutePos(new BlockPos(0, 0, 0));
        BlockPos high = helper.absolutePos(new BlockPos(3, 4, 3));
        BoardVillages.testArea(BoundingBox.fromCorners(low, high));
        CovadongaBalance base = CovadongaBalance.DEFAULT;
        CovadongaBalance.testOverride(new CovadongaBalance(base.walkPauseSeconds(), base.walkMaxSeconds(), base.walkLeashBlocks(),
                base.walkSpeed(), base.fixtureRadiusBlocks(), base.stuck(), base.posting(), MARGIN));
        CommissionBoards.forget(helper.getLevel().getServer());
    }

    private static void leave(GameTestHelper helper) {
        BoardVillages.testArea(null);
        CovadongaBalance.testOverride(null);
        CommissionBoards.forget(helper.getLevel().getServer());
    }

    /** {@code player} places a board from their hand on top of the floor at {@code x, z}; whether the item was used. */
    private static boolean place(GameTestHelper helper, ServerPlayer player, int x, int z) {
        BlockPos floor = helper.absolutePos(new BlockPos(x, 0, z));
        helper.getLevel().setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
        ItemStack stack = new ItemStack(ModItems.COMMISSION_BOARD.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        return player.getMainHandItem().isEmpty();
    }

    private static boolean boardAt(GameTestHelper helper, int x, int z) {
        return helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(x, 1, z))).is(ModBlocks.COMMISSION_BOARD.get());
    }

    private static BlockPos recorded(GameTestHelper helper) {
        return CommissionBoards.board(helper.getLevel().getServer()).map(GlobalPos::pos).orElse(null);
    }

    /**
     * Inside the village's bounds, even off its pieces (here in the margin), a board becomes Covadonga's; outside the margin
     * the placement is refused and the item stays in the hand.
     */
    @GameTest(template = TestSupport.EMPTY, batch = "board_put_back_1")
    public static void aBoardServesAnywhereInsideTheVillageButNotOutside(GameTestHelper helper) {
        village(helper);
        try {
            ServerPlayer player = TestSupport.fakePlayer(helper);
            helper.assertFalse(place(helper, player, 3 + MARGIN + 2, 0), "outside: the item is kept");
            helper.assertFalse(boardAt(helper, 3 + MARGIN + 2, 0), "outside: nothing placed");
            helper.assertTrue(CommissionBoards.state(helper.getLevel().getServer()) == BoardState.NONE, "no board on record");

            helper.assertTrue(place(helper, player, 3 + MARGIN, 0), "in the margin, off any piece: placed");
            helper.assertTrue(helper.absolutePos(new BlockPos(3 + MARGIN, 1, 0)).equals(recorded(helper)), "Covadonga's board");
            helper.assertTrue(CommissionBoards.state(helper.getLevel().getServer()) == BoardState.WAITING, "waiting for the chief");
        } finally {
            leave(helper);
        }
        helper.succeed();
    }

    /** While Covadonga's board stands, a second one is refused and the item kept; once it is destroyed, a new one is taken. */
    @GameTest(template = TestSupport.EMPTY, batch = "board_put_back_2")
    public static void aSecondBoardIsRefusedWhileOneStands(GameTestHelper helper) {
        village(helper);
        try {
            ServerLevel level = helper.getLevel();
            ServerPlayer player = TestSupport.fakePlayer(helper);
            helper.assertTrue(place(helper, player, 1, 0), "the first board");
            BlockPos first = recorded(helper);
            helper.assertFalse(place(helper, player, 2, 2), "a second one: refused, the item kept");
            helper.assertFalse(boardAt(helper, 2, 2), "nothing placed");
            helper.assertTrue(first.equals(recorded(helper)), "the first one is still Covadonga's");

            level.destroyBlock(first, false);
            helper.assertTrue(CommissionBoards.state(level.getServer()) == BoardState.GONE, "recorded as gone at once");
            helper.assertTrue(place(helper, player, 2, 2), "now the new one goes up");
            helper.assertTrue(helper.absolutePos(new BlockPos(2, 1, 2)).equals(recorded(helper)), "and is Covadonga's");
        } finally {
            leave(helper);
        }
        helper.succeed();
    }

    /** Two players place a board in the same tick: one becomes Covadonga's, the other is refused with its item kept. */
    @GameTest(template = TestSupport.EMPTY, batch = "board_put_back_3")
    public static void twoBoardsPlacedTogetherGiveOne(GameTestHelper helper) {
        village(helper);
        try {
            ServerPlayer first = TestSupport.fakePlayer(helper);
            ServerPlayer second = TestSupport.fakePlayer(helper);
            boolean firstPlaced = place(helper, first, 1, 1);
            boolean secondPlaced = place(helper, second, 2, 2);
            helper.assertTrue(firstPlaced ^ secondPlaced, "exactly one board goes up");
            helper.assertTrue(boardAt(helper, 1, 1) ^ boardAt(helper, 2, 2), "one board block");
            helper.assertTrue(helper.absolutePos(firstPlaced ? new BlockPos(1, 1, 1) : new BlockPos(2, 1, 2)).equals(recorded(helper)),
                    "the one placed is Covadonga's");
        } finally {
            leave(helper);
        }
        helper.succeed();
    }

    /**
     * The record says the board stands in a chunk that is not loaded, but it is not there (lost without the record knowing):
     * the chunk is read once, the record settled as gone, and the new board taken. The chunk is not kept loaded.
     */
    @GameTest(template = TestSupport.EMPTY, batch = "board_put_back_4")
    public static void aRecordInAnUnloadedChunkIsSettledOnce(GameTestHelper helper) {
        village(helper);
        try {
            ServerLevel level = helper.getLevel();
            BlockPos far = helper.absolutePos(new BlockPos(0, 1, 0)).offset(4096, 0, 0);
            helper.assertFalse(level.isLoaded(far), "the old board's chunk is not loaded");
            CommissionBoards.record(level, far);
            helper.assertTrue(CommissionBoards.state(level.getServer()) == BoardState.STANDING, "unloaded: taken as standing");
            int generation = CommissionBoards.generation(level.getServer());

            helper.assertTrue(place(helper, TestSupport.fakePlayer(helper), 2, 2), "the new board goes up");
            helper.assertTrue(helper.absolutePos(new BlockPos(2, 1, 2)).equals(recorded(helper)), "and is Covadonga's");
            helper.assertTrue(CommissionBoards.generation(level.getServer()) == generation + 1, "a new generation");
            helper.assertFalse(level.getForcedChunks().contains(net.minecraft.world.level.ChunkPos.asLong(far)),
                    "not forced to stay loaded");
        } finally {
            leave(helper);
        }
        helper.succeed();
    }

    /**
     * A chief who gave up on the board (he could not reach it) does not go again for the same one, but a board put back at
     * the very same spot is a new generation and he goes to post on it.
     */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 300, batch = "board_put_back_5")
    public static void aBoardPutBackAtTheSameSpotIsANewTryForTheChief(GameTestHelper helper) {
        village(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = TestSupport.fakePlayer(helper);
        VillageChiefNpc chief = TestSupport.chief(helper);
        helper.assertTrue(place(helper, player, 2, 0), "a board put back");
        int given = CommissionBoards.generation(level.getServer());
        chief.gaveUpOn(given);
        helper.startSequence()
                .thenIdle(50)
                .thenExecute(() -> {
                    helper.assertFalse(chief.isPosting(), "he does not go again for the board he gave up on");
                    helper.assertTrue(CommissionBoards.state(level.getServer()) == BoardState.WAITING, "it still waits");
                    level.destroyBlock(helper.absolutePos(new BlockPos(2, 1, 0)), false);
                    helper.assertTrue(place(helper, player, 2, 0), "put back at the same spot");
                    helper.assertTrue(CommissionBoards.generation(level.getServer()) == given + 1, "a new generation");
                })
                .thenWaitUntil(() -> helper.assertTrue(chief.isPosting()
                        || CommissionBoards.state(level.getServer()) == BoardState.STANDING, "he goes to post on it"))
                .thenExecute(() -> leave(helper))
                .thenSucceed();
    }

    /** Replaced while he is on his way: the old posting stops, and he goes to the new board instead. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 400, batch = "board_put_back_6")
    public static void aReplacedBoardCancelsTheOldPosting(GameTestHelper helper) {
        village(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = TestSupport.fakePlayer(helper);
        VillageChiefNpc chief = TestSupport.chief(helper);
        helper.assertTrue(place(helper, player, 2, 2), "a board put back");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chief.isPosting(), "he sets off"))
                .thenExecute(() -> {
                    int before = CommissionBoards.generation(level.getServer());
                    level.destroyBlock(helper.absolutePos(new BlockPos(2, 1, 2)), false);
                    helper.assertTrue(place(helper, player, 2, 0), "replaced elsewhere");
                    helper.assertTrue(CommissionBoards.generation(level.getServer()) == before + 1, "a new generation");
                })
                .thenWaitUntil(() -> helper.assertTrue(CommissionBoards.state(level.getServer()) == BoardState.STANDING,
                        "the new board gets its commissions"))
                .thenExecute(() -> {
                    helper.assertTrue(helper.absolutePos(new BlockPos(2, 1, 0)).equals(recorded(helper)), "on the new board");
                    leave(helper);
                })
                .thenSucceed();
    }

    /** The board destroyed while a welcome walk is on its way to it: the walk goes on and skips the board's stop. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 300, batch = "board_put_back_7")
    public static void aWalkSkipsTheStopOfADestroyedBoard(GameTestHelper helper) {
        village(helper);
        ServerLevel level = helper.getLevel();
        ServerPlayer player = TestSupport.fakePlayer(helper);
        VillageChiefNpc chief = TestSupport.chief(helper);
        helper.assertTrue(place(helper, player, 2, 0), "a board");
        BlockPos board = recorded(helper);
        helper.assertTrue(ChiefWalk.start(chief, player, List.of(new CovadongaFixtures.Stop(CovadongaFixtures.BOARD, board),
                new CovadongaFixtures.Stop("blacksmith", chief.blockPosition()))), "a walk to the board");
        level.destroyBlock(board, false);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chief.walk() == null || chief.walk().index() > 0, "past the board's stop"))
                .thenExecute(() -> {
                    helper.assertFalse(chief.walk() != null && chief.walk().named().contains(CovadongaFixtures.BOARD),
                            "the gone board is not shown");
                    leave(helper);
                })
                .thenSucceed();
    }
}
