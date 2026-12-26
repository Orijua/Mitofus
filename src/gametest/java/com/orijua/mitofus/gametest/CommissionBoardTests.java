package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.board.BoardState;
import com.orijua.mitofus.feature.board.CommissionBoardBlock;
import com.orijua.mitofus.feature.board.CommissionBoards;
import com.orijua.mitofus.core.config.CovadongaBalance;
import com.orijua.mitofus.feature.npc.ChiefPosting;
import com.orijua.mitofus.feature.npc.ChiefWalk;
import com.orijua.mitofus.feature.npc.VillageChiefNpc;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.feature.world.Covadonga;
import com.orijua.mitofus.feature.world.CovadongaFixtures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * Covadonga's commission board (#426): its commissions, the chief standing in for it, and putting it up on a square.
 * Whether the world's board stands is one state for the whole server, so every test that touches it runs in a batch of its
 * own and forgets the board when it ends.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class CommissionBoardTests {
    private static final ResourceLocation ZOMBIE_PLAGUE = Mitofus.id("zombie_plague");
    private static final ResourceLocation WOOD = Mitofus.id("covadonga_wood");

    private CommissionBoardTests() {
    }

    /** The template's origin in a test built from a Covadonga piece (loaded one block above its structure block). */
    private static BlockPos origin(GameTestHelper helper) {
        return helper.absolutePos(new BlockPos(0, 1, 0));
    }

    /** A board block, made the world's board with its commissions posted (a test is not inside Covadonga). */
    private static BlockPos placeBoard(GameTestHelper helper, int x, int y, int z) {
        BlockPos pos = putBlock(helper, x, y, z);
        CommissionBoards.record(helper.getLevel(), pos);
        return pos;
    }

    /** A board block and nothing else: outside Covadonga it does not become the world's board. */
    private static BlockPos putBlock(GameTestHelper helper, int x, int y, int z) {
        BlockPos pos = helper.absolutePos(new BlockPos(x, y, z));
        helper.getLevel().setBlockAndUpdate(pos, ModBlocks.COMMISSION_BOARD.get().defaultBlockState());
        return pos;
    }

    /** A board put back up by a player in Covadonga: the world's board, waiting for the chief's commissions. */
    private static BlockPos putBack(GameTestHelper helper, int x, int y, int z) {
        BlockPos pos = putBlock(helper, x, y, z);
        CommissionBoards.adopt(helper.getLevel(), pos);
        return pos;
    }

    /** While the board stands, both commissions are taken, delivered and claimed there, and not at the chief. */
    @GameTest(template = TestSupport.EMPTY, batch = "commission_board_1")
    public static void theBoardDealsWithItsCommissions(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CommissionBoards.forget(level.getServer());
        ServerPlayer player = TestSupport.fakePlayer(helper);
        VillageChiefNpc chief = TestSupport.chief(helper);
        BlockPos board = placeBoard(helper, 2, 1, 0);
        try {
            helper.assertTrue(CommissionBoards.standing(level.getServer()), "the first board placed is the world's board");
            helper.assertTrue(QuestService.accept(player, ZOMBIE_PLAGUE, chief) == QuestService.Result.TALK_TO_GIVER, "not at the chief");
            helper.assertTrue(QuestService.acceptAtBoard(player, ZOMBIE_PLAGUE, chief.blockPosition()) == QuestService.Result.TALK_TO_GIVER,
                    "not where there is no board");
            helper.assertTrue(QuestService.acceptAtBoard(player, ZOMBIE_PLAGUE, board) == QuestService.Result.SUCCESS, "at the board");

            // Logs of any kind, carried before accepting, count.
            player.getInventory().add(new ItemStack(Items.OAK_LOG, 10));
            player.getInventory().add(new ItemStack(Items.BIRCH_LOG, 6));
            helper.assertTrue(QuestService.acceptAtBoard(player, WOOD, board) == QuestService.Result.SUCCESS, "wood accepted");
            helper.assertTrue(QuestService.deliverAtBoard(player, WOOD, board) == QuestService.Result.SUCCESS, "16 logs delivered");
            helper.assertTrue(player.getInventory().countItem(Items.OAK_LOG) + player.getInventory().countItem(Items.BIRCH_LOG) == 0,
                    "all 16 taken");
            helper.assertTrue(QuestService.claim(player, WOOD, chief) == QuestService.Result.TALK_TO_GIVER, "not claimed at the chief");
            helper.assertTrue(QuestService.claimAtBoard(player, WOOD, board) == QuestService.Result.SUCCESS, "claimed at the board");
            helper.assertTrue(player.getInventory().countItem(ModItems.COPPER_COIN.get()) == 4, "4 copper coins");
            helper.assertTrue(QuestService.acceptAtBoard(player, WOOD, board) == QuestService.Result.SUCCESS, "repeatable");
        } finally {
            CommissionBoards.forget(level.getServer());
        }
        helper.succeed();
    }

    /** A hunt accepted at the chief before the board went up keeps its 3 of 5 zombies, and is finished and claimed at the board. */
    @GameTest(template = TestSupport.EMPTY, batch = "commission_board_2")
    public static void aHuntFromBeforeTheBoardKeepsItsProgress(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CommissionBoards.forget(level.getServer());
        ServerPlayer player = TestSupport.fakePlayer(helper);
        VillageChiefNpc chief = TestSupport.chief(helper);
        try {
            helper.assertTrue(QuestService.accept(player, ZOMBIE_PLAGUE, chief) == QuestService.Result.SUCCESS, "no board: at the chief");
            for (int i = 0; i < 3; i++) {
                TestSupport.killZombie(helper, player);
            }
            BlockPos board = placeBoard(helper, 2, 1, 0);
            helper.assertTrue(QuestService.claimAtBoard(player, ZOMBIE_PLAGUE, board) == QuestService.Result.NOT_DONE, "3 of 5 kept");
            for (int i = 0; i < 2; i++) {
                TestSupport.killZombie(helper, player);
            }
            helper.assertTrue(QuestService.claim(player, ZOMBIE_PLAGUE, chief) == QuestService.Result.TALK_TO_GIVER, "the board has it now");
            helper.assertTrue(QuestService.claimAtBoard(player, ZOMBIE_PLAGUE, board) == QuestService.Result.SUCCESS, "5 of 5 at the board");
            helper.assertTrue(QuestService.get(player).timesCompleted().get(ZOMBIE_PLAGUE) == 1, "completed once");
            helper.assertTrue(player.getInventory().countItem(Items.BREAD) == 3, "its bread");
        } finally {
            CommissionBoards.forget(level.getServer());
        }
        helper.succeed();
    }

    /**
     * An old square with every spot of the board taken: nothing is overwritten, no board goes up, and a hunt at 3 of 5 stays
     * with the chief, who takes its delivery.
     */
    @GameTest(template = Covadonga.PLAZA, batch = "commission_board_3")
    public static void withNoRoomTheChiefKeepsTheHunt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CommissionBoards.forget(level.getServer());
        BlockPos origin = origin(helper);
        CovadongaFixtures.Fixture board = CovadongaFixtures.all().getFirst();
        List<BlockPos> spots = new ArrayList<>();
        for (List<CovadongaFixtures.Part> parts : board.candidates()) {
            for (CovadongaFixtures.Part part : parts) {
                BlockPos pos = CovadongaFixtures.world(part.local(), origin, Rotation.NONE);
                level.setBlockAndUpdate(pos, Blocks.HAY_BLOCK.defaultBlockState());
                spots.add(pos);
            }
        }
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.moveTo(helper.absoluteVec(new net.minecraft.world.phys.Vec3(3.5, 2, 4.5)));
        VillageChiefNpc chief = helper.spawn(com.orijua.mitofus.core.registry.ModEntities.VILLAGE_CHIEF.get(), 3, 2, 6);
        try {
            helper.assertTrue(QuestService.accept(player, ZOMBIE_PLAGUE, chief) == QuestService.Result.SUCCESS, "accepted at the chief");
            for (int i = 0; i < 3; i++) {
                TestSupport.killZombie(helper, player);
            }
            CovadongaFixtures.putUp(level, Covadonga.PLAZA, origin, Rotation.NONE);
            for (BlockPos spot : spots) {
                helper.assertTrue(level.getBlockState(spot).is(Blocks.HAY_BLOCK), "nothing overwritten at " + spot);
            }
            helper.assertFalse(CommissionBoards.standing(level.getServer()), "no board");
            helper.assertTrue(QuestService.claim(player, ZOMBIE_PLAGUE, chief) == QuestService.Result.NOT_DONE, "3 of 5 kept");
            for (int i = 0; i < 2; i++) {
                TestSupport.killZombie(helper, player);
            }
            helper.assertTrue(QuestService.claim(player, ZOMBIE_PLAGUE, chief) == QuestService.Result.SUCCESS, "finished and claimed at the chief");
            // The wood commission stays with the chief too.
            helper.assertTrue(QuestService.accept(player, WOOD, chief) == QuestService.Result.SUCCESS, "wood at the chief");
        } finally {
            CommissionBoards.forget(level.getServer());
        }
        helper.succeed();
    }

    /**
     * On a free square the board goes up at its first spot looking west, with the square's sign and the fisher's rack and its
     * frames; putting them up again changes nothing. A broken board is recorded as gone.
     */
    @GameTest(template = Covadonga.PLAZA, batch = "commission_board_4")
    public static void theBoardAndSignsGoUpOnceOnAFreeSquare(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CommissionBoards.forget(level.getServer());
        BlockPos origin = origin(helper);
        try {
            CovadongaFixtures.putUp(level, Covadonga.PLAZA, origin, Rotation.NONE);
            BlockPos first = CovadongaFixtures.world(new BlockPos(13, 1, 4), origin, Rotation.NONE);
            BlockState board = level.getBlockState(first);
            helper.assertTrue(board.is(ModBlocks.COMMISSION_BOARD.get()) && board.getValue(HorizontalDirectionalBlock.FACING) == Direction.WEST,
                    "the board at its first spot, looking at the square");
            helper.assertTrue(CommissionBoardBlock.whole(level, first), "all six blocks of the board");
            helper.assertTrue(CommissionBoards.standing(level.getServer()), "the world's board");
            helper.assertTrue(level.getBlockEntity(CovadongaFixtures.world(new BlockPos(9, 1, 13), origin, Rotation.NONE)) instanceof SignBlockEntity,
                    "the square's sign");
            helper.assertTrue(level.getBlockState(CovadongaFixtures.world(new BlockPos(1, 1, 4), origin, Rotation.NONE)).is(Blocks.BARREL),
                    "the fisher's barrel");
            AABB area = helper.getBounds();
            helper.assertTrue(level.getEntitiesOfClass(ItemFrame.class, area).size() == 2, "the rod and the catch");

            CovadongaFixtures.putUp(level, Covadonga.PLAZA, origin, Rotation.NONE);
            helper.assertTrue(boards(level, area) == 1, "still one board");
            helper.assertTrue(level.getEntitiesOfClass(ItemFrame.class, area).size() == 2, "still two frames");

            level.removeBlock(first, false);
            helper.assertTrue(CommissionBoards.state(level.getServer()) == BoardState.GONE, "a broken board is gone, not forgotten");
        } finally {
            CommissionBoards.forget(level.getServer());
        }
        helper.succeed();
    }

    /**
     * A board that stood and was destroyed (R5): a hunt at 3 of 5 keeps its progress, is finished and claimed at the chief; but
     * nobody offers a board commission until a board stands again, and then the board takes them back.
     */
    @GameTest(template = TestSupport.EMPTY, batch = "commission_board_6")
    public static void aDestroyedBoardKeepsActiveCommissions(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CommissionBoards.forget(level.getServer());
        ServerPlayer player = TestSupport.fakePlayer(helper);
        VillageChiefNpc chief = TestSupport.chief(helper);
        BlockPos board = placeBoard(helper, 2, 1, 0);
        try {
            helper.assertTrue(QuestService.acceptAtBoard(player, ZOMBIE_PLAGUE, board) == QuestService.Result.SUCCESS, "at the board");
            for (int i = 0; i < 3; i++) {
                TestSupport.killZombie(helper, player);
            }
            level.destroyBlock(board, false);
            helper.assertTrue(CommissionBoards.state(level.getServer()) == BoardState.GONE, "the board is gone");
            helper.assertTrue(QuestService.get(player).isActive(ZOMBIE_PLAGUE), "still active");
            helper.assertTrue(QuestService.claim(player, ZOMBIE_PLAGUE, chief) == QuestService.Result.NOT_DONE, "3 of 5, not done");
            helper.assertTrue(QuestService.accept(player, WOOD, chief) == QuestService.Result.NOT_AVAILABLE, "no new commission at the chief");
            helper.assertFalse(QuestService.canAccept(player, WOOD, com.orijua.mitofus.core.registry.Definitions
                    .get(level, com.orijua.mitofus.core.registry.ModDatapackRegistries.QUEST, WOOD).orElseThrow()), "not offered");
            for (int i = 0; i < 2; i++) {
                TestSupport.killZombie(helper, player);
            }
            helper.assertTrue(QuestService.claim(player, ZOMBIE_PLAGUE, chief) == QuestService.Result.SUCCESS,
                    "3 kept: 2 more finish it, turned in to the chief");
            helper.assertTrue(QuestService.get(player).timesCompleted().get(ZOMBIE_PLAGUE) == 1, "completed once");
            helper.assertTrue(QuestService.accept(player, ZOMBIE_PLAGUE, chief) == QuestService.Result.NOT_AVAILABLE, "not offered again");

            BlockPos rebuilt = putBack(helper, 3, 1, 0);
            helper.assertTrue(CommissionBoards.state(level.getServer()) == BoardState.WAITING, "a new board waits for the chief");
            helper.assertFalse(QuestService.acceptAtBoard(player, WOOD, rebuilt) == QuestService.Result.SUCCESS, "empty until posted");
            CommissionBoards.post(level.getServer());
            helper.assertTrue(CommissionBoards.state(level.getServer()) == BoardState.STANDING, "posted");
            helper.assertTrue(QuestService.acceptAtBoard(player, WOOD, rebuilt) == QuestService.Result.SUCCESS, "offered at the new board");
        } finally {
            CommissionBoards.forget(level.getServer());
        }
        helper.succeed();
    }

    /** With its first spot taken, the board goes to the next one; the tailor's corner goes up under the stall's awning. */
    @GameTest(template = Covadonga.PLAZA, batch = "commission_board_5")
    public static void aTakenSpotMovesTheBoardOn(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CommissionBoards.forget(level.getServer());
        BlockPos origin = origin(helper);
        try {
            BlockPos first = CovadongaFixtures.world(new BlockPos(13, 1, 4), origin, Rotation.NONE);
            level.setBlockAndUpdate(first, Blocks.HAY_BLOCK.defaultBlockState());
            CovadongaFixtures.putUp(level, Covadonga.PLAZA, origin, Rotation.NONE);
            helper.assertTrue(level.getBlockState(first).is(Blocks.HAY_BLOCK), "the hay stays");
            helper.assertTrue(level.getBlockState(CovadongaFixtures.world(new BlockPos(13, 1, 10), origin, Rotation.NONE))
                    .is(ModBlocks.COMMISSION_BOARD.get()), "the board at the second spot");
        } finally {
            CommissionBoards.forget(level.getServer());
        }
        helper.succeed();
    }

    @GameTest(template = Covadonga.STALL)
    public static void theTailorsCornerGoesUpAtTheStall(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CovadongaFixtures.putUp(level, Covadonga.STALL, origin(helper), Rotation.NONE);
        helper.assertTrue(level.getBlockState(CovadongaFixtures.world(new BlockPos(3, 1, 1), origin(helper), Rotation.NONE)).is(Blocks.LOOM),
                "the loom");
        helper.succeed();
    }

    /** The smithy's sign hangs on its front wall left of the door, at eye height, not on the ground (#426 test, 2026-12-13). */
    @GameTest(template = Covadonga.SMITHY)
    public static void aWorkshopSignHangsBesideTheDoor(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CovadongaFixtures.putUp(level, Covadonga.SMITHY, origin(helper), Rotation.NONE);
        BlockPos sign = CovadongaFixtures.world(new BlockPos(2, 2, 8), origin(helper), Rotation.NONE);
        BlockState state = level.getBlockState(sign);
        helper.assertTrue(state.getBlock() instanceof net.minecraft.world.level.block.WallSignBlock
                && state.getValue(net.minecraft.world.level.block.WallSignBlock.FACING) == Direction.SOUTH, "a wall sign looking out");
        helper.assertTrue(level.getBlockEntity(sign) instanceof SignBlockEntity, "with its text");
        helper.assertTrue(level.getBlockState(sign.below()).isAir(), "nothing on the ground under it");
        helper.succeed();
    }

    private static long boards(ServerLevel level, AABB area) {
        return BlockPos.betweenClosedStream(area).filter(pos -> level.getBlockState(pos).is(ModBlocks.COMMISSION_BOARD.get())
                && CommissionBoardBlock.isAnchor(level.getBlockState(pos))).count();
    }

    /**
     * A board put back up stays empty; the chief walks over, posts with his arm raised for the configured time, and only then
     * does the board offer the commissions. A board placed outside Covadonga is only a block.
     */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 400, batch = "commission_board_7")
    public static void theChiefPostsTheCommissionsOnABoardPutBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CommissionBoards.forget(level.getServer());
        putBlock(helper, 4, 1, 4);
        helper.assertTrue(CommissionBoards.state(level.getServer()) == BoardState.NONE, "outside Covadonga: not the world's board");
        ServerPlayer player = TestSupport.fakePlayer(helper);
        VillageChiefNpc chief = TestSupport.chief(helper);
        BlockPos board = putBack(helper, 3, 1, 0);
        helper.assertTrue(CommissionBoards.state(level.getServer()) == BoardState.WAITING, "waiting for the chief");
        helper.assertFalse(QuestService.acceptAtBoard(player, WOOD, board) == QuestService.Result.SUCCESS, "nothing offered yet");
        helper.assertFalse(QuestService.accept(player, WOOD, chief) == QuestService.Result.SUCCESS, "nor at the chief");
        helper.assertTrue(ChiefPosting.start(chief, board), "he sets off");
        helper.assertFalse(ChiefPosting.start(chief, board), "once");
        long started = level.getGameTime();
        helper.succeedWhen(() -> {
            helper.assertTrue(CommissionBoards.state(level.getServer()) == BoardState.STANDING, "posted");
            helper.assertTrue(level.getGameTime() - started >= CovadongaBalance.current().posting().animationTicks(), "after his animation");
            helper.assertFalse(chief.isPosting(), "done");
            helper.assertTrue(QuestService.acceptAtBoard(player, WOOD, board) == QuestService.Result.SUCCESS, "offered at the board");
            CommissionBoards.forget(level.getServer());
        });
    }

    /**
     * He does not start during a welcome walk, and "Show me around" while he is posting gets the busy line. Destroyed again
     * while he is on his way: he stops, and the board is gone.
     */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = 400, batch = "commission_board_8")
    public static void postingWaitsForAWalkAndStopsWhenTheBoardIsDestroyed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CommissionBoards.forget(level.getServer());
        ServerPlayer player = TestSupport.fakePlayer(helper);
        VillageChiefNpc chief = TestSupport.chief(helper);
        BlockPos board = putBack(helper, 3, 1, 0);
        helper.assertTrue(ChiefWalk.start(chief, player, List.of(new CovadongaFixtures.Stop("blacksmith", chief.blockPosition()))),
                "a short walk");
        helper.assertFalse(ChiefPosting.start(chief, board), "not during a welcome walk");
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(chief.walk() == null, "the walk is over"))
                .thenExecute(() -> {
                    helper.assertTrue(ChiefPosting.start(chief, board), "after the walk");
                    helper.assertTrue(ChiefWalk.request(chief, player) == ChiefWalk.Answer.BUSY, "busy while posting");
                    level.destroyBlock(board, false);
                })
                .thenWaitUntil(() -> {
                    helper.assertTrue(CommissionBoards.state(level.getServer()) == BoardState.GONE, "gone again");
                    helper.assertFalse(chief.isPosting(), "the posting is called off");
                })
                .thenExecute(() -> CommissionBoards.forget(level.getServer()))
                .thenSucceed();
    }

    /** With no chief to bring them, the commissions appear on their own after the fallback time. */
    @GameTest(template = TestSupport.EMPTY, timeoutTicks = CovadongaBalance.Posting.MIN_FALLBACK * 20 + 100, batch = "commission_board_9")
    public static void theCommissionsAppearAfterTheFallback(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CommissionBoards.forget(level.getServer());
        CovadongaBalance quick = CovadongaBalance.DEFAULT;
        CovadongaBalance.testOverride(new CovadongaBalance(quick.walkPauseSeconds(), quick.walkMaxSeconds(), quick.walkLeashBlocks(),
                quick.walkSpeed(), quick.fixtureRadiusBlocks(), quick.stuck(),
                new CovadongaBalance.Posting(2, CovadongaBalance.Posting.MIN_FALLBACK), quick.boardMarginBlocks(), quick.camp(), quick.explorer()));
        putBack(helper, 3, 1, 0);
        long started = level.getServer().overworld().getGameTime();
        helper.runAfterDelay(CovadongaBalance.Posting.MIN_FALLBACK * 10, () -> helper.assertTrue(
                CommissionBoards.state(level.getServer()) == BoardState.WAITING, "still waiting halfway to the fallback"));
        helper.succeedWhen(() -> {
            helper.assertTrue(CommissionBoards.state(level.getServer()) == BoardState.STANDING, "posted by the fallback");
            helper.assertTrue(level.getServer().overworld().getGameTime() - started >= CovadongaBalance.Posting.MIN_FALLBACK * 20 - 20,
                    "not before the fallback time");
            CovadongaBalance.testOverride(null);
            CommissionBoards.forget(level.getServer());
        });
    }

}
