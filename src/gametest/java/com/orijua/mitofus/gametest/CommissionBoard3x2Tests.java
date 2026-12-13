package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.board.BoardState;
import com.orijua.mitofus.feature.board.CommissionBoardBlock;
import com.orijua.mitofus.feature.board.CommissionBoards;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.feature.world.Covadonga;
import com.orijua.mitofus.feature.world.CovadongaFixtures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

import static com.orijua.mitofus.gametest.BoardTestSupport.anchor;
import static com.orijua.mitofus.gametest.BoardTestSupport.boardAt;
import static com.orijua.mitofus.gametest.BoardTestSupport.leave;
import static com.orijua.mitofus.gametest.BoardTestSupport.place;
import static com.orijua.mitofus.gametest.BoardTestSupport.recorded;
import static com.orijua.mitofus.gametest.BoardTestSupport.village;

/**
 * The 3x2 commission board (#426): six blocks put up and taken down together, every one opening the board, its notices, and a
 * one-block board of the first batches replaced by it. Each test that touches the board record runs in a batch of its own.
 */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class CommissionBoard3x2Tests {
    private CommissionBoard3x2Tests() {
    }

    /** One board from the hand puts up all six blocks, facing the player; every block leads to the board's own place. */
    @GameTest(template = TestSupport.EMPTY, batch = "board_3x2_1")
    public static void oneBoardPutsUpSixBlocks(GameTestHelper helper) {
        village(helper);
        try {
            ServerLevel level = helper.getLevel();
            ServerPlayer player = TestSupport.fakePlayer(helper);
            helper.assertTrue(place(helper, player, 8, 1), "placed, one item used");
            BlockPos anchor = anchor(helper, 8, 1);
            helper.assertTrue(boardAt(helper, 8, 1), "all six blocks");
            helper.assertTrue(level.getBlockState(anchor).getValue(CommissionBoardBlock.FACING) == Direction.NORTH, "facing the player");
            for (BlockPos part : CommissionBoardBlock.parts(anchor, Direction.NORTH)) {
                BlockState state = level.getBlockState(part);
                helper.assertTrue(state.is(ModBlocks.COMMISSION_BOARD.get()), "a board block at " + part);
                helper.assertTrue(CommissionBoardBlock.anchor(state, part).equals(anchor), "every block opens the same board");
            }
            helper.assertTrue(anchor.equals(recorded(helper)), "the lower centre block is on record");
            player.moveTo(anchor.getX() + 0.5, anchor.getY(), anchor.getZ() - 2.5);
            helper.assertTrue(QuestService.atBoard(player, anchor), "within reach of the board");
        } finally {
            leave(helper);
        }
        helper.succeed();
    }

    /** One of the six places taken: nothing is placed and the item stays in the hand. */
    @GameTest(template = TestSupport.EMPTY, batch = "board_3x2_2")
    public static void noRoomForOneBlockRefusesTheBoard(GameTestHelper helper) {
        village(helper);
        try {
            ServerLevel level = helper.getLevel();
            ServerPlayer player = TestSupport.fakePlayer(helper);
            BlockPos upperLeft = CommissionBoardBlock.part(anchor(helper, 8, 1), Direction.NORTH, CommissionBoardBlock.Column.LEFT,
                    DoubleBlockHalf.UPPER);
            level.setBlockAndUpdate(upperLeft, Blocks.HAY_BLOCK.defaultBlockState());
            helper.assertFalse(place(helper, player, 8, 1), "refused, the item kept");
            helper.assertFalse(level.getBlockState(anchor(helper, 8, 1)).is(ModBlocks.COMMISSION_BOARD.get()), "nothing placed");
            helper.assertTrue(level.getBlockState(upperLeft).is(Blocks.HAY_BLOCK), "the hay stays");
            helper.assertTrue(CommissionBoards.state(level.getServer()) == BoardState.NONE, "no board on record");
        } finally {
            leave(helper);
        }
        helper.succeed();
    }

    /** Breaking an upper corner takes the whole board down and gives back one board; the record says it is gone. */
    @GameTest(template = TestSupport.EMPTY, batch = "board_3x2_3")
    public static void breakingOneBlockTakesTheBoardDown(GameTestHelper helper) {
        village(helper);
        try {
            ServerLevel level = helper.getLevel();
            helper.assertTrue(place(helper, TestSupport.fakePlayer(helper), 8, 1), "placed");
            BlockPos anchor = anchor(helper, 8, 1);
            level.destroyBlock(CommissionBoardBlock.part(anchor, Direction.NORTH, CommissionBoardBlock.Column.RIGHT, DoubleBlockHalf.UPPER),
                    true);
            for (BlockPos part : CommissionBoardBlock.parts(anchor, Direction.NORTH)) {
                helper.assertFalse(level.getBlockState(part).is(ModBlocks.COMMISSION_BOARD.get()), "gone at " + part);
            }
            AABB around = new AABB(anchor).inflate(3);
            int boards = level.getEntitiesOfClass(ItemEntity.class, around, item -> item.getItem().is(ModItems.COMMISSION_BOARD.get()))
                    .stream().mapToInt(item -> item.getItem().getCount()).sum();
            helper.assertTrue(boards == 1, "one board back, not six: " + boards);
            helper.assertTrue(CommissionBoards.state(level.getServer()) == BoardState.GONE, "recorded as gone");
        } finally {
            leave(helper);
        }
        helper.succeed();
    }

    /** No notices while the board waits for the chief; once posted, one per commission (two today) on every block. */
    @GameTest(template = TestSupport.EMPTY, batch = "board_3x2_4")
    public static void theBoardShowsItsNotices(GameTestHelper helper) {
        village(helper);
        try {
            ServerLevel level = helper.getLevel();
            helper.assertTrue(place(helper, TestSupport.fakePlayer(helper), 8, 1), "placed");
            BlockPos anchor = anchor(helper, 8, 1);
            helper.assertTrue(CommissionBoards.state(level.getServer()) == BoardState.WAITING, "waiting");
            helper.assertTrue(notices(level, anchor).stream().allMatch(n -> n == 0), "empty while waiting");
            CommissionBoards.post(level.getServer());
            helper.assertTrue(notices(level, anchor).stream().allMatch(n -> n == 2), "two notices on every block: " + notices(level, anchor));
        } finally {
            leave(helper);
        }
        helper.succeed();
    }

    private static List<Integer> notices(ServerLevel level, BlockPos anchor) {
        return CommissionBoardBlock.parts(anchor, Direction.NORTH).stream()
                .map(part -> level.getBlockState(part).getValue(CommissionBoardBlock.NOTICES)).toList();
    }

    /** A one-block board of the first batches at the square's first spot becomes the 3x2 board on that same spot. */
    @GameTest(template = Covadonga.PLAZA, batch = "board_3x2_5")
    public static void anOldBoardIsReplacedByTheNewOne(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CommissionBoards.forget(level.getServer());
        BlockPos origin = helper.absolutePos(new BlockPos(0, 1, 0));
        BlockPos first = CovadongaFixtures.world(new BlockPos(13, 1, 4), origin, Rotation.NONE);
        try {
            level.setBlockAndUpdate(first, ModBlocks.COMMISSION_BOARD.get().defaultBlockState().setValue(CommissionBoardBlock.FACING, Direction.WEST));
            CommissionBoards.record(level, first);
            helper.assertFalse(CommissionBoardBlock.whole(level, first), "an old one-block board");
            CovadongaFixtures.upgradeOldBoard(level, origin, Rotation.NONE);
            helper.assertTrue(CommissionBoardBlock.whole(level, first), "the 3x2 board on the same spot");
            helper.assertTrue(first.equals(CommissionBoards.board(level.getServer()).map(at -> at.pos()).orElse(null)), "on record");
            helper.assertTrue(CommissionBoards.state(level.getServer()) == BoardState.STANDING, "with its commissions");
            CovadongaFixtures.upgradeOldBoard(level, origin, Rotation.NONE);
            helper.assertTrue(CommissionBoardBlock.whole(level, first), "a whole board is left alone");
        } finally {
            CommissionBoards.forget(level.getServer());
        }
        helper.succeed();
    }

    /** With no room for the 3x2 board on the square, the old board is taken down and the chief keeps the commissions. */
    @GameTest(template = Covadonga.PLAZA, batch = "board_3x2_6")
    public static void anOldBoardWithNoRoomIsTakenDown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        CommissionBoards.forget(level.getServer());
        BlockPos origin = helper.absolutePos(new BlockPos(0, 1, 0));
        BlockPos first = CovadongaFixtures.world(new BlockPos(13, 1, 4), origin, Rotation.NONE);
        try {
            // Every spot blocked by its upper centre block, which the old board does not free.
            for (List<CovadongaFixtures.Part> parts : CovadongaFixtures.all().getFirst().candidates()) {
                level.setBlockAndUpdate(CovadongaFixtures.world(parts.get(3).local(), origin, Rotation.NONE), Blocks.HAY_BLOCK.defaultBlockState());
            }
            level.setBlockAndUpdate(first, ModBlocks.COMMISSION_BOARD.get().defaultBlockState().setValue(CommissionBoardBlock.FACING, Direction.WEST));
            CommissionBoards.record(level, first);
            CovadongaFixtures.upgradeOldBoard(level, origin, Rotation.NONE);
            helper.assertFalse(level.getBlockState(first).is(ModBlocks.COMMISSION_BOARD.get()), "the old board is taken down");
            helper.assertTrue(CommissionBoards.state(level.getServer()) == BoardState.GONE, "the chief keeps the commissions");
        } finally {
            CommissionBoards.forget(level.getServer());
        }
        helper.succeed();
    }
}
