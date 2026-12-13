package com.orijua.mitofus.feature.board;

import com.mojang.serialization.MapCodec;
import com.orijua.mitofus.feature.quest.client.NpcQuestScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Covadonga's public commission board (own design): two posts, a board with notices and a little slate roof, taller than a
 * block so it stands out on the square. Using it opens the board's window with its commissions (see {@link CommissionBoards}).
 * A player can place one only inside a village with no board up ({@link CommissionBoards#refusal}); it then becomes the
 * village's board, and the player is told so on the action bar.
 */
public class CommissionBoardBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<CommissionBoardBlock> CODEC = simpleCodec(CommissionBoardBlock::new);
    /** Facing north: the notices look north, the posts stand east and west. */
    private static final VoxelShape NORTH_SOUTH = Shapes.or(Block.box(0, 0, 6, 3, 24, 10), Block.box(13, 0, 6, 16, 24, 10),
            Block.box(1, 8, 7, 15, 20, 9));
    private static final VoxelShape EAST_WEST = Shapes.or(Block.box(6, 0, 0, 10, 24, 3), Block.box(6, 0, 13, 10, 24, 16),
            Block.box(7, 8, 1, 9, 20, 15));

    public CommissionBoardBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        // Only inside a village with no board up: otherwise nothing is placed and the item stays in the hand.
        if (context.getLevel() instanceof ServerLevel level) {
            Optional<Component> refusal = CommissionBoards.refusal(level, context.getClickedPos());
            if (refusal.isPresent()) {
                if (context.getPlayer() != null) {
                    context.getPlayer().displayClientMessage(refusal.get(), true);
                }
                return null;
            }
        }
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (level instanceof ServerLevel server && placer instanceof Player player) {
            CommissionBoards.placedMessage(server, pos).ifPresent(message -> player.displayClientMessage(message, true));
        }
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
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? NORTH_SOUTH : EAST_WEST;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (level.isClientSide) {
            // Only runs on the client, so the client-only class is never loaded on a server.
            NpcQuestScreen.openBoard(pos);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (level instanceof ServerLevel server && !oldState.is(this)) {
            CommissionBoards.placed(server, pos);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (level instanceof ServerLevel server && !newState.is(this)) {
            CommissionBoards.removed(server, pos);
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
