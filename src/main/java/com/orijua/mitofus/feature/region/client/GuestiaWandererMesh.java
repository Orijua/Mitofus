package com.orijua.mitofus.feature.region.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * The Güestia Wanderer's shape, written by the art generator together with its texture.
 * Do not edit by hand: change the generator. {@link GuestiaWandererModel} moves it.
 */
final class GuestiaWandererMesh {
    private GuestiaWandererMesh() {
    }

    static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        PartDefinition trunk = body.addOrReplaceChild("trunk", CubeListBuilder.create().texOffs(64, 0).addBox(-4.0f, 0.0f, -2.5f, 8, 10, 5),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, 0.05f, 0.0f, 0.0f));
        PartDefinition head = trunk.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0f, -10.0f, -4.0f, 8, 10, 8),
                PartPose.offsetAndRotation(0.0f, 1.0f, -0.6f, 0.12f, 0.0f, 0.0f));
        head.addOrReplaceChild("browVL", CubeListBuilder.create().texOffs(54, 37).addBox(-1.5f, -0.5f, -0.5f, 3, 1, 1),
                PartPose.offsetAndRotation(2.0f, -7.0f, -4.0f, 0.1f, 0.0f, 0.16f));
        head.addOrReplaceChild("browVR", CubeListBuilder.create().texOffs(118, 44).addBox(-1.5f, -0.5f, -0.5f, 3, 1, 1),
                PartPose.offsetAndRotation(-2.0f, -7.0f, -4.0f, 0.1f, 0.0f, -0.16f));
        head.addOrReplaceChild("noseV", CubeListBuilder.create().texOffs(28, 34).addBox(-0.5f, -0.5f, -0.7f, 1, 2, 1),
                PartPose.offsetAndRotation(0.0f, -5.8f, -4.0f, -0.2f, 0.0f, 0.0f));
        head.addOrReplaceChild("veilHem", CubeListBuilder.create().texOffs(54, 40).addBox(-4.0f, -0.5f, -0.5f, 8, 4, 1),
                PartPose.offsetAndRotation(0.0f, 0.0f, -3.7f, -0.1f, 0.0f, 0.0f));
        head.addOrReplaceChild("cord", CubeListBuilder.create().texOffs(32, 29).addBox(-3.5f, -0.6f, -3.5f, 7, 1, 7),
                PartPose.offset(0.0f, 0.2f, 0.0f));
        head.addOrReplaceChild("cordL", CubeListBuilder.create().texOffs(98, 28).addBox(-0.5f, 0.0f, -0.5f, 1, 5, 1),
                PartPose.offsetAndRotation(1.2f, 0.6f, -3.8f, -0.12f, 0.0f, -0.08f));
        head.addOrReplaceChild("cordR", CubeListBuilder.create().texOffs(120, 10).addBox(-0.5f, 0.0f, -0.5f, 1, 3, 1),
                PartPose.offsetAndRotation(-0.4f, 0.6f, -3.8f, -0.12f, 0.0f, 0.1f));
        PartDefinition knot = head.addOrReplaceChild("knot", CubeListBuilder.create().texOffs(36, 44).addBox(-1.5f, -1.0f, -1.5f, 3, 1, 3),
                PartPose.offsetAndRotation(0.0f, -9.8f, 0.8f, -0.5f, 0.0f, 0.1f));
        knot.addOrReplaceChild("tuft", CubeListBuilder.create().texOffs(0, 38).addBox(-2.0f, -4.0f, -1.5f, 4, 4, 3),
                PartPose.offsetAndRotation(0.0f, -1.0f, 0.0f, -0.25f, 0.0f, 0.15f));
        head.addOrReplaceChild("foldL", CubeListBuilder.create().texOffs(108, 0).addBox(-0.5f, 0.0f, -2.5f, 1, 9, 5),
                PartPose.offsetAndRotation(3.9f, -7.5f, 0.5f, 0.0f, 0.0f, -0.13f));
        head.addOrReplaceChild("foldR", CubeListBuilder.create().texOffs(90, 14).addBox(-0.5f, 0.0f, -2.5f, 1, 9, 5),
                PartPose.offsetAndRotation(-3.9f, -7.5f, 0.5f, 0.0f, 0.0f, 0.13f));
        head.addOrReplaceChild("foldB", CubeListBuilder.create().texOffs(90, 0).addBox(-4.0f, 0.0f, -0.5f, 8, 13, 1),
                PartPose.offsetAndRotation(0.0f, -8.6f, 4.1f, 0.12f, 0.0f, 0.0f));
        trunk.addOrReplaceChild("cape", CubeListBuilder.create().texOffs(62, 28).addBox(-5.5f, -0.6f, -3.3f, 11, 5, 7),
                PartPose.offset(0.0f, 0.6f, 0.2f));
        PartDefinition armR = trunk.addOrReplaceChild("armR", CubeListBuilder.create().texOffs(16, 18).addBox(-2.0f, -1.5f, -2.0f, 4, 8, 4),
                PartPose.offsetAndRotation(-5.2f, 2.4f, 0.0f, -0.5f, 0.0f, 0.2f));
        PartDefinition foreR = armR.addOrReplaceChild("foreR", CubeListBuilder.create().texOffs(28, 37).addBox(-1.0f, 0.0f, -1.0f, 2, 6, 2),
                PartPose.offsetAndRotation(0.0f, 5.5f, 0.0f, -0.9f, 0.3f, 0.0f));
        PartDefinition handR = foreR.addOrReplaceChild("handR", CubeListBuilder.create().texOffs(108, 44).addBox(-1.5f, -0.5f, -1.0f, 3, 2, 2),
                PartPose.offset(0.0f, 6.0f, 0.0f));
        handR.addOrReplaceChild("fingerR0", CubeListBuilder.create().texOffs(98, 34).addBox(-0.5f, 0.0f, -0.5f, 1, 1, 1),
                PartPose.offset(-1.0f, 1.7f, -0.9f));
        handR.addOrReplaceChild("fingerR1", CubeListBuilder.create().texOffs(112, 35).addBox(-0.5f, 0.0f, -0.5f, 1, 1, 1),
                PartPose.offset(0.0f, 1.7f, -0.9f));
        handR.addOrReplaceChild("fingerR2", CubeListBuilder.create().texOffs(48, 44).addBox(-0.5f, 0.0f, -0.5f, 1, 1, 1),
                PartPose.offset(1.0f, 1.7f, -0.9f));
        PartDefinition torch = handR.addOrReplaceChild("torch", CubeListBuilder.create().texOffs(32, 0).addBox(-1.0f, -9.0f, -1.0f, 2, 14, 2).texOffs(14, 38).addBox(-2.0f, 4.0f, -1.5f, 4, 2, 3).texOffs(72, 40).addBox(-2.0f, -10.5f, -1.5f, 4, 2, 3),
                PartPose.offsetAndRotation(0.0f, 1.0f, -0.4f, 1.45f, 0.0f, 0.0f));
        PartDefinition flame0 = torch.addOrReplaceChild("flame0", CubeListBuilder.create().texOffs(86, 40).addBox(-1.5f, -2.0f, -1.5f, 3, 2, 3),
                PartPose.offset(0.0f, -10.0f, 0.0f));
        flame0.addOrReplaceChild("flame1", CubeListBuilder.create().texOffs(14, 43).addBox(-1.0f, -3.0f, -1.0f, 2, 3, 2).texOffs(0, 45).addBox(-0.5f, -4.0f, -0.5f, 1, 1, 1),
                PartPose.offset(0.0f, -2.0f, 0.0f));
        foreR.addOrReplaceChild("drapeR", CubeListBuilder.create().texOffs(102, 27).addBox(-1.5f, 0.0f, -1.0f, 3, 8, 2),
                PartPose.offsetAndRotation(0.0f, -0.5f, 0.8f, 1.35f, 0.0f, 0.0f));
        PartDefinition armL = trunk.addOrReplaceChild("armL", CubeListBuilder.create().texOffs(0, 18).addBox(-2.0f, -1.5f, -2.0f, 4, 8, 4),
                PartPose.offsetAndRotation(5.2f, 2.4f, 0.0f, -0.35f, 0.0f, -0.14f));
        PartDefinition foreL = armL.addOrReplaceChild("foreL", CubeListBuilder.create().texOffs(20, 30).addBox(-1.0f, 0.0f, -1.0f, 2, 6, 2),
                PartPose.offsetAndRotation(0.0f, 5.5f, 0.0f, -0.55f, -0.1f, 0.0f));
        PartDefinition handL = foreL.addOrReplaceChild("handL", CubeListBuilder.create().texOffs(98, 44).addBox(-1.5f, -0.5f, -1.0f, 3, 2, 2),
                PartPose.offset(0.0f, 6.0f, 0.0f));
        handL.addOrReplaceChild("fingerL0", CubeListBuilder.create().texOffs(124, 10).addBox(-0.5f, 0.0f, -0.5f, 1, 3, 1),
                PartPose.offsetAndRotation(-1.0f, 1.7f, -0.9f, -0.15f, 0.0f, 0.16f));
        handL.addOrReplaceChild("fingerL1", CubeListBuilder.create().texOffs(28, 30).addBox(-0.5f, 0.0f, -0.5f, 1, 3, 1),
                PartPose.offsetAndRotation(0.0f, 1.7f, -0.9f, -0.15f, 0.0f, 0.0f));
        handL.addOrReplaceChild("fingerL2", CubeListBuilder.create().texOffs(22, 43).addBox(-0.5f, 0.0f, -0.5f, 1, 3, 1),
                PartPose.offsetAndRotation(1.0f, 1.7f, -0.9f, -0.15f, 0.0f, -0.16f));
        foreL.addOrReplaceChild("drapeL", CubeListBuilder.create().texOffs(118, 26).addBox(-1.5f, 0.0f, -1.0f, 3, 9, 2),
                PartPose.offsetAndRotation(0.0f, -0.5f, 0.8f, 1.35f, 0.0f, 0.0f));
        PartDefinition skirtA = trunk.addOrReplaceChild("skirtA", CubeListBuilder.create().texOffs(32, 16).addBox(-4.5f, 0.0f, -3.0f, 9, 7, 6).texOffs(98, 37).addBox(-4.7f, -0.6f, -3.2f, 9, 1, 6),
                PartPose.offsetAndRotation(0.0f, 9.0f, 0.0f, 0.05f, 0.0f, 0.0f));
        PartDefinition skirtB = skirtA.addOrReplaceChild("skirtB", CubeListBuilder.create().texOffs(64, 15).addBox(-4.0f, 0.0f, -2.5f, 8, 7, 5).texOffs(36, 37).addBox(-3.0f, 0.0f, -1.5f, 6, 4, 3),
                PartPose.offsetAndRotation(0.0f, 5.7f, 0.2f, 0.09f, 0.0f, 0.0f));
        skirtB.addOrReplaceChild("skirtC", CubeListBuilder.create().texOffs(0, 30).addBox(-3.0f, 0.0f, -2.0f, 6, 4, 4),
                PartPose.offsetAndRotation(0.0f, 5.2f, 0.2f, 0.14f, 0.0f, 0.0f));
        skirtA.addOrReplaceChild("ragF0", CubeListBuilder.create().texOffs(120, 0).addBox(-1.5f, 0.0f, -0.5f, 3, 9, 1),
                PartPose.offsetAndRotation(2.6f, 0.2f, -3.4f, -0.07f, 0.0f, -0.05f));
        skirtA.addOrReplaceChild("ragF1", CubeListBuilder.create().texOffs(118, 14).addBox(-2.0f, 0.0f, -0.5f, 4, 11, 1),
                PartPose.offsetAndRotation(-2.4f, 0.2f, -3.5f, -0.05f, 0.0f, 0.06f));
        skirtA.addOrReplaceChild("ragB", CubeListBuilder.create().texOffs(102, 14).addBox(-3.5f, 0.0f, -0.5f, 7, 12, 1),
                PartPose.offsetAndRotation(0.0f, 0.2f, 3.4f, 0.16f, 0.0f, 0.0f));
        skirtA.addOrReplaceChild("ragSL", CubeListBuilder.create().texOffs(40, 0).addBox(-0.5f, 0.0f, -2.5f, 1, 11, 5),
                PartPose.offsetAndRotation(4.7f, 0.3f, 0.3f, 0.0f, 0.0f, -0.07f));
        skirtA.addOrReplaceChild("ragSR", CubeListBuilder.create().texOffs(52, 0).addBox(-0.5f, 0.0f, -2.5f, 1, 11, 5),
                PartPose.offsetAndRotation(-4.7f, 0.3f, 0.3f, 0.0f, 0.0f, 0.07f));
        skirtA.addOrReplaceChild("beltEnd", CubeListBuilder.create().texOffs(112, 27).addBox(-0.5f, 0.0f, -0.5f, 1, 7, 1),
                PartPose.offsetAndRotation(0.4f, 0.2f, -3.9f, -0.04f, 0.0f, -0.1f));
        return LayerDefinition.create(mesh, 128, 128);
    }
}
