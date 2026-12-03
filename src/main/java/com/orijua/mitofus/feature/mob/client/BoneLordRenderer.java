package com.orijua.mitofus.feature.mob.client;

import com.orijua.mitofus.Mitofus;
import com.mojang.blaze3d.vertex.PoseStack;
import com.orijua.mitofus.feature.mob.BoneLord;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.SkeletonRenderer;
import net.minecraft.resources.ResourceLocation;

/** The vanilla wither skeleton's model and armor layers with the Bone Lord's own texture, drawn 1.2x like it. */
public final class BoneLordRenderer extends SkeletonRenderer<BoneLord> {
    private static final ResourceLocation TEXTURE = Mitofus.id("textures/entity/bone_lord.png");

    public BoneLordRenderer(EntityRendererProvider.Context context) {
        super(context, ModelLayers.WITHER_SKELETON, ModelLayers.WITHER_SKELETON_INNER_ARMOR, ModelLayers.WITHER_SKELETON_OUTER_ARMOR);
    }

    @Override
    public ResourceLocation getTextureLocation(BoneLord entity) {
        return TEXTURE;
    }

    @Override
    protected void scale(BoneLord entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(1.2f, 1.2f, 1.2f);
    }
}
