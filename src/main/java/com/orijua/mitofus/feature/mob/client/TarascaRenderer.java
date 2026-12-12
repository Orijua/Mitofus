package com.orijua.mitofus.feature.mob.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.mob.Tarasca;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/** La Tarasca's own Java model, drawn 1.5x so it fills its two-block hitbox. */
public final class TarascaRenderer extends MobRenderer<Tarasca, TarascaModel> {
    private static final ResourceLocation TEXTURE = Mitofus.id("textures/entity/tarasca.png");
    private static final float SCALE = 1.5f;

    public TarascaRenderer(EntityRendererProvider.Context context) {
        super(context, new TarascaModel(context.bakeLayer(TarascaModel.LAYER)), 1.6f);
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
