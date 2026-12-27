package com.orijua.mitofus.feature.world;

import com.orijua.mitofus.core.config.CuelebreBalance;
import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.feature.mob.Cuelebre;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * A plain place to try the {@link Cuelebre}: a flat floor, its heap in the middle and four gaps between two pillars each, with a
 * yellow floor. Only an operator command builds it; nothing in the world does.
 */
public final class CuelebreArena {
    /** The floor goes this many blocks each way from the middle, and this many blocks over it are cleared. */
    public static final int HALF = 14;
    public static final int CLEAR = 7;
    private static final int PILLAR_WIDTH = 3;

    private CuelebreArena() {
    }

    /**
     * Whether it fits with its middle at {@code heap}: inside the world's height and with nothing of a village under it.
     */
    public static boolean fits(ServerLevel level, BlockPos heap) {
        if (level.isOutsideBuildHeight(heap.below()) || level.isOutsideBuildHeight(heap.above(CLEAR))) {
            return false;
        }
        return BlockPos.betweenClosedStream(heap.offset(-HALF, 0, -HALF), heap.offset(HALF, 0, HALF))
                .noneMatch(pos -> com.orijua.mitofus.feature.board.BoardVillages.at(level, pos).isPresent());
    }

    /** Builds it over whatever is there, in place of an earlier one, and wakes a Cuélebre on the heap. */
    public static Cuelebre build(ServerLevel level, BlockPos heap) {
        AABB whole = new AABB(heap).inflate(HALF);
        level.getEntitiesOfClass(Cuelebre.class, whole).forEach(Cuelebre::discard);
        CuelebreBalance.Gaps gaps = CuelebreBalance.current().gaps();
        for (int x = -HALF; x < HALF; x++) {
            for (int z = -HALF; z < HALF; z++) {
                boolean edge = x == -HALF || z == -HALF || x == HALF - 1 || z == HALF - 1;
                put(level, heap.offset(x, -1, z), edge ? Blocks.POLISHED_ANDESITE : Blocks.SMOOTH_STONE);
                for (int y = 0; y < CLEAR; y++) {
                    put(level, heap.offset(x, y, z), heapBlock(x, y, z) ? ModBlocks.CUELEBRE_GOLD.get() : Blocks.AIR);
                }
            }
        }
        int middle = (int) Math.round(gaps.distance());
        int half = Math.max(1, (int) Math.round(gaps.width() / 2));
        for (Direction out : Direction.Plane.HORIZONTAL) {
            for (int along = middle - 1; along <= middle; along++) {
                for (int across = -half - PILLAR_WIDTH; across < half + PILLAR_WIDTH; across++) {
                    BlockPos floor = at(heap, out, along, across).below();
                    if (across >= -half && across < half) {
                        put(level, floor, Blocks.YELLOW_CONCRETE);
                        continue;
                    }
                    for (int y = 1; y <= (int) gaps.height(); y++) {
                        put(level, floor.above(y), y == (int) gaps.height() ? Blocks.SEA_LANTERN : Blocks.STONE_BRICKS);
                    }
                }
            }
        }
        Cuelebre boss = ModEntities.CUELEBRE.get().create(level);
        boss.settle(heap);
        level.addFreshEntity(boss);
        return boss;
    }

    /** Two steps of gold: four by four without its corners, and two by two on top. */
    private static boolean heapBlock(int x, int y, int z) {
        boolean outerX = x == -2 || x == 1;
        boolean outerZ = z == -2 || z == 1;
        return switch (y) {
            case 0 -> x >= -2 && x <= 1 && z >= -2 && z <= 1 && !(outerX && outerZ);
            case 1 -> x >= -1 && x <= 0 && z >= -1 && z <= 0;
            default -> false;
        };
    }

    /** The block {@code along} blocks out from the middle and {@code across} to the side; the middle is a corner between blocks. */
    private static BlockPos at(BlockPos heap, Direction out, int along, int across) {
        int outward = out.getAxisDirection() == Direction.AxisDirection.POSITIVE ? along : -along - 1;
        return out.getAxis() == Direction.Axis.X ? heap.offset(outward, 0, across) : heap.offset(across, 0, outward);
    }

    private static void put(ServerLevel level, BlockPos pos, Block block) {
        BlockState state = block.defaultBlockState();
        if (level.getBlockState(pos) != state) {
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }
    }
}
