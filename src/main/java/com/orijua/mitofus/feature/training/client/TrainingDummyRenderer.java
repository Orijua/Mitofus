package com.orijua.mitofus.feature.training.client;

import com.orijua.mitofus.feature.training.TrainingDummy;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.resources.ResourceLocation;

/** A stand-in for the dummy's own model: the vanilla armor stand with its arms out. */
public class TrainingDummyRenderer extends LivingEntityRenderer<TrainingDummy, TrainingDummyRenderer.Model> {
    private static final ResourceLocation TEXTURE = ResourceLocation.withDefaultNamespace("textures/entity/armorstand/wood.png");

    public TrainingDummyRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(ModelLayers.ARMOR_STAND)), 0.3f);
    }

    @Override
    public ResourceLocation getTextureLocation(TrainingDummy dummy) {
        return TEXTURE;
    }

    @Override
    protected boolean shouldShowName(TrainingDummy dummy) {
        return super.shouldShowName(dummy) && (dummy.shouldShowName() || dummy.hasCustomName() && dummy == entityRenderDispatcher.crosshairPickEntity);
    }

    /** The armor stand's parts in one fixed pose. */
    public static final class Model extends HumanoidModel<TrainingDummy> {
        private static final float ARMS_OUT = 1.45f;

        private Model(net.minecraft.client.model.geom.ModelPart root) {
            super(root);
            hat.visible = false;
        }

        @Override
        public void setupAnim(TrainingDummy dummy, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
            rightArm.zRot = ARMS_OUT;
            leftArm.zRot = -ARMS_OUT;
        }
    }
}
