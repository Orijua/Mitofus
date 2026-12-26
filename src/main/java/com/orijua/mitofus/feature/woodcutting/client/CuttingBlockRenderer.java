package com.orijua.mitofus.feature.woodcutting.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.orijua.mitofus.feature.woodcutting.CuttingBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/**
 * The log standing on the cutting block, at half size: whole, in two halves after the first strike and in four quarters after the second.
 * It is only drawn: the real one is an item.
 */
public final class CuttingBlockRenderer implements BlockEntityRenderer<CuttingBlockEntity> {
    private static final float SIZE = 0.5f;
    /** How far each strike moves the pieces from the middle, in blocks. */
    private static final float GAP = 0.03f;

    /** One piece of the log, seen from above: its corner and its size, in blocks. */
    record Piece(float x, float z, float width, float depth) {
    }

    private final BlockRenderDispatcher blocks;
    private final ItemRenderer items;

    public CuttingBlockRenderer(BlockEntityRendererProvider.Context context) {
        blocks = context.getBlockRenderDispatcher();
        items = context.getItemRenderer();
    }

    @Override
    public void render(CuttingBlockEntity block, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (!(block.log().getItem() instanceof BlockItem item)) {
            if (!block.log().isEmpty()) {
                leftOver(block, pose, buffers, light, overlay);
            }
            return;
        }
        BlockState log = item.getBlock().defaultBlockState();
        for (Piece piece : pieces(block.view().map(CuttingBlockEntity.View::strikesDone).orElse(0))) {
            piece(log, piece, pose, buffers, light, overlay);
        }
    }

    /** The pieces the log is in after {@code strikes} strikes. A cut set to more than three strikes stays in quarters until the last. */
    static List<Piece> pieces(int strikes) {
        float start = (1 - SIZE) / 2;
        float half = SIZE / 2;
        if (strikes <= 0) {
            return List.of(new Piece(start, start, SIZE, SIZE));
        }
        if (strikes == 1) {
            return List.of(new Piece(start - GAP, start, half, SIZE), new Piece(0.5f + GAP, start, half, SIZE));
        }
        float near = start - 2 * GAP;
        float far = 0.5f + 2 * GAP;
        return List.of(new Piece(near, near, half, half), new Piece(far, near, half, half),
                new Piece(near, far, half, half), new Piece(far, far, half, half));
    }

    /** Ranked planks that could not be handed over are no block: they stand there as the item they are. */
    private void leftOver(CuttingBlockEntity block, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose();
        pose.translate(0.5f, 0.5f + SIZE / 2, 0.5f);
        pose.scale(SIZE, SIZE, SIZE);
        items.renderStatic(block.log(), ItemDisplayContext.FIXED, light, overlay, pose, buffers, block.getLevel(), 0);
        pose.popPose();
    }

    private void piece(BlockState log, Piece piece, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose();
        pose.translate(piece.x(), 0.5f, piece.z());
        pose.scale(piece.width(), SIZE, piece.depth());
        blocks.renderSingleBlock(log, pose, buffers, light, overlay);
        pose.popPose();
    }
}
