package com.orijua.mitofus.feature.mob.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * The shape of the xana, written by the art generator together with its texture.
 * Do not edit by hand: change the generator. {@link XanaModel} moves it.
 */
final class XanaMesh {
    private XanaMesh() {
    }

    static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition w = root.addOrReplaceChild("w", CubeListBuilder.create(),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        PartDefinition b = w.addOrReplaceChild("b", CubeListBuilder.create().texOffs(24, 16).addBox(-4.0f, 0.0f, -2.0f, 8, 10, 4).texOffs(76, 40).addBox(-4.3f, 8.4f, -2.4f, 9, 1, 5),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        b.addOrReplaceChild("nk", CubeListBuilder.create().texOffs(104, 40).addBox(-2.0f, -0.6f, -1.6f, 4, 2, 3),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        PartDefinition head = b.addOrReplaceChild("head", CubeListBuilder.create().texOffs(60, 0).addBox(-4.0f, -8.0f, -4.0f, 8, 8, 8).texOffs(122, 6).addBox(-0.5f, -3.6f, -4.6f, 1, 1, 1),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        head.addOrReplaceChild("h", CubeListBuilder.create().texOffs(0, 30).addBox(-4.5f, -8.8f, -4.4f, 9, 3, 9).texOffs(48, 16).addBox(-4.5f, -6.0f, -1.5f, 9, 7, 6),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        head.addOrReplaceChild("fr", CubeListBuilder.create().texOffs(112, 0).addBox(-0.9f, 0.0f, -1.3f, 2, 11, 3),
                PartPose.offsetAndRotation(-4.2f, -6.2f, -3.2f, -0.05f, 0.0f, 0.05f));
        head.addOrReplaceChild("fr_b", CubeListBuilder.create().texOffs(112, 14).addBox(-0.9f, 0.0f, -1.3f, 2, 11, 3),
                PartPose.offsetAndRotation(4.2f, -6.2f, -3.2f, -0.05f, 0.0f, -0.05f));
        head.addOrReplaceChild("long", CubeListBuilder.create().texOffs(0, 0).addBox(-4.5f, 0.0f, -1.0f, 9, 15, 3),
                PartPose.offsetAndRotation(0.0f, -1.0f, 3.2f, 0.1f, 0.0f, 0.0f));
        head.addOrReplaceChild("sl", CubeListBuilder.create().texOffs(92, 0).addBox(-1.0f, 0.0f, -1.5f, 2, 13, 3),
                PartPose.offsetAndRotation(-4.4f, 0.0f, 1.6f, 0.05f, 0.0f, 0.1f));
        head.addOrReplaceChild("sl_b", CubeListBuilder.create().texOffs(102, 0).addBox(-1.0f, 0.0f, -1.5f, 2, 13, 3),
                PartPose.offsetAndRotation(4.4f, 0.0f, 1.6f, 0.05f, 0.0f, -0.1f));
        head.addOrReplaceChild("wr", CubeListBuilder.create().texOffs(78, 28).addBox(-4.8f, -0.8f, -4.9f, 10, 2, 10),
                PartPose.offsetAndRotation(0.0f, -7.2f, 0.0f, -0.05f, 0.0f, 0.0f));
        b.addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(78, 16).addBox(-4.6f, 0.0f, -2.6f, 9, 7, 5).texOffs(24, 0).addBox(-5.4f, 5.6f, -3.2f, 11, 9, 7).texOffs(36, 40).addBox(-4.0f, 0.2f, -3.1f, 8, 8, 1),
                PartPose.offset(0.0f, 9.0f, 0.0f));
        b.addOrReplaceChild("footR", CubeListBuilder.create().texOffs(24, 42).addBox(-1.0f, 0.0f, -2.0f, 2, 1, 4),
                PartPose.offset(-2.0f, 22.8f, -3.4f));
        b.addOrReplaceChild("footL", CubeListBuilder.create().texOffs(54, 43).addBox(-1.0f, 0.0f, -2.0f, 2, 1, 4),
                PartPose.offset(2.0f, 22.8f, -3.4f));
        PartDefinition armR = b.addOrReplaceChild("armR", CubeListBuilder.create().texOffs(0, 18).addBox(-1.5f, -1.5f, -2.0f, 3, 7, 4),
                PartPose.offset(-5.4f, 1.6f, 0.0f));
        PartDefinition foreR = armR.addOrReplaceChild("foreR", CubeListBuilder.create().texOffs(62, 29).addBox(-1.6f, -0.5f, -1.9f, 3, 3, 4).texOffs(14, 18).addBox(-1.0f, 2.0f, -1.0f, 2, 4, 2).texOffs(0, 42).addBox(-1.5f, 2.2f, -1.5f, 3, 2, 3),
                PartPose.offset(0.0f, 5.0f, 0.0f));
        PartDefinition handR = foreR.addOrReplaceChild("handR", CubeListBuilder.create().texOffs(118, 28).addBox(-1.0f, 0.0f, -1.5f, 2, 2, 3),
                PartPose.offset(0.0f, 6.2f, 0.0f));
        handR.addOrReplaceChild("stone", CubeListBuilder.create().texOffs(36, 30).addBox(-1.5f, -1.0f, -1.5f, 3, 3, 3).texOffs(36, 36).addBox(-1.0f, -1.6f, -1.0f, 2, 1, 2),
                PartPose.offsetAndRotation(0.4f, 2.2f, -0.4f, 0.3f, 0.2f, 0.0f));
        PartDefinition armL = b.addOrReplaceChild("armL", CubeListBuilder.create().texOffs(48, 29).addBox(-1.5f, -1.5f, -2.0f, 3, 7, 4),
                PartPose.offset(5.4f, 1.6f, 0.0f));
        PartDefinition foreL = armL.addOrReplaceChild("foreL", CubeListBuilder.create().texOffs(62, 36).addBox(-1.6f, -0.5f, -1.9f, 3, 3, 4).texOffs(14, 24).addBox(-1.0f, 2.0f, -1.0f, 2, 4, 2).texOffs(12, 42).addBox(-1.5f, 2.2f, -1.5f, 3, 2, 3).texOffs(122, 0).addBox(-0.5f, 4.0f, 0.8f, 1, 2, 1).texOffs(122, 3).addBox(-0.5f, 6.0f, 0.6f, 1, 2, 1),
                PartPose.offset(0.0f, 5.0f, 0.0f));
        foreL.addOrReplaceChild("handL", CubeListBuilder.create().texOffs(118, 33).addBox(-1.0f, 0.0f, -1.5f, 2, 2, 3),
                PartPose.offset(0.0f, 6.2f, 0.0f));
        return LayerDefinition.create(mesh, 128, 64);
    }
}
