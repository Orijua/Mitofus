package com.orijua.mitofus.feature.woodcutting;

import com.mojang.serialization.MapCodec;
import com.orijua.mitofus.core.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import javax.annotation.Nullable;

/** The woodcutter's cutting block: a log goes on it and an axe cuts it into planks, by hand ({@link CuttingBlockEntity}). */
public class CuttingBlock extends BaseEntityBlock {
    public static final MapCodec<CuttingBlock> CODEC = simpleCodec(CuttingBlock::new);
    private static final VoxelShape BASE = Block.box(1, 0, 1, 15, 8, 15);
    /** With a log on it, so that pointing at the log is pointing at the block. The log stops nobody. */
    private static final VoxelShape LOADED = Shapes.or(BASE, Block.box(4, 8, 4, 12, 16, 12));

    public CuttingBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return level.getBlockEntity(pos) instanceof CuttingBlockEntity block && !block.log().isEmpty() ? LOADED : BASE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return BASE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CuttingBlockEntity(pos, state);
    }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, ModBlockEntities.CUTTING_BLOCK.get(), (l, pos, s, block) -> block.tick());
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                              BlockHitResult hit) {
        return hand == InteractionHand.MAIN_HAND && !stack.isEmpty() && level.getBlockEntity(pos) instanceof CuttingBlockEntity block
                ? block.use(player, stack) : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    /** Bare hands take the log back. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !(level.getBlockEntity(pos) instanceof CuttingBlockEntity block) || block.log().isEmpty()) {
            return InteractionResult.PASS;
        }
        block.takeBack(player);
        return InteractionResult.CONSUME;
    }

    /** Whatever takes the block away, the log on it comes out, once. */
    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean movedByPiston) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof CuttingBlockEntity block) {
            // Not popResource: with the drops of blocks turned off, that would lose what a container holds.
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), block.removeLog());
        }
        super.onRemove(state, level, pos, newState, movedByPiston);
    }
}
