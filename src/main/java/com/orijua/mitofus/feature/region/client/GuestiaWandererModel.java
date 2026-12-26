package com.orijua.mitofus.feature.region.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.region.GuestiaWanderer;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

/** Moves the Güestia Wanderer: it floats with its shroud trailing behind, its flame flickers, and it strikes with the burning bone. */
public final class GuestiaWandererModel extends HierarchicalModel<GuestiaWanderer> implements ArmedModel {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Mitofus.id("guestia_wanderer"), "main");

    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart trunk;
    private final ModelPart head;
    private final ModelPart armL;
    private final ModelPart armR;
    private final ModelPart foreL;
    private final ModelPart foreR;
    private final ModelPart torch;
    private final ModelPart flame0;
    private final ModelPart flame1;
    private final ModelPart skirtA;
    private final ModelPart skirtB;
    private final ModelPart skirtC;
    /** 0 calm, 1 after a prey. */
    private float hunt;

    public GuestiaWandererModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        trunk = body.getChild("trunk");
        head = trunk.getChild("head");
        armL = trunk.getChild("armL");
        armR = trunk.getChild("armR");
        foreL = armL.getChild("foreL");
        foreR = armR.getChild("foreR");
        torch = foreR.getChild("handR").getChild("torch");
        flame0 = torch.getChild("flame0");
        flame1 = flame0.getChild("flame1");
        skirtA = trunk.getChild("skirtA");
        skirtB = skirtA.getChild("skirtB");
        skirtC = skirtB.getChild("skirtC");
    }

    public static LayerDefinition createLayer() {
        return GuestiaWandererMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    /** The free hand, whichever arm is asked for: the other one always holds the burning bone. */
    @Override
    public void translateToHand(HumanoidArm side, PoseStack pose) {
        body.translateAndRotate(pose);
        trunk.translateAndRotate(pose);
        armL.translateAndRotate(pose);
        foreL.translateAndRotate(pose);
        pose.translate(0.0f, -0.2f, 0.0f);
    }

    @Override
    public void prepareMobModel(GuestiaWanderer mob, float swing, float amount, float partialTick) {
        hunt = mob.huntAmount(partialTick);
    }

    @Override
    public void setupAnim(GuestiaWanderer mob, float swing, float amount, float age, float headYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float move = Math.min(amount, 1.0f);
        float slow = age * 0.09f;
        // Calm, it hangs its head; it always sways a little.
        head.yRot += Mth.clamp(headYaw, -50, 50) * Mth.DEG_TO_RAD;
        head.xRot += Mth.clamp(headPitch, -25, 30) * Mth.DEG_TO_RAD + (1.0f - hunt) * 0.16f;
        head.zRot += Mth.sin(slow * 0.6f) * 0.04f;
        // Floats: it leans into its way and the shroud trails behind.
        body.y += -1.2f + Mth.sin(slow) * 0.9f;
        trunk.xRot += move * 0.2f;
        skirtA.xRot += move * 0.18f + Mth.sin(slow - 0.6f) * 0.03f;
        skirtB.xRot += move * 0.3f + Mth.sin(slow - 1.3f) * 0.06f;
        skirtC.xRot += move * 0.4f + Mth.sin(slow - 2.0f) * 0.1f;
        skirtB.zRot += Mth.sin(slow * 0.8f) * 0.05f;
        skirtC.zRot += Mth.sin(slow * 0.8f - 0.8f) * 0.09f;
        // Hunting, the free hand reaches for its prey.
        armL.xRot += Mth.sin(slow - 0.5f) * 0.05f - hunt * 0.95f;
        armL.yRot += hunt * 0.12f;
        foreL.xRot -= hunt * 0.15f;
        armR.xRot += Mth.sin(slow + 1.0f) * 0.03f;
        // Blow: the bone goes up over its head and comes down on the prey.
        if (attackTime > 0) {
            float up = Mth.sin(Mth.clamp(attackTime / 0.45f, 0, 1) * Mth.HALF_PI) * (1 - Mth.clamp((attackTime - 0.45f) / 0.2f, 0, 1));
            float down = Mth.sin(Mth.clamp((attackTime - 0.4f) / 0.6f, 0, 1) * Mth.PI);
            armR.xRot -= up * 1.9f + down * 0.9f;
            foreR.xRot += up * 0.35f + down * 0.75f;
            torch.xRot += up * 1.0f + down * 1.3f;
            trunk.yRot -= up * 0.2f - down * 0.25f;
            trunk.xRot += down * 0.18f - up * 0.12f;
        }
        // The flame is never still and the way blows it back.
        flame0.yScale = 1.0f + Mth.sin(age * 0.9f) * 0.12f + Mth.sin(age * 0.37f) * 0.1f;
        flame0.xRot -= move * 0.25f;
        flame1.xRot += Mth.sin(age * 0.53f) * 0.1f - move * 0.3f;
        flame1.zRot += Mth.sin(age * 0.71f) * 0.16f;
    }
}
