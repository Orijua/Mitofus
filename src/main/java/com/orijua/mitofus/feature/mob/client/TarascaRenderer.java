package com.orijua.mitofus.feature.mob.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.mob.Tarasca;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

/** La Tarasca's own Java model, drawn 1.5x so her shell fills the two-block hitbox, with eyes that glow in the dark. */
public final class TarascaRenderer extends MobRenderer<Tarasca, TarascaModel> {
    private static final ResourceLocation TEXTURE = Mitofus.id("textures/entity/tarasca.png");
    private static final RenderType EYES = RenderType.eyes(Mitofus.id("textures/entity/tarasca_eyes.png"));
    private static final float SCALE = 1.5f;
    /** How far horns, head and tail reach out of the hitbox, in blocks. */
    private static final double REACH = 2.0;

    public TarascaRenderer(EntityRendererProvider.Context context) {
        super(context, new TarascaModel(context.bakeLayer(TarascaModel.LAYER)), 1.6f);
        addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return EYES;
            }
        });
    }

    /** Also drawn while only the head or the tail, outside the hitbox, is on screen. */
    @Override
    public boolean shouldRender(Tarasca entity, Frustum frustum, double cameraX, double cameraY, double cameraZ) {
        return super.shouldRender(entity, frustum, cameraX, cameraY, cameraZ)
                || entity.shouldRender(cameraX, cameraY, cameraZ) && frustum.isVisible(entity.getBoundingBox().inflate(REACH));
    }

    @Override
    public ResourceLocation getTextureLocation(Tarasca entity) {
        return TEXTURE;
    }

    @Override
    protected void scale(Tarasca entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(SCALE, SCALE, SCALE);
    }
}
