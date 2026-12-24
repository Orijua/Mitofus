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

/** The log standing on the cutting block, at half size and split a little more with each strike. It is only drawn: the real one is an item. */
public final class CuttingBlockRenderer implements BlockEntityRenderer<CuttingBlockEntity> {
    private static final float SIZE = 0.5f;
    /** How far each strike opens the split, in blocks. */
    private static final float GAP = 0.03f;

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
        float gap = GAP * block.view().map(CuttingBlockEntity.View::strikesDone).orElse(0);
        if (gap == 0) {
            piece(log, (1 - SIZE) / 2, SIZE, pose, buffers, light, overlay);
        } else {
            piece(log, (1 - SIZE) / 2 - gap, SIZE / 2, pose, buffers, light, overlay);
            piece(log, 0.5f + gap, SIZE / 2, pose, buffers, light, overlay);
        }
    }

    /** Select planks that could not be handed over are no block: they stand there as the item they are. */
    private void leftOver(CuttingBlockEntity block, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose();
        pose.translate(0.5f, 0.5f + SIZE / 2, 0.5f);
        pose.scale(SIZE, SIZE, SIZE);
        items.renderStatic(block.log(), ItemDisplayContext.FIXED, light, overlay, pose, buffers, block.getLevel(), 0);
        pose.popPose();
    }

    private void piece(BlockState log, float x, float width, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose();
        pose.translate(x, 0.5f, (1 - SIZE) / 2);
        pose.scale(width, SIZE, SIZE);
        blocks.renderSingleBlock(log, pose, buffers, light, overlay);
        pose.popPose();
    }
}
