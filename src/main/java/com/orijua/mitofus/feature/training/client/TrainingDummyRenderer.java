package com.orijua.mitofus.feature.training.client;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.training.TrainingDummy;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;

public final class TrainingDummyRenderer extends LivingEntityRenderer<TrainingDummy, TrainingDummyModel> {
    private static final ResourceLocation TEXTURE = Mitofus.id("textures/entity/training_dummy.png");

    public TrainingDummyRenderer(EntityRendererProvider.Context context) {
        super(context, new TrainingDummyModel(context.bakeLayer(TrainingDummyModel.LAYER)), 0.3f);
    }

    @Override
    public ResourceLocation getTextureLocation(TrainingDummy dummy) {
        return TEXTURE;
    }

    @Override
    protected boolean shouldShowName(TrainingDummy dummy) {
        return super.shouldShowName(dummy) && (dummy.shouldShowName() || dummy.hasCustomName() && dummy == entityRenderDispatcher.crosshairPickEntity);
    }
}
