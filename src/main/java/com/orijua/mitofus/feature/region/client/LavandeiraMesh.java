package com.orijua.mitofus.feature.region.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * The shape of the lavandeira, written by the art generator together with its texture.
 * Do not edit by hand: change the generator. {@link LavandeiraModel} moves it.
 */
final class LavandeiraMesh {
    private LavandeiraMesh() {
    }

    static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition hips = root.addOrReplaceChild("hips", CubeListBuilder.create(),
                PartPose.offset(0.0f, 12.4f, 0.0f));
        PartDefinition trunk = hips.addOrReplaceChild("trunk", CubeListBuilder.create().texOffs(70, 0).addBox(-4.0f, -10.0f, -2.4f, 8, 10, 5).texOffs(0, 16).addBox(-4.4f, -9.8f, 1.0f, 9, 7, 3).texOffs(50, 27).addBox(-5.0f, -10.6f, -2.8f, 10, 3, 6).texOffs(80, 36).addBox(-4.2f, -1.4f, -2.7f, 8, 1, 5),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        PartDefinition head = trunk.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4.0f, -8.0f, -4.0f, 8, 8, 8).texOffs(124, 17).addBox(-0.5f, -5.0f, -4.8f, 1, 2, 1).texOffs(24, 19).addBox(-1.0f, -3.4f, -5.4f, 2, 1, 2).texOffs(120, 27).addBox(-1.0f, -0.9f, -4.6f, 2, 1, 1).texOffs(50, 15).addBox(-4.6f, -8.8f, -4.5f, 9, 3, 9).texOffs(96, 0).addBox(-4.8f, -6.0f, -3.6f, 1, 7, 8).texOffs(32, 15).addBox(3.6f, -6.0f, -3.6f, 1, 7, 8).texOffs(82, 27).addBox(-4.5f, -6.0f, 3.4f, 9, 8, 1),
                PartPose.offset(0.0f, -10.5f, -1.5f));
        head.addOrReplaceChild("wispR", CubeListBuilder.create().texOffs(124, 7).addBox(-0.5f, 0.0f, 0.0f, 1, 5, 1),
                PartPose.offsetAndRotation(-3.9f, -6.0f, -4.6f, -0.05f, 0.0f, 0.05f));
        head.addOrReplaceChild("wispL", CubeListBuilder.create().texOffs(122, 0).addBox(-0.5f, 0.0f, 0.0f, 1, 6, 1),
                PartPose.offsetAndRotation(3.9f, -6.0f, -4.6f, -0.05f, 0.0f, -0.05f));
        head.addOrReplaceChild("kerchief", CubeListBuilder.create().texOffs(48, 43).addBox(-3.5f, 0.0f, 0.0f, 7, 3, 1).texOffs(24, 16).addBox(-1.5f, 3.0f, 0.0f, 3, 2, 1),
                PartPose.offsetAndRotation(0.0f, 1.0f, 3.8f, 0.35f, 0.0f, 0.0f));
        head.addOrReplaceChild("knot", CubeListBuilder.create().texOffs(24, 22).addBox(-1.2f, -0.6f, -0.6f, 2, 2, 1).texOffs(124, 13).addBox(-1.8f, 0.8f, -0.4f, 1, 3, 1).texOffs(116, 24).addBox(0.6f, 0.8f, -0.4f, 1, 2, 1),
                PartPose.offsetAndRotation(0.0f, 0.6f, -3.6f, 0.1f, 0.0f, 0.0f));
        PartDefinition armL = trunk.addOrReplaceChild("armL", CubeListBuilder.create().texOffs(0, 26).addBox(-1.8f, -1.5f, -2.0f, 4, 6, 4).texOffs(32, 39).addBox(-2.0f, 3.6f, -2.2f, 4, 2, 4),
                PartPose.offset(5.3f, -8.5f, -0.5f));
        PartDefinition foreL = armL.addOrReplaceChild("foreL", CubeListBuilder.create().texOffs(114, 0).addBox(-1.0f, 0.0f, -1.0f, 2, 8, 2),
                PartPose.offset(0.0f, 4.8f, 0.0f));
        foreL.addOrReplaceChild("handL", CubeListBuilder.create().texOffs(116, 20).addBox(-1.5f, -0.5f, -1.0f, 3, 2, 2).texOffs(120, 24).addBox(-1.5f, 1.3f, -0.9f, 1, 2, 1).texOffs(120, 24).addBox(-0.4f, 1.3f, -0.9f, 1, 2, 1).texOffs(120, 24).addBox(0.7f, 1.3f, -0.9f, 1, 2, 1),
                PartPose.offset(0.0f, 7.0f, 0.0f));
        PartDefinition armR = trunk.addOrReplaceChild("armR", CubeListBuilder.create().texOffs(16, 26).addBox(-1.8f, -1.5f, -2.0f, 4, 6, 4).texOffs(80, 42).addBox(-2.0f, 3.6f, -2.2f, 4, 2, 4),
                PartPose.offset(-5.3f, -8.5f, -0.5f));
        PartDefinition foreR = armR.addOrReplaceChild("foreR", CubeListBuilder.create().texOffs(116, 10).addBox(-1.0f, 0.0f, -1.0f, 2, 8, 2),
                PartPose.offset(0.0f, 4.8f, 0.0f));
        foreR.addOrReplaceChild("handR", CubeListBuilder.create().texOffs(64, 43).addBox(-1.5f, -0.5f, -1.0f, 3, 2, 2).texOffs(120, 24).addBox(-1.5f, 1.3f, -0.9f, 1, 2, 1).texOffs(120, 24).addBox(-0.4f, 1.3f, -0.9f, 1, 2, 1).texOffs(120, 24).addBox(0.7f, 1.3f, -0.9f, 1, 2, 1),
                PartPose.offset(0.0f, 7.0f, 0.0f));
        hips.addOrReplaceChild("skirt", CubeListBuilder.create().texOffs(86, 15).addBox(-4.5f, -1.0f, -3.0f, 9, 6, 6).texOffs(32, 0).addBox(-5.5f, 4.5f, -4.0f, 11, 7, 8).texOffs(50, 36).addBox(-3.5f, -0.6f, -3.5f, 7, 6, 1).texOffs(106, 36).addBox(-4.0f, 5.0f, -4.5f, 8, 5, 1),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        root.addOrReplaceChild("clogR", CubeListBuilder.create().texOffs(96, 42).addBox(-1.5f, -0.4f, -2.2f, 3, 1, 4),
                PartPose.offsetAndRotation(-2.4f, 23.4f, -3.2f, 0.0f, 0.1f, 0.0f));
        root.addOrReplaceChild("clogL", CubeListBuilder.create().texOffs(110, 42).addBox(-1.5f, -0.4f, -2.2f, 3, 1, 4),
                PartPose.offsetAndRotation(2.4f, 23.4f, -3.2f, 0.0f, -0.1f, 0.0f));
        PartDefinition sheet0 = root.addOrReplaceChild("sheet0", CubeListBuilder.create().texOffs(66, 36).addBox(-1.5f, -1.5f, -3.5f, 3, 3, 4),
                PartPose.offset(0.0f, 5.0f, -9.0f));
        PartDefinition sheet1 = sheet0.addOrReplaceChild("sheet1", CubeListBuilder.create().texOffs(0, 36).addBox(-2.0f, -2.0f, -3.5f, 4, 4, 4),
                PartPose.offset(0.0f, 0.0f, -3.0f));
        PartDefinition sheet2 = sheet1.addOrReplaceChild("sheet2", CubeListBuilder.create().texOffs(32, 30).addBox(-2.5f, -2.5f, -3.5f, 5, 5, 4),
                PartPose.offset(0.0f, 0.0f, -3.0f));
        PartDefinition sheet3 = sheet2.addOrReplaceChild("sheet3", CubeListBuilder.create().texOffs(32, 30).addBox(-2.5f, -2.5f, -3.5f, 5, 5, 4),
                PartPose.offset(0.0f, 0.0f, -3.0f));
        PartDefinition sheet4 = sheet3.addOrReplaceChild("sheet4", CubeListBuilder.create().texOffs(16, 36).addBox(-2.0f, -2.0f, -3.5f, 4, 4, 4),
                PartPose.offset(0.0f, 0.0f, -3.0f));
        PartDefinition sheet5 = sheet4.addOrReplaceChild("sheet5", CubeListBuilder.create().texOffs(102, 27).addBox(-2.5f, -2.5f, -3.5f, 5, 5, 4),
                PartPose.offset(0.0f, 0.0f, -3.0f));
        PartDefinition sheet6 = sheet5.addOrReplaceChild("sheet6", CubeListBuilder.create().texOffs(0, 36).addBox(-2.0f, -2.0f, -3.5f, 4, 4, 4),
                PartPose.offset(0.0f, 0.0f, -3.0f));
        sheet6.addOrReplaceChild("sheet7", CubeListBuilder.create().texOffs(66, 36).addBox(-1.5f, -1.5f, -3.5f, 3, 3, 4),
                PartPose.offset(0.0f, 0.0f, -3.0f));
        return LayerDefinition.create(mesh, 128, 64);
    }
}
