package com.orijua.mitofus.feature.board;

import com.mojang.serialization.MapCodec;
import com.orijua.mitofus.feature.quest.client.NpcQuestScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Covadonga's public commission board (own design, #426): a freestanding board three blocks wide and two high, with two
 * spruce posts, a slate roof and a panel that shows the commissions posted on it ({@link #NOTICES}: none, one, two, three or
 * more). It is six blocks, like a bed or a door: the item puts all six up at once, breaking any of them takes the whole
 * board down and gives back one board, and using any of them opens the board's window. The lower centre block is the
 * board's own place ({@link #anchor}): the one {@link CommissionBoards} records. A player can place one only inside a
 * village with no board up ({@link CommissionBoards#refusal}) and where all six blocks have room; it then becomes the
 * village's board, and the player is told so on the action bar.
 */
public class CommissionBoardBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<CommissionBoardBlock> CODEC = simpleCodec(CommissionBoardBlock::new);

    /** Which third of the board, left to right as seen from in front of it. */
    public enum Column implements StringRepresentable {
        LEFT, CENTER, RIGHT;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }

        /** Steps toward the board's left, as seen from in front, from the centre column. */
        int offset() {
            return 1 - ordinal();
        }

        /** Where this column's block of {@code half} stands, for a board whose lower centre block is at {@code anchor}. */
        public BlockPos at(BlockPos anchor, Direction facing, DoubleBlockHalf half) {
            return anchor.relative(facing.getClockWise(), offset()).above(half == DoubleBlockHalf.UPPER ? 1 : 0);
        }
    }

    public static final EnumProperty<Column> COLUMN = EnumProperty.create("column", Column.class);
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    /** The commissions shown: 0 (none: gone, or waiting for the chief) to 3 (three or more). */
    public static final IntegerProperty NOTICES = IntegerProperty.create("notices", 0, 3);

    public CommissionBoardBlock(Properties properties) {
        super(properties);
        // A board of the first batches (one block, no column or half) loads as a lone centre block (see CovadongaFixtures).
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(COLUMN, Column.CENTER)
                .setValue(HALF, DoubleBlockHalf.LOWER).setValue(NOTICES, 0));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, COLUMN, HALF, NOTICES);
    }

    /** The direction of the board's left, as seen from in front of a board facing {@code facing}. */
    private static Direction left(Direction facing) {
        return facing.getClockWise();
    }

    /** Where the block of {@code column} and {@code half} stands, for a board whose lower centre block is at {@code anchor}. */
    public static BlockPos part(BlockPos anchor, Direction facing, Column column, DoubleBlockHalf half) {
        return column.at(anchor, facing, half);
    }

    /** The lower centre block of the board that the block {@code state} at {@code pos} belongs to. */
    public static BlockPos anchor(BlockState state, BlockPos pos) {
        return pos.relative(left(state.getValue(FACING)), -state.getValue(COLUMN).offset())
                .below(state.getValue(HALF) == DoubleBlockHalf.UPPER ? 1 : 0);
    }

    /** Whether {@code state} is the board's lower centre block. */
    public static boolean isAnchor(BlockState state) {
        return state.getValue(COLUMN) == Column.CENTER && state.getValue(HALF) == DoubleBlockHalf.LOWER;
    }

    /** The six blocks of a board facing {@code facing} with its lower centre block at {@code anchor}. */
    public static List<BlockPos> parts(BlockPos anchor, Direction facing) {
        List<BlockPos> parts = new ArrayList<>(6);
        for (DoubleBlockHalf half : DoubleBlockHalf.values()) {
            for (Column column : Column.values()) {
                parts.add(part(anchor, facing, column, half));
            }
        }
        return parts;
    }

    /** The state of one of the six blocks. */
    public BlockState partState(Direction facing, Column column, DoubleBlockHalf half, int notices) {
        return defaultBlockState().setValue(FACING, facing).setValue(COLUMN, column).setValue(HALF, half).setValue(NOTICES, notices);
    }

    /** Whether all six blocks of a board at {@code anchor} stand, facing the same way. */
    public static boolean whole(BlockGetter level, BlockPos anchor) {
        BlockState center = level.getBlockState(anchor);
        if (!(center.getBlock() instanceof CommissionBoardBlock) || !isAnchor(center)) {
            return false;
        }
        Direction facing = center.getValue(FACING);
        for (DoubleBlockHalf half : DoubleBlockHalf.values()) {
            for (Column column : Column.values()) {
                BlockState state = level.getBlockState(part(anchor, facing, column, half));
                if (!(state.getBlock() instanceof CommissionBoardBlock) || state.getValue(FACING) != facing
                        || state.getValue(COLUMN) != column || state.getValue(HALF) != half) {
                    return false;
                }
            }
        }
        return true;
    }

    /** Sets the notices shown on every block of the board at {@code anchor}. */
    static void showNotices(Level level, BlockPos anchor, int notices) {
        BlockState center = level.getBlockState(anchor);
        if (!(center.getBlock() instanceof CommissionBoardBlock)) {
            return;
        }
        for (BlockPos pos : parts(anchor, center.getValue(FACING))) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof CommissionBoardBlock && state.getValue(NOTICES) != notices) {
                level.setBlock(pos, state.setValue(NOTICES, notices), Block.UPDATE_CLIENTS);
            }
        }
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos anchor = context.getClickedPos();
        Direction facing = context.getHorizontalDirection().getOpposite();
        for (BlockPos pos : parts(anchor, facing)) {
            if (!level.isInWorldBounds(pos) || !level.getBlockState(pos).canBeReplaced(context)) {
                return null;
            }
        }
        for (Column column : Column.values()) {
            BlockPos below = part(anchor, facing, column, DoubleBlockHalf.LOWER).below();
            if (level.getBlockState(below).getCollisionShape(level, below).isEmpty()) {
                return null;
            }
        }
        // Only inside a village with no board up: otherwise nothing is placed and the item stays in the hand.
        if (level instanceof ServerLevel server) {
            Optional<Component> refusal = CommissionBoards.refusal(server, anchor);
            if (refusal.isPresent()) {
                if (context.getPlayer() != null) {
                    context.getPlayer().displayClientMessage(refusal.get(), true);
                }
                return null;
            }
        }
        return partState(facing, Column.CENTER, DoubleBlockHalf.LOWER, 0);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level.isClientSide) {
            return;
        }
        Direction facing = state.getValue(FACING);
        for (DoubleBlockHalf half : DoubleBlockHalf.values()) {
            for (Column column : Column.values()) {
                if (column != Column.CENTER || half != DoubleBlockHalf.LOWER) {
                    level.setBlock(part(pos, facing, column, half), partState(facing, column, half, state.getValue(NOTICES)),
                            Block.UPDATE_ALL);
                }
            }
        }
        if (level instanceof ServerLevel server && placer instanceof Player player) {
            CommissionBoards.placedMessage(server, pos).ifPresent(message -> player.displayClientMessage(message, true));
        }
    }

    /** A block whose neighbour in the board is gone goes too, so breaking one block takes the whole board down. */
    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level, BlockPos pos,
                                     BlockPos neighborPos) {
        Direction facing = state.getValue(FACING);
        int column = state.getValue(COLUMN).offset();
        int half = state.getValue(HALF) == DoubleBlockHalf.UPPER ? 1 : 0;
        int toColumn = column;
        int toHalf = half;
        if (direction == Direction.UP) {
            toHalf++;
        } else if (direction == Direction.DOWN) {
            toHalf--;
        } else if (direction == left(facing)) {
            toColumn++;
        } else if (direction == left(facing).getOpposite()) {
            toColumn--;
        } else {
            return state;
        }
        if (toColumn < -1 || toColumn > 1 || toHalf < 0 || toHalf > 1) {
            return state;
        }
        boolean partner = neighbor.getBlock() == this && neighbor.getValue(FACING) == facing
                && neighbor.getValue(COLUMN).offset() == toColumn && (neighbor.getValue(HALF) == DoubleBlockHalf.UPPER ? 1 : 0) == toHalf;
        return partner ? state : Blocks.AIR.defaultBlockState();
    }

    /** In creative, breaking a block other than the lower centre one must not drop the board from the lower centre one. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && !isAnchor(state)) {
            BlockPos anchor = anchor(state, pos);
            BlockState center = level.getBlockState(anchor);
            if (center.getBlock() == this && isAnchor(center)) {
                level.setBlock(anchor, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
                level.levelEvent(player, 2001, anchor, Block.getId(center));
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return BoardGeometry.shape(state.getValue(COLUMN), state.getValue(HALF) == DoubleBlockHalf.UPPER, state.getValue(FACING));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level.isClientSide) {
            // Only runs on the client, so the client-only class is never loaded on a server.
            NpcQuestScreen.openBoard(anchor(state, pos));
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level instanceof ServerLevel server && !oldState.is(this) && isAnchor(state)) {
            CommissionBoards.placed(server, pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (level instanceof ServerLevel server && !newState.is(this) && isAnchor(state)) {
            CommissionBoards.removed(server, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
