package com.orijua.mitofus.feature.mob.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.mob.BoneLord;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

/** The Lord of the Bones' own model, with eyes that glow in the dark. Its scale sets the face at the top of his hitbox. */
public final class BoneLordRenderer extends MobRenderer<BoneLord, BoneLordModel> {
    private static final ResourceLocation TEXTURE = Mitofus.id("textures/entity/bone_lord.png");
    private static final RenderType EYES = RenderType.eyes(Mitofus.id("textures/entity/bone_lord_eyes.png"));
    private static final float SCALE = 1.1f;
    /** How far the spears and the blade reach outside his hitbox, in blocks. */
    private static final double REACH = 1.5;

    public BoneLordRenderer(EntityRendererProvider.Context context) {
        super(context, new BoneLordModel(context.bakeLayer(BoneLordModel.LAYER)), 0.7f);
        addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return EYES;
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(BoneLord entity) {
        return TEXTURE;
    }

    @Override
    protected void scale(BoneLord entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(SCALE, SCALE, SCALE);
    }

    /** Also drawn while only his spears are on screen. */
    @Override
    public boolean shouldRender(BoneLord entity, Frustum frustum, double x, double y, double z) {
        return super.shouldRender(entity, frustum, x, y, z)
                || entity.shouldRender(x, y, z) && frustum.isVisible(entity.getBoundingBoxForCulling().inflate(REACH));
    }
}
