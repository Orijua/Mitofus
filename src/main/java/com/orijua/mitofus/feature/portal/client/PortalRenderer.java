package com.orijua.mitofus.feature.portal.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.portal.PortalBlock;
import com.orijua.mitofus.feature.portal.PortalBlockEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;

/** Each block draws its part of one whirl stretched over the whole opening. It glows and shows from both sides. */
public final class PortalRenderer implements BlockEntityRenderer<PortalBlockEntity> {
    private static final ResourceLocation TEXTURE = Mitofus.id("textures/entity/portal_whirl.png");
    private static final int COLUMNS = 8;
    private static final int ROWS = 3;
    private static final int TICKS_PER_FRAME = 2;

    public PortalRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(PortalBlockEntity portal, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (portal.getLevel() == null) {
            return;
        }
        PortalBlockEntity.Sheet sheet = portal.sheet();
        int frame = (int) (portal.getLevel().getGameTime() / TICKS_PER_FRAME % (COLUMNS * ROWS));
        float u0 = (frame % COLUMNS + (float) -sheet.left() / sheet.width()) / COLUMNS;
        float u1 = u0 + 1f / sheet.width() / COLUMNS;
        float v0 = (frame / COLUMNS + (float) sheet.top() / sheet.height()) / ROWS;
        float v1 = v0 + 1f / sheet.height() / ROWS;
        boolean acrossX = portal.getBlockState().getValue(PortalBlock.AXIS) == Direction.Axis.X;
        VertexConsumer buffer = buffers.getBuffer(RenderType.entityTranslucentEmissive(TEXTURE));
        corner(buffer, pose.last(), acrossX, 0, 0, u0, v1);
        corner(buffer, pose.last(), acrossX, 1, 0, u1, v1);
        corner(buffer, pose.last(), acrossX, 1, 1, u1, v0);
        corner(buffer, pose.last(), acrossX, 0, 1, u0, v0);
    }

    private static void corner(VertexConsumer buffer, PoseStack.Pose pose, boolean acrossX, float across, float up, float u, float v) {
        buffer.addVertex(pose, acrossX ? across : 0.5f, up, acrossX ? 0.5f : across).setColor(255, 255, 255, 235).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }

    @Override
    public int getViewDistance() {
        return 128;
    }
}
