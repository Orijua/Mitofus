package com.orijua.mitofus.feature.mob.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.mob.CovadongaBandit;
import net.minecraft.client.model.IllagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.IllagerRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.ResourceLocation;

/**
 * The camp bandit: the vanilla vindicator's model and axe with his own texture. While he winds up a strike, both arms
 * hold the axe high over his head, so the warning reads from the pose alone (#437).
 */
public final class CovadongaBanditRenderer extends IllagerRenderer<CovadongaBandit> {
    private static final ResourceLocation TEXTURE = Mitofus.id("textures/entity/covadonga_bandit.png");

    public CovadongaBanditRenderer(EntityRendererProvider.Context context) {
        super(context, new Model(context.bakeLayer(ModelLayers.VINDICATOR)), 0.5f);
        addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()) {
            @Override
            public void render(PoseStack pose, MultiBufferSource buffers, int light, CovadongaBandit bandit, float limbSwing,
                               float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
                if (bandit.isAggressive()) {
                    super.render(pose, buffers, light, bandit, limbSwing, limbSwingAmount, partialTick, ageInTicks, netHeadYaw, headPitch);
                }
            }
        });
    }

    @Override
    public ResourceLocation getTextureLocation(CovadongaBandit bandit) {
        return TEXTURE;
    }

    /** The illager model with the overhead wind-up pose. */
    static final class Model extends IllagerModel<CovadongaBandit> {
        /** Arms raised just past straight up, the axe head behind the head. */
        private static final float RAISED = -2.9f;
        private final ModelPart rightArm;
        private final ModelPart leftArm;

        Model(ModelPart root) {
            super(root);
            rightArm = root.getChild("right_arm");
            leftArm = root.getChild("left_arm");
        }

        @Override
        public void setupAnim(CovadongaBandit bandit, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw,
                              float headPitch) {
            super.setupAnim(bandit, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);
            if (bandit.isWindingUp()) {
                rightArm.xRot = RAISED;
                rightArm.yRot = -0.15f;
                rightArm.zRot = 0.0f;
                leftArm.xRot = RAISED;
                leftArm.yRot = 0.15f;
                leftArm.zRot = 0.0f;
            }
        }
    }
}
