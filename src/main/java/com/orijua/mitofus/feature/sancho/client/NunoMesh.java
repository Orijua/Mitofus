package com.orijua.mitofus.feature.sancho.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * The shape of Conde Nuño, written by the art generator together with its texture.
 * Do not edit by hand: change the generator. {@link MesnadaModel} moves it.
 */
final class NunoMesh {
    private NunoMesh() {
    }

    static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        root.addOrReplaceChild("hat", CubeListBuilder.create(),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(60, 0).addBox(-4.0f, -8.0f, -4.0f, 8, 8, 8).texOffs(0, 0).addBox(-4.5f, -8.4f, -4.4f, 9, 10, 9),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        head.addOrReplaceChild("helmet", CubeListBuilder.create().texOffs(0, 32).addBox(-5.0f, -9.0f, -5.0f, 10, 2, 10).texOffs(62, 32).addBox(-4.5f, -11.0f, -4.5f, 9, 2, 9).texOffs(84, 53).addBox(-3.5f, -13.0f, -3.5f, 7, 2, 7).texOffs(20, 19).addBox(-2.0f, -14.6f, -2.0f, 4, 2, 4).texOffs(116, 28).addBox(-0.5f, -15.6f, -0.5f, 1, 1, 1),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.04f, 0.0f, 0.0f));
        head.addOrReplaceChild("beard", CubeListBuilder.create().texOffs(110, 16).addBox(-3.0f, 0.0f, -0.6f, 6, 4, 2),
                PartPose.offsetAndRotation(0.0f, -1.4f, -4.2f, -0.12f, 0.0f, 0.0f));
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(36, 0).addBox(-4.0f, 0.0f, -2.0f, 8, 12, 4).texOffs(32, 61).addBox(-4.6f, 9.4f, -2.6f, 9, 2, 5),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        body.addOrReplaceChild("collar", CubeListBuilder.create().texOffs(84, 43).addBox(-5.0f, -0.8f, -3.2f, 10, 3, 7).texOffs(40, 43).addBox(3.7f, -0.8f, -3.0f, 5, 5, 6).texOffs(62, 43).addBox(-8.7f, -0.8f, -3.0f, 5, 5, 6),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        body.addOrReplaceChild("brooch", CubeListBuilder.create().texOffs(118, 43).addBox(-1.5f, -1.5f, -1.0f, 3, 3, 1),
                PartPose.offset(-3.2f, 2.4f, -3.2f));
        PartDefinition capeA = body.addOrReplaceChild("capeA", CubeListBuilder.create().texOffs(0, 44).addBox(-7.5f, 0.0f, 0.0f, 15, 8, 1),
                PartPose.offsetAndRotation(0.0f, 0.4f, 2.6f, 0.07f, 0.0f, 0.0f));
        PartDefinition capeB = capeA.addOrReplaceChild("capeB", CubeListBuilder.create().texOffs(0, 53).addBox(-7.5f, 0.0f, -0.1f, 15, 8, 1),
                PartPose.offsetAndRotation(0.0f, 8.0f, 0.0f, 0.03f, 0.0f, 0.0f));
        capeB.addOrReplaceChild("capeC", CubeListBuilder.create().texOffs(32, 54).addBox(-7.5f, 0.0f, -0.2f, 15, 6, 1),
                PartPose.offsetAndRotation(0.0f, 8.0f, 0.0f, 0.03f, 0.0f, 0.0f));
        body.addOrReplaceChild("scabbard", CubeListBuilder.create().texOffs(104, 16).addBox(-0.5f, 0.0f, -1.0f, 1, 12, 2).texOffs(110, 22).addBox(-0.5f, -1.0f, -2.5f, 1, 1, 5).texOffs(122, 22).addBox(-0.5f, -4.0f, -0.5f, 1, 3, 1).texOffs(122, 26).addBox(-0.5f, -5.4f, -1.0f, 1, 2, 2),
                PartPose.offsetAndRotation(4.6f, 10.0f, 0.4f, 0.12f, 0.0f, -0.06f));
        PartDefinition left_arm = root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(112, 0).addBox(-1.0f, -2.0f, -2.0f, 4, 12, 4).texOffs(0, 19).addBox(-1.0f, -2.4f, -2.5f, 5, 8, 5),
                PartPose.offset(5.0f, 2.0f, 0.0f));
        left_arm.addOrReplaceChild("shield", CubeListBuilder.create().texOffs(112, 57).addBox(-3.0f, -10.5f, -0.5f, 6, 1, 1).texOffs(64, 58).addBox(-4.0f, -9.5f, -0.5f, 8, 1, 1).texOffs(40, 32).addBox(-5.0f, -8.5f, -0.5f, 10, 10, 1).texOffs(64, 54).addBox(-4.0f, 1.5f, -0.5f, 8, 3, 1).texOffs(20, 25).addBox(-3.0f, 4.5f, -0.5f, 6, 3, 1).texOffs(20, 29).addBox(-2.0f, 7.5f, -0.5f, 4, 2, 1).texOffs(110, 28).addBox(-1.0f, 9.5f, -0.5f, 2, 1, 1).texOffs(112, 53).addBox(-3.0f, -4.0f, 0.5f, 6, 2, 2),
                PartPose.offsetAndRotation(1.7683f, 12.5101f, 2.1191f, 1.1886f, -0.2848f, -0.5356f));
        root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(72, 16).addBox(-3.0f, -2.0f, -2.0f, 4, 12, 4).texOffs(104, 30).addBox(-4.0f, -2.4f, -2.5f, 5, 8, 5),
                PartPose.offset(-5.0f, 2.0f, 0.0f));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(56, 16).addBox(-2.0f, 0.0f, -2.0f, 4, 12, 4).texOffs(92, 0).addBox(-2.0f, -0.6f, -2.5f, 5, 11, 5),
                PartPose.offset(1.9f, 12.0f, 0.0f));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(88, 16).addBox(-2.0f, 0.0f, -2.0f, 4, 12, 4).texOffs(36, 16).addBox(-3.0f, -0.6f, -2.5f, 5, 11, 5),
                PartPose.offset(-1.9f, 12.0f, 0.0f));
        return LayerDefinition.create(mesh, 128, 128);
    }
}
