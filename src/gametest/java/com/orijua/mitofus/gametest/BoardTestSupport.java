package com.orijua.mitofus.gametest;

import com.orijua.mitofus.core.config.CovadongaBalance;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.board.BoardVillages;
import com.orijua.mitofus.feature.board.CommissionBoardBlock;
import com.orijua.mitofus.feature.board.CommissionBoards;
import com.orijua.mitofus.feature.npc.VillageChiefNpc;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

/**
 * A test village for the 3x2 commission board (#426), east of an empty test's walled area: a stone floor at x 4 to 18 and
 * z 0 to 2, with Covadonga's bounds at x 4 to 12 plus a margin of 2 (so a board centred at x 13 is inside, at x 17 outside).
 * A board placed by the test player (looking south) faces north and spans x - 1 to x + 1 at its z.
 */
final class BoardTestSupport {
    static final int MARGIN = 2;

    private BoardTestSupport() {
    }

    /** Lays the floor, makes the area Covadonga and forgets any board. */
    static void village(GameTestHelper helper) {
        for (int x = 4; x <= 18; x++) {
            for (int z = 0; z <= 2; z++) {
                helper.getLevel().setBlockAndUpdate(helper.absolutePos(new BlockPos(x, 0, z)), Blocks.STONE.defaultBlockState());
            }
        }
        forceChunks(helper, true);
        BoardVillages.testArea(BoundingBox.fromCorners(helper.absolutePos(new BlockPos(4, 0, 0)), helper.absolutePos(new BlockPos(12, 4, 2))));
        CovadongaBalance base = CovadongaBalance.DEFAULT;
        CovadongaBalance.testOverride(new CovadongaBalance(base.walkPauseSeconds(), base.walkMaxSeconds(), base.walkLeashBlocks(),
                base.walkSpeed(), base.fixtureRadiusBlocks(), base.stuck(), base.posting(), MARGIN, base.camp(), base.explorer()));
        CommissionBoards.forget(helper.getLevel().getServer());
    }

    /** Puts everything back: no test village, the shipped numbers, no board. */
    static void leave(GameTestHelper helper) {
        forceChunks(helper, false);
        BoardVillages.testArea(null);
        CovadongaBalance.testOverride(null);
        CommissionBoards.forget(helper.getLevel().getServer());
    }

    /**
     * Keeps the floor's chunks ticking: the test framework only keeps the template's, and an entity out on the floor in another
     * chunk may stop ticking while the server lags.
     */
    private static void forceChunks(GameTestHelper helper, boolean force) {
        BlockPos from = helper.absolutePos(new BlockPos(4, 0, 0));
        BlockPos to = helper.absolutePos(new BlockPos(18, 0, 2));
        for (int x = Math.min(from.getX(), to.getX()) >> 4; x <= Math.max(from.getX(), to.getX()) >> 4; x++) {
            for (int z = Math.min(from.getZ(), to.getZ()) >> 4; z <= Math.max(from.getZ(), to.getZ()) >> 4; z++) {
                helper.getLevel().setChunkForced(x, z, force);
                if (force) {
                    waitUntilTicking(helper, new ChunkPos(x, z));
                }
            }
        }
    }

    /**
     * Runs the server's chunk work until entities in {@code chunk} tick. Forcing a chunk only asks for it: it gets ready in real
     * time while the test's ticks fly by, so a chief there stood still for part of the test, or all of it on a slow machine.
     */
    static void waitUntilTicking(GameTestHelper helper, ChunkPos chunk) {
        ServerLevel level = helper.getLevel();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(20);
        while (!level.isPositionEntityTicking(chunk.getWorldPosition())) {
            helper.assertTrue(System.nanoTime() < deadline, "chunk " + chunk + " ticks its entities");
            if (!level.getChunkSource().pollTask()) {
                LockSupport.parkNanos(100_000);
            }
        }
    }

    /** The chief, standing on the test village's floor. */
    static VillageChiefNpc chief(GameTestHelper helper, int x, int z) {
        return helper.spawn(ModEntities.VILLAGE_CHIEF.get(), x, 1, z);
    }

    /** {@code player} places a board from their hand, its lower centre at ({@code x}, 1, {@code z}); whether the item was used. */
    static boolean place(GameTestHelper helper, ServerPlayer player, int x, int z) {
        BlockPos floor = helper.absolutePos(new BlockPos(x, 0, z));
        ItemStack stack = new ItemStack(ModItems.COMMISSION_BOARD.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(floor).add(0, 0.5, 0), Direction.UP, floor, false);
        stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        return player.getMainHandItem().isEmpty();
    }

    /** The lower centre block at ({@code x}, 1, {@code z}). */
    static BlockPos anchor(GameTestHelper helper, int x, int z) {
        return helper.absolutePos(new BlockPos(x, 1, z));
    }

    /** Whether a whole board stands with its lower centre at ({@code x}, 1, {@code z}). */
    static boolean boardAt(GameTestHelper helper, int x, int z) {
        return CommissionBoardBlock.whole(helper.getLevel(), anchor(helper, x, z));
    }

    /** Where Covadonga's board stands on record, or null. */
    static BlockPos recorded(GameTestHelper helper) {
        return CommissionBoards.board(helper.getLevel().getServer()).map(GlobalPos::pos).orElse(null);
    }
}
