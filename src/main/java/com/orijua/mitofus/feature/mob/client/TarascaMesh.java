package com.orijua.mitofus.feature.mob.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * La Tarasca's shape, written by the art generator together with her texture (Mitofus-docs, art/tools/spec-gen/batch-19).
 * Do not edit by hand: change the generator. {@link TarascaModel} moves it.
 */
final class TarascaMesh {
    private TarascaMesh() {
    }

    static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition shell = root.addOrReplaceChild("shell", CubeListBuilder.create().texOffs(0, 0).addBox(-10.0f, -7.0f, -12.0f, 20, 7, 24).texOffs(0, 57).addBox(-7.0f, -12.0f, -9.0f, 14, 6, 18).texOffs(0, 31).addBox(-9.0f, -0.5f, -12.0f, 18, 2, 24),
                PartPose.offset(0.0f, 16.0f, 0.0f));
        PartDefinition vert0 = shell.addOrReplaceChild("vert0", CubeListBuilder.create().texOffs(54, 94).addBox(-4.0f, -1.0f, -3.0f, 8, 2, 6),
                PartPose.offsetAndRotation(0.0f, -10.4f, -10.0f, 0.55f, 0.0f, 0.0f));
        PartDefinition vs0_0 = vert0.addOrReplaceChild("vs0_0", CubeListBuilder.create().texOffs(78, 108).addBox(-1.0f, -2.0f, -1.0f, 2, 2, 2),
                PartPose.offsetAndRotation(0.0f, -0.8f, 0.0f, -0.35f, 0.0f, 0.0f));
        vs0_0.addOrReplaceChild("vs0_1", CubeListBuilder.create().texOffs(124, 32).addBox(-0.5f, -2.0f, -0.5f, 1, 2, 1),
                PartPose.offsetAndRotation(0.0f, -1.6f, 0.0f, -0.3f, 0.0f, 0.0f));
        PartDefinition vert1 = shell.addOrReplaceChild("vert1", CubeListBuilder.create().texOffs(54, 94).addBox(-4.0f, -1.0f, -3.0f, 8, 2, 6),
                PartPose.offsetAndRotation(0.0f, -13.2f, -5.0f, 0.25f, 0.0f, 0.0f));
        PartDefinition vs1_0 = vert1.addOrReplaceChild("vs1_0", CubeListBuilder.create().texOffs(102, 102).addBox(-1.5f, -3.0f, -1.5f, 3, 3, 3),
                PartPose.offsetAndRotation(0.0f, -0.8f, 0.0f, -0.35f, 0.0f, 0.0f));
        PartDefinition vs1_1 = vs1_0.addOrReplaceChild("vs1_1", CubeListBuilder.create().texOffs(36, 108).addBox(-1.0f, -3.0f, -1.0f, 2, 3, 2),
                PartPose.offsetAndRotation(0.0f, -2.6f, 0.0f, -0.3f, 0.0f, 0.0f));
        vs1_1.addOrReplaceChild("vs1_2", CubeListBuilder.create().texOffs(122, 22).addBox(-0.5f, -3.0f, -0.5f, 1, 3, 1),
                PartPose.offsetAndRotation(0.0f, -2.6f, 0.0f, -0.3f, 0.0f, 0.0f));
        PartDefinition vert2 = shell.addOrReplaceChild("vert2", CubeListBuilder.create().texOffs(54, 94).addBox(-4.0f, -1.0f, -3.0f, 8, 2, 6),
                PartPose.offset(0.0f, -14.4f, 0.0f));
        PartDefinition vs2_0 = vert2.addOrReplaceChild("vs2_0", CubeListBuilder.create().texOffs(102, 102).addBox(-1.5f, -3.0f, -1.5f, 3, 3, 3),
                PartPose.offsetAndRotation(0.0f, -0.8f, 0.0f, -0.35f, 0.0f, 0.0f));
        PartDefinition vs2_1 = vs2_0.addOrReplaceChild("vs2_1", CubeListBuilder.create().texOffs(36, 108).addBox(-1.0f, -3.0f, -1.0f, 2, 3, 2),
                PartPose.offsetAndRotation(0.0f, -2.6f, 0.0f, -0.3f, 0.0f, 0.0f));
        vs2_1.addOrReplaceChild("vs2_2", CubeListBuilder.create().texOffs(122, 22).addBox(-0.5f, -3.0f, -0.5f, 1, 3, 1),
                PartPose.offsetAndRotation(0.0f, -2.6f, 0.0f, -0.3f, 0.0f, 0.0f));
        PartDefinition vert3 = shell.addOrReplaceChild("vert3", CubeListBuilder.create().texOffs(54, 94).addBox(-4.0f, -1.0f, -3.0f, 8, 2, 6),
                PartPose.offsetAndRotation(0.0f, -13.2f, 5.0f, -0.25f, 0.0f, 0.0f));
        PartDefinition vs3_0 = vert3.addOrReplaceChild("vs3_0", CubeListBuilder.create().texOffs(102, 102).addBox(-1.5f, -3.0f, -1.5f, 3, 3, 3),
                PartPose.offsetAndRotation(0.0f, -0.8f, 0.0f, -0.35f, 0.0f, 0.0f));
        PartDefinition vs3_1 = vs3_0.addOrReplaceChild("vs3_1", CubeListBuilder.create().texOffs(36, 108).addBox(-1.0f, -3.0f, -1.0f, 2, 3, 2),
                PartPose.offsetAndRotation(0.0f, -2.6f, 0.0f, -0.3f, 0.0f, 0.0f));
        vs3_1.addOrReplaceChild("vs3_2", CubeListBuilder.create().texOffs(122, 22).addBox(-0.5f, -3.0f, -0.5f, 1, 3, 1),
                PartPose.offsetAndRotation(0.0f, -2.6f, 0.0f, -0.3f, 0.0f, 0.0f));
        PartDefinition vert4 = shell.addOrReplaceChild("vert4", CubeListBuilder.create().texOffs(54, 94).addBox(-4.0f, -1.0f, -3.0f, 8, 2, 6),
                PartPose.offsetAndRotation(0.0f, -10.4f, 10.0f, -0.55f, 0.0f, 0.0f));
        PartDefinition vs4_0 = vert4.addOrReplaceChild("vs4_0", CubeListBuilder.create().texOffs(78, 108).addBox(-1.0f, -2.0f, -1.0f, 2, 2, 2),
                PartPose.offsetAndRotation(0.0f, -0.8f, 0.0f, -0.35f, 0.0f, 0.0f));
        vs4_0.addOrReplaceChild("vs4_1", CubeListBuilder.create().texOffs(124, 32).addBox(-0.5f, -2.0f, -0.5f, 1, 2, 1),
                PartPose.offsetAndRotation(0.0f, -1.6f, 0.0f, -0.3f, 0.0f, 0.0f));
        PartDefinition costL0 = shell.addOrReplaceChild("costL0", CubeListBuilder.create().texOffs(22, 91).addBox(-4.5f, -1.0f, -3.5f, 9, 2, 7),
                PartPose.offsetAndRotation(7.0f, -8.0f, -9.0f, 0.0f, 0.3f, 0.78f));
        PartDefinition csL0_0 = costL0.addOrReplaceChild("csL0_0", CubeListBuilder.create().texOffs(86, 108).addBox(-1.0f, -2.0f, -1.0f, 2, 2, 2),
                PartPose.offsetAndRotation(0.5f, -0.8f, 0.0f, -0.25f, 0.0f, 0.1f));
        csL0_0.addOrReplaceChild("csL0_1", CubeListBuilder.create().texOffs(122, 14).addBox(-0.5f, -3.0f, -0.5f, 1, 3, 1),
                PartPose.offsetAndRotation(0.0f, -1.6f, 0.0f, -0.3f, 0.0f, 0.0f));
        PartDefinition costL1 = shell.addOrReplaceChild("costL1", CubeListBuilder.create().texOffs(22, 91).addBox(-4.5f, -1.0f, -3.5f, 9, 2, 7),
                PartPose.offsetAndRotation(7.0f, -9.4f, -3.0f, 0.0f, 0.1f, 0.78f));
        PartDefinition csL1_0 = costL1.addOrReplaceChild("csL1_0", CubeListBuilder.create().texOffs(86, 108).addBox(-1.0f, -2.0f, -1.0f, 2, 2, 2),
                PartPose.offsetAndRotation(0.5f, -0.8f, 0.0f, -0.25f, 0.0f, 0.1f));
        csL1_0.addOrReplaceChild("csL1_1", CubeListBuilder.create().texOffs(122, 14).addBox(-0.5f, -3.0f, -0.5f, 1, 3, 1),
                PartPose.offsetAndRotation(0.0f, -1.6f, 0.0f, -0.3f, 0.0f, 0.0f));
        PartDefinition costL2 = shell.addOrReplaceChild("costL2", CubeListBuilder.create().texOffs(22, 91).addBox(-4.5f, -1.0f, -3.5f, 9, 2, 7),
                PartPose.offsetAndRotation(7.0f, -9.4f, 3.0f, 0.0f, -0.1f, 0.78f));
        PartDefinition csL2_0 = costL2.addOrReplaceChild("csL2_0", CubeListBuilder.create().texOffs(86, 108).addBox(-1.0f, -2.0f, -1.0f, 2, 2, 2),
                PartPose.offsetAndRotation(0.5f, -0.8f, 0.0f, -0.25f, 0.0f, 0.1f));
        csL2_0.addOrReplaceChild("csL2_1", CubeListBuilder.create().texOffs(122, 14).addBox(-0.5f, -3.0f, -0.5f, 1, 3, 1),
                PartPose.offsetAndRotation(0.0f, -1.6f, 0.0f, -0.3f, 0.0f, 0.0f));
        PartDefinition costL3 = shell.addOrReplaceChild("costL3", CubeListBuilder.create().texOffs(22, 91).addBox(-4.5f, -1.0f, -3.5f, 9, 2, 7),
                PartPose.offsetAndRotation(7.0f, -8.0f, 9.0f, 0.0f, -0.3f, 0.78f));
        PartDefinition csL3_0 = costL3.addOrReplaceChild("csL3_0", CubeListBuilder.create().texOffs(86, 108).addBox(-1.0f, -2.0f, -1.0f, 2, 2, 2),
                PartPose.offsetAndRotation(0.5f, -0.8f, 0.0f, -0.25f, 0.0f, 0.1f));
        csL3_0.addOrReplaceChild("csL3_1", CubeListBuilder.create().texOffs(122, 14).addBox(-0.5f, -3.0f, -0.5f, 1, 3, 1),
                PartPose.offsetAndRotation(0.0f, -1.6f, 0.0f, -0.3f, 0.0f, 0.0f));
        PartDefinition rimL0 = shell.addOrReplaceChild("rimL0", CubeListBuilder.create().texOffs(70, 102).addBox(-3.0f, -1.0f, -2.0f, 6, 2, 4),
                PartPose.offsetAndRotation(9.4f, -2.6f, -10.5f, 0.0f, 0.2333f, 1.05f));
        PartDefinition rsL0_0 = rimL0.addOrReplaceChild("rsL0_0", CubeListBuilder.create().texOffs(94, 108).addBox(-1.0f, -1.0f, -1.0f, 2, 1, 2),
                PartPose.offsetAndRotation(2.6f, 0.0f, 0.0f, 0.0f, 0.0f, 0.75f));
        rsL0_0.addOrReplaceChild("rsL0_1", CubeListBuilder.create().texOffs(84, 31).addBox(-0.5f, -2.0f, -0.5f, 1, 2, 1),
                PartPose.offset(0.0f, -0.6f, 0.0f));
        PartDefinition rimL1 = shell.addOrReplaceChild("rimL1", CubeListBuilder.create().texOffs(70, 102).addBox(-3.0f, -1.0f, -2.0f, 6, 2, 4),
                PartPose.offsetAndRotation(10.6f, -2.6f, -6.3f, 0.0f, 0.14f, 1.05f));
        PartDefinition rsL1_0 = rimL1.addOrReplaceChild("rsL1_0", CubeListBuilder.create().texOffs(94, 108).addBox(-1.0f, -1.0f, -1.0f, 2, 1, 2),
                PartPose.offsetAndRotation(2.6f, 0.0f, 0.0f, 0.0f, 0.0f, 0.75f));
        rsL1_0.addOrReplaceChild("rsL1_1", CubeListBuilder.create().texOffs(84, 31).addBox(-0.5f, -2.0f, -0.5f, 1, 2, 1),
                PartPose.offset(0.0f, -0.6f, 0.0f));
        PartDefinition rimL2 = shell.addOrReplaceChild("rimL2", CubeListBuilder.create().texOffs(70, 102).addBox(-3.0f, -1.0f, -2.0f, 6, 2, 4),
                PartPose.offsetAndRotation(10.6f, -2.6f, -2.1f, 0.0f, 0.0467f, 1.05f));
        PartDefinition rsL2_0 = rimL2.addOrReplaceChild("rsL2_0", CubeListBuilder.create().texOffs(94, 108).addBox(-1.0f, -1.0f, -1.0f, 2, 1, 2),
                PartPose.offsetAndRotation(2.6f, 0.0f, 0.0f, 0.0f, 0.0f, 0.75f));
        rsL2_0.addOrReplaceChild("rsL2_1", CubeListBuilder.create().texOffs(84, 31).addBox(-0.5f, -2.0f, -0.5f, 1, 2, 1),
                PartPose.offset(0.0f, -0.6f, 0.0f));
        PartDefinition rimL3 = shell.addOrReplaceChild("rimL3", CubeListBuilder.create().texOffs(70, 102).addBox(-3.0f, -1.0f, -2.0f, 6, 2, 4),
                PartPose.offsetAndRotation(10.6f, -2.6f, 2.1f, 0.0f, -0.0467f, 1.05f));
        PartDefinition rsL3_0 = rimL3.addOrReplaceChild("rsL3_0", CubeListBuilder.create().texOffs(94, 108).addBox(-1.0f, -1.0f, -1.0f, 2, 1, 2),
                PartPose.offsetAndRotation(2.6f, 0.0f, 0.0f, 0.0f, 0.0f, 0.75f));
        rsL3_0.addOrReplaceChild("rsL3_1", CubeListBuilder.create().texOffs(84, 31).addBox(-0.5f, -2.0f, -0.5f, 1, 2, 1),
                PartPose.offset(0.0f, -0.6f, 0.0f));
        PartDefinition rimL4 = shell.addOrReplaceChild("rimL4", CubeListBuilder.create().texOffs(70, 102).addBox(-3.0f, -1.0f, -2.0f, 6, 2, 4),
                PartPose.offsetAndRotation(10.6f, -2.6f, 6.3f, 0.0f, -0.14f, 1.05f));
        PartDefinition rsL4_0 = rimL4.addOrReplaceChild("rsL4_0", CubeListBuilder.create().texOffs(94, 108).addBox(-1.0f, -1.0f, -1.0f, 2, 1, 2),
                PartPose.offsetAndRotation(2.6f, 0.0f, 0.0f, 0.0f, 0.0f, 0.75f));
        rsL4_0.addOrReplaceChild("rsL4_1", CubeListBuilder.create().texOffs(84, 31).addBox(-0.5f, -2.0f, -0.5f, 1, 2, 1),
                PartPose.offset(0.0f, -0.6f, 0.0f));
        PartDefinition rimL5 = shell.addOrReplaceChild("rimL5", CubeListBuilder.create().texOffs(70, 102).addBox(-3.0f, -1.0f, -2.0f, 6, 2, 4),
                PartPose.offsetAndRotation(9.4f, -2.6f, 10.5f, 0.0f, -0.2333f, 1.05f));
        PartDefinition rsL5_0 = rimL5.addOrReplaceChild("rsL5_0", CubeListBuilder.create().texOffs(94, 108).addBox(-1.0f, -1.0f, -1.0f, 2, 1, 2),
                PartPose.offsetAndRotation(2.6f, 0.0f, 0.0f, 0.0f, 0.0f, 0.75f));
        rsL5_0.addOrReplaceChild("rsL5_1", CubeListBuilder.create().texOffs(84, 31).addBox(-0.5f, -2.0f, -0.5f, 1, 2, 1),
                PartPose.offset(0.0f, -0.6f, 0.0f));
        PartDefinition costR0 = shell.addOrReplaceChild("costR0", CubeListBuilder.create().texOffs(22, 91).addBox(-4.5f, -1.0f, -3.5f, 9, 2, 7),
                PartPose.offsetAndRotation(-7.0f, -8.0f, -9.0f, 0.0f, -0.3f, -0.78f));
        PartDefinition csR0_0 = costR0.addOrReplaceChild("csR0_0", CubeListBuilder.create().texOffs(86, 108).addBox(-1.0f, -2.0f, -1.0f, 2, 2, 2),
                PartPose.offsetAndRotation(-0.5f, -0.8f, 0.0f, -0.25f, 0.0f, -0.1f));
        csR0_0.addOrReplaceChild("csR0_1", CubeListBuilder.create().texOffs(122, 14).addBox(-0.5f, -3.0f, -0.5f, 1, 3, 1),
                PartPose.offsetAndRotation(0.0f, -1.6f, 0.0f, -0.3f, 0.0f, 0.0f));
        PartDefinition costR1 = shell.addOrReplaceChild("costR1", CubeListBuilder.create().texOffs(22, 91).addBox(-4.5f, -1.0f, -3.5f, 9, 2, 7),
                PartPose.offsetAndRotation(-7.0f, -9.4f, -3.0f, 0.0f, -0.1f, -0.78f));
        PartDefinition csR1_0 = costR1.addOrReplaceChild("csR1_0", CubeListBuilder.create().texOffs(86, 108).addBox(-1.0f, -2.0f, -1.0f, 2, 2, 2),
                PartPose.offsetAndRotation(-0.5f, -0.8f, 0.0f, -0.25f, 0.0f, -0.1f));
        csR1_0.addOrReplaceChild("csR1_1", CubeListBuilder.create().texOffs(122, 14).addBox(-0.5f, -3.0f, -0.5f, 1, 3, 1),
                PartPose.offsetAndRotation(0.0f, -1.6f, 0.0f, -0.3f, 0.0f, 0.0f));
        PartDefinition costR2 = shell.addOrReplaceChild("costR2", CubeListBuilder.create().texOffs(22, 91).addBox(-4.5f, -1.0f, -3.5f, 9, 2, 7),
                PartPose.offsetAndRotation(-7.0f, -9.4f, 3.0f, 0.0f, 0.1f, -0.78f));
        PartDefinition csR2_0 = costR2.addOrReplaceChild("csR2_0", CubeListBuilder.create().texOffs(86, 108).addBox(-1.0f, -2.0f, -1.0f, 2, 2, 2),
                PartPose.offsetAndRotation(-0.5f, -0.8f, 0.0f, -0.25f, 0.0f, -0.1f));
        csR2_0.addOrReplaceChild("csR2_1", CubeListBuilder.create().texOffs(122, 14).addBox(-0.5f, -3.0f, -0.5f, 1, 3, 1),
                PartPose.offsetAndRotation(0.0f, -1.6f, 0.0f, -0.3f, 0.0f, 0.0f));
        PartDefinition costR3 = shell.addOrReplaceChild("costR3", CubeListBuilder.create().texOffs(22, 91).addBox(-4.5f, -1.0f, -3.5f, 9, 2, 7),
                PartPose.offsetAndRotation(-7.0f, -8.0f, 9.0f, 0.0f, 0.3f, -0.78f));
        PartDefinition csR3_0 = costR3.addOrReplaceChild("csR3_0", CubeListBuilder.create().texOffs(86, 108).addBox(-1.0f, -2.0f, -1.0f, 2, 2, 2),
                PartPose.offsetAndRotation(-0.5f, -0.8f, 0.0f, -0.25f, 0.0f, -0.1f));
        csR3_0.addOrReplaceChild("csR3_1", CubeListBuilder.create().texOffs(122, 14).addBox(-0.5f, -3.0f, -0.5f, 1, 3, 1),
                PartPose.offsetAndRotation(0.0f, -1.6f, 0.0f, -0.3f, 0.0f, 0.0f));
        PartDefinition rimR0 = shell.addOrReplaceChild("rimR0", CubeListBuilder.create().texOffs(70, 102).addBox(-3.0f, -1.0f, -2.0f, 6, 2, 4),
                PartPose.offsetAndRotation(-9.4f, -2.6f, -10.5f, 0.0f, -0.2333f, -1.05f));
        PartDefinition rsR0_0 = rimR0.addOrReplaceChild("rsR0_0", CubeListBuilder.create().texOffs(94, 108).addBox(-1.0f, -1.0f, -1.0f, 2, 1, 2),
                PartPose.offsetAndRotation(-2.6f, 0.0f, 0.0f, 0.0f, 0.0f, -0.75f));
        rsR0_0.addOrReplaceChild("rsR0_1", CubeListBuilder.create().texOffs(84, 31).addBox(-0.5f, -2.0f, -0.5f, 1, 2, 1),
                PartPose.offset(0.0f, -0.6f, 0.0f));
        PartDefinition rimR1 = shell.addOrReplaceChild("rimR1", CubeListBuilder.create().texOffs(70, 102).addBox(-3.0f, -1.0f, -2.0f, 6, 2, 4),
                PartPose.offsetAndRotation(-10.6f, -2.6f, -6.3f, 0.0f, -0.14f, -1.05f));
        PartDefinition rsR1_0 = rimR1.addOrReplaceChild("rsR1_0", CubeListBuilder.create().texOffs(94, 108).addBox(-1.0f, -1.0f, -1.0f, 2, 1, 2),
                PartPose.offsetAndRotation(-2.6f, 0.0f, 0.0f, 0.0f, 0.0f, -0.75f));
        rsR1_0.addOrReplaceChild("rsR1_1", CubeListBuilder.create().texOffs(84, 31).addBox(-0.5f, -2.0f, -0.5f, 1, 2, 1),
                PartPose.offset(0.0f, -0.6f, 0.0f));
        PartDefinition rimR2 = shell.addOrReplaceChild("rimR2", CubeListBuilder.create().texOffs(70, 102).addBox(-3.0f, -1.0f, -2.0f, 6, 2, 4),
                PartPose.offsetAndRotation(-10.6f, -2.6f, -2.1f, 0.0f, -0.0467f, -1.05f));
        PartDefinition rsR2_0 = rimR2.addOrReplaceChild("rsR2_0", CubeListBuilder.create().texOffs(94, 108).addBox(-1.0f, -1.0f, -1.0f, 2, 1, 2),
                PartPose.offsetAndRotation(-2.6f, 0.0f, 0.0f, 0.0f, 0.0f, -0.75f));
        rsR2_0.addOrReplaceChild("rsR2_1", CubeListBuilder.create().texOffs(84, 31).addBox(-0.5f, -2.0f, -0.5f, 1, 2, 1),
                PartPose.offset(0.0f, -0.6f, 0.0f));
        PartDefinition rimR3 = shell.addOrReplaceChild("rimR3", CubeListBuilder.create().texOffs(70, 102).addBox(-3.0f, -1.0f, -2.0f, 6, 2, 4),
                PartPose.offsetAndRotation(-10.6f, -2.6f, 2.1f, 0.0f, 0.0467f, -1.05f));
        PartDefinition rsR3_0 = rimR3.addOrReplaceChild("rsR3_0", CubeListBuilder.create().texOffs(94, 108).addBox(-1.0f, -1.0f, -1.0f, 2, 1, 2),
                PartPose.offsetAndRotation(-2.6f, 0.0f, 0.0f, 0.0f, 0.0f, -0.75f));
        rsR3_0.addOrReplaceChild("rsR3_1", CubeListBuilder.create().texOffs(84, 31).addBox(-0.5f, -2.0f, -0.5f, 1, 2, 1),
                PartPose.offset(0.0f, -0.6f, 0.0f));
        PartDefinition rimR4 = shell.addOrReplaceChild("rimR4", CubeListBuilder.create().texOffs(70, 102).addBox(-3.0f, -1.0f, -2.0f, 6, 2, 4),
                PartPose.offsetAndRotation(-10.6f, -2.6f, 6.3f, 0.0f, 0.14f, -1.05f));
        PartDefinition rsR4_0 = rimR4.addOrReplaceChild("rsR4_0", CubeListBuilder.create().texOffs(94, 108).addBox(-1.0f, -1.0f, -1.0f, 2, 1, 2),
                PartPose.offsetAndRotation(-2.6f, 0.0f, 0.0f, 0.0f, 0.0f, -0.75f));
        rsR4_0.addOrReplaceChild("rsR4_1", CubeListBuilder.create().texOffs(84, 31).addBox(-0.5f, -2.0f, -0.5f, 1, 2, 1),
                PartPose.offset(0.0f, -0.6f, 0.0f));
        PartDefinition rimR5 = shell.addOrReplaceChild("rimR5", CubeListBuilder.create().texOffs(70, 102).addBox(-3.0f, -1.0f, -2.0f, 6, 2, 4),
                PartPose.offsetAndRotation(-9.4f, -2.6f, 10.5f, 0.0f, 0.2333f, -1.05f));
        PartDefinition rsR5_0 = rimR5.addOrReplaceChild("rsR5_0", CubeListBuilder.create().texOffs(94, 108).addBox(-1.0f, -1.0f, -1.0f, 2, 1, 2),
                PartPose.offsetAndRotation(-2.6f, 0.0f, 0.0f, 0.0f, 0.0f, -0.75f));
        rsR5_0.addOrReplaceChild("rsR5_1", CubeListBuilder.create().texOffs(84, 31).addBox(-0.5f, -2.0f, -0.5f, 1, 2, 1),
                PartPose.offset(0.0f, -0.6f, 0.0f));
        shell.addOrReplaceChild("endB0", CubeListBuilder.create().texOffs(82, 94).addBox(-3.0f, -1.0f, -3.0f, 6, 2, 6),
                PartPose.offsetAndRotation(-6.0f, -3.4f, 12.6f, -1.0f, 0.0f, 0.0f));
        shell.addOrReplaceChild("endB1", CubeListBuilder.create().texOffs(82, 94).addBox(-3.0f, -1.0f, -3.0f, 6, 2, 6),
                PartPose.offsetAndRotation(0.0f, -3.4f, 12.6f, -1.0f, 0.0f, 0.0f));
        shell.addOrReplaceChild("endB2", CubeListBuilder.create().texOffs(82, 94).addBox(-3.0f, -1.0f, -3.0f, 6, 2, 6),
                PartPose.offsetAndRotation(6.0f, -3.4f, 12.6f, -1.0f, 0.0f, 0.0f));
        shell.addOrReplaceChild("endF0", CubeListBuilder.create().texOffs(82, 94).addBox(-3.0f, -1.0f, -3.0f, 6, 2, 6),
                PartPose.offsetAndRotation(-6.0f, -3.4f, -12.6f, 1.0f, 0.0f, 0.0f));
        shell.addOrReplaceChild("endF1", CubeListBuilder.create().texOffs(82, 94).addBox(-3.0f, -1.0f, -3.0f, 6, 2, 6),
                PartPose.offsetAndRotation(0.0f, -3.4f, -12.6f, 1.0f, 0.0f, 0.0f));
        shell.addOrReplaceChild("endF2", CubeListBuilder.create().texOffs(82, 94).addBox(-3.0f, -1.0f, -3.0f, 6, 2, 6),
                PartPose.offsetAndRotation(6.0f, -3.4f, -12.6f, 1.0f, 0.0f, 0.0f));
        PartDefinition neck = root.addOrReplaceChild("neck", CubeListBuilder.create().texOffs(88, 0).addBox(-4.0f, -4.0f, -8.0f, 8, 8, 9),
                PartPose.offsetAndRotation(0.0f, 9.5f, -8.5f, -0.95f, 0.0f, 0.0f));
        PartDefinition mane0_0 = neck.addOrReplaceChild("mane0_0", CubeListBuilder.create(),
                PartPose.offset(0.0f, -3.0f, -1.5f));
        mane0_0.addOrReplaceChild("lock0_0", CubeListBuilder.create().texOffs(112, 55).addBox(-2.0f, -7.0f, -1.0f, 4, 7, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -1.0f, 0.0f, 0.0f));
        PartDefinition mane0_1 = neck.addOrReplaceChild("mane0_1", CubeListBuilder.create(),
                PartPose.offsetAndRotation(1.9284f, -2.2981f, -1.5f, 0.0f, 0.0f, 0.6981f));
        mane0_1.addOrReplaceChild("lock0_1", CubeListBuilder.create().texOffs(112, 34).addBox(-2.0f, -9.0f, -1.0f, 4, 9, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -1.0f, 0.0f, 0.0f));
        PartDefinition mane0_2 = neck.addOrReplaceChild("mane0_2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(2.9544f, -0.5209f, -1.5f, 0.0f, 0.0f, 1.3963f));
        mane0_2.addOrReplaceChild("lock0_2", CubeListBuilder.create().texOffs(112, 45).addBox(-2.0f, -8.0f, -1.0f, 4, 8, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -1.0f, 0.0f, 0.0f));
        PartDefinition mane0_3 = neck.addOrReplaceChild("mane0_3", CubeListBuilder.create(),
                PartPose.offsetAndRotation(2.5981f, 1.5f, -1.5f, 0.0f, 0.0f, 2.0944f));
        mane0_3.addOrReplaceChild("lock0_3", CubeListBuilder.create().texOffs(112, 55).addBox(-2.0f, -7.0f, -1.0f, 4, 7, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -1.0f, 0.0f, 0.0f));
        PartDefinition mane0_4 = neck.addOrReplaceChild("mane0_4", CubeListBuilder.create(),
                PartPose.offsetAndRotation(1.0261f, 2.8191f, -1.5f, 0.0f, 0.0f, 2.7925f));
        mane0_4.addOrReplaceChild("lock0_4", CubeListBuilder.create().texOffs(112, 34).addBox(-2.0f, -9.0f, -1.0f, 4, 9, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -1.0f, 0.0f, 0.0f));
        PartDefinition mane0_5 = neck.addOrReplaceChild("mane0_5", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-1.0261f, 2.8191f, -1.5f, 0.0f, 0.0f, 3.4907f));
        mane0_5.addOrReplaceChild("lock0_5", CubeListBuilder.create().texOffs(112, 45).addBox(-2.0f, -8.0f, -1.0f, 4, 8, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -1.0f, 0.0f, 0.0f));
        PartDefinition mane0_6 = neck.addOrReplaceChild("mane0_6", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-2.5981f, 1.5f, -1.5f, 0.0f, 0.0f, 4.1888f));
        mane0_6.addOrReplaceChild("lock0_6", CubeListBuilder.create().texOffs(112, 55).addBox(-2.0f, -7.0f, -1.0f, 4, 7, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -1.0f, 0.0f, 0.0f));
        PartDefinition mane0_7 = neck.addOrReplaceChild("mane0_7", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-2.9544f, -0.5209f, -1.5f, 0.0f, 0.0f, 4.8869f));
        mane0_7.addOrReplaceChild("lock0_7", CubeListBuilder.create().texOffs(112, 34).addBox(-2.0f, -9.0f, -1.0f, 4, 9, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -1.0f, 0.0f, 0.0f));
        PartDefinition mane0_8 = neck.addOrReplaceChild("mane0_8", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-1.9284f, -2.2981f, -1.5f, 0.0f, 0.0f, 5.5851f));
        mane0_8.addOrReplaceChild("lock0_8", CubeListBuilder.create().texOffs(112, 45).addBox(-2.0f, -8.0f, -1.0f, 4, 8, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -1.0f, 0.0f, 0.0f));
        PartDefinition mane1_0 = neck.addOrReplaceChild("mane1_0", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.5209f, -2.9544f, -3.6f, 0.0f, 0.0f, 0.1745f));
        mane1_0.addOrReplaceChild("lock1_0", CubeListBuilder.create().texOffs(112, 64).addBox(-2.0f, -6.0f, -1.0f, 4, 6, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.8f, 0.0f, 0.0f));
        PartDefinition mane1_1 = neck.addOrReplaceChild("mane1_1", CubeListBuilder.create(),
                PartPose.offsetAndRotation(2.2981f, -1.9284f, -3.6f, 0.0f, 0.0f, 0.8727f));
        mane1_1.addOrReplaceChild("lock1_1", CubeListBuilder.create().texOffs(112, 45).addBox(-2.0f, -8.0f, -1.0f, 4, 8, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.8f, 0.0f, 0.0f));
        PartDefinition mane1_2 = neck.addOrReplaceChild("mane1_2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(3.0f, 0.0f, -3.6f, 0.0f, 0.0f, 1.5708f));
        mane1_2.addOrReplaceChild("lock1_2", CubeListBuilder.create().texOffs(112, 55).addBox(-2.0f, -7.0f, -1.0f, 4, 7, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.8f, 0.0f, 0.0f));
        PartDefinition mane1_3 = neck.addOrReplaceChild("mane1_3", CubeListBuilder.create(),
                PartPose.offsetAndRotation(2.2981f, 1.9284f, -3.6f, 0.0f, 0.0f, 2.2689f));
        mane1_3.addOrReplaceChild("lock1_3", CubeListBuilder.create().texOffs(112, 64).addBox(-2.0f, -6.0f, -1.0f, 4, 6, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.8f, 0.0f, 0.0f));
        PartDefinition mane1_4 = neck.addOrReplaceChild("mane1_4", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.5209f, 2.9544f, -3.6f, 0.0f, 0.0f, 2.9671f));
        mane1_4.addOrReplaceChild("lock1_4", CubeListBuilder.create().texOffs(112, 45).addBox(-2.0f, -8.0f, -1.0f, 4, 8, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.8f, 0.0f, 0.0f));
        PartDefinition mane1_5 = neck.addOrReplaceChild("mane1_5", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-1.5f, 2.5981f, -3.6f, 0.0f, 0.0f, 3.6652f));
        mane1_5.addOrReplaceChild("lock1_5", CubeListBuilder.create().texOffs(112, 55).addBox(-2.0f, -7.0f, -1.0f, 4, 7, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.8f, 0.0f, 0.0f));
        PartDefinition mane1_6 = neck.addOrReplaceChild("mane1_6", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-2.8191f, 1.0261f, -3.6f, 0.0f, 0.0f, 4.3633f));
        mane1_6.addOrReplaceChild("lock1_6", CubeListBuilder.create().texOffs(112, 64).addBox(-2.0f, -6.0f, -1.0f, 4, 6, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.8f, 0.0f, 0.0f));
        PartDefinition mane1_7 = neck.addOrReplaceChild("mane1_7", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-2.8191f, -1.0261f, -3.6f, 0.0f, 0.0f, 5.0615f));
        mane1_7.addOrReplaceChild("lock1_7", CubeListBuilder.create().texOffs(112, 45).addBox(-2.0f, -8.0f, -1.0f, 4, 8, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.8f, 0.0f, 0.0f));
        PartDefinition mane1_8 = neck.addOrReplaceChild("mane1_8", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-1.5f, -2.5981f, -3.6f, 0.0f, 0.0f, 5.7596f));
        mane1_8.addOrReplaceChild("lock1_8", CubeListBuilder.create().texOffs(112, 55).addBox(-2.0f, -7.0f, -1.0f, 4, 7, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.8f, 0.0f, 0.0f));
        PartDefinition neck2 = neck.addOrReplaceChild("neck2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0f, 0.0f, -6.0f, 0.85f, 0.0f, 0.0f));
        PartDefinition mane2_0 = neck2.addOrReplaceChild("mane2_0", CubeListBuilder.create(),
                PartPose.offsetAndRotation(1.0261f, -2.8191f, -1.5f, 0.0f, 0.0f, 0.3491f));
        mane2_0.addOrReplaceChild("lock2_0", CubeListBuilder.create().texOffs(112, 64).addBox(-2.0f, -6.0f, -1.0f, 4, 6, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.75f, 0.0f, 0.0f));
        PartDefinition mane2_1 = neck2.addOrReplaceChild("mane2_1", CubeListBuilder.create(),
                PartPose.offsetAndRotation(2.5981f, -1.5f, -1.5f, 0.0f, 0.0f, 1.0472f));
        mane2_1.addOrReplaceChild("lock2_1", CubeListBuilder.create().texOffs(112, 45).addBox(-2.0f, -8.0f, -1.0f, 4, 8, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.75f, 0.0f, 0.0f));
        PartDefinition mane2_2 = neck2.addOrReplaceChild("mane2_2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(2.9544f, 0.5209f, -1.5f, 0.0f, 0.0f, 1.7453f));
        mane2_2.addOrReplaceChild("lock2_2", CubeListBuilder.create().texOffs(112, 55).addBox(-2.0f, -7.0f, -1.0f, 4, 7, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.75f, 0.0f, 0.0f));
        PartDefinition mane2_3 = neck2.addOrReplaceChild("mane2_3", CubeListBuilder.create(),
                PartPose.offsetAndRotation(1.9284f, 2.2981f, -1.5f, 0.0f, 0.0f, 2.4435f));
        mane2_3.addOrReplaceChild("lock2_3", CubeListBuilder.create().texOffs(112, 64).addBox(-2.0f, -6.0f, -1.0f, 4, 6, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.75f, 0.0f, 0.0f));
        PartDefinition mane2_4 = neck2.addOrReplaceChild("mane2_4", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0.0f, 3.0f, -1.5f, 0.0f, 0.0f, 3.1416f));
        mane2_4.addOrReplaceChild("lock2_4", CubeListBuilder.create().texOffs(112, 45).addBox(-2.0f, -8.0f, -1.0f, 4, 8, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.75f, 0.0f, 0.0f));
        PartDefinition mane2_5 = neck2.addOrReplaceChild("mane2_5", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-1.9284f, 2.2981f, -1.5f, 0.0f, 0.0f, 3.8397f));
        mane2_5.addOrReplaceChild("lock2_5", CubeListBuilder.create().texOffs(112, 55).addBox(-2.0f, -7.0f, -1.0f, 4, 7, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.75f, 0.0f, 0.0f));
        PartDefinition mane2_6 = neck2.addOrReplaceChild("mane2_6", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-2.9544f, 0.5209f, -1.5f, 0.0f, 0.0f, 4.5379f));
        mane2_6.addOrReplaceChild("lock2_6", CubeListBuilder.create().texOffs(112, 64).addBox(-2.0f, -6.0f, -1.0f, 4, 6, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.75f, 0.0f, 0.0f));
        PartDefinition mane2_7 = neck2.addOrReplaceChild("mane2_7", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-2.5981f, -1.5f, -1.5f, 0.0f, 0.0f, 5.236f));
        mane2_7.addOrReplaceChild("lock2_7", CubeListBuilder.create().texOffs(112, 45).addBox(-2.0f, -8.0f, -1.0f, 4, 8, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.75f, 0.0f, 0.0f));
        PartDefinition mane2_8 = neck2.addOrReplaceChild("mane2_8", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-1.0261f, -2.8191f, -1.5f, 0.0f, 0.0f, 5.9341f));
        mane2_8.addOrReplaceChild("lock2_8", CubeListBuilder.create().texOffs(112, 55).addBox(-2.0f, -7.0f, -1.0f, 4, 7, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.75f, 0.0f, 0.0f));
        PartDefinition head = neck2.addOrReplaceChild("head", CubeListBuilder.create().texOffs(88, 17).addBox(-4.0f, -4.0f, -9.0f, 8, 8, 9).texOffs(64, 85).addBox(-3.0f, 0.0f, -14.0f, 6, 4, 5).texOffs(42, 81).addBox(-2.5f, 3.2f, -8.0f, 5, 4, 6),
                PartPose.offset(0.0f, -1.0f, -4.5f));
        PartDefinition jaw = head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(86, 73).addBox(-3.0f, 0.0f, -9.0f, 6, 2, 9).texOffs(0, 101).addBox(-1.5f, -0.8f, -8.0f, 3, 1, 7),
                PartPose.offsetAndRotation(0.0f, 4.0f, -3.0f, 0.3f, 0.0f, 0.0f));
        jaw.addOrReplaceChild("jL", CubeListBuilder.create().texOffs(122, 0).addBox(-0.5f, -4.0f, -0.5f, 1, 4, 1),
                PartPose.offset(2.3f, 0.2f, -8.4f));
        jaw.addOrReplaceChild("jR", CubeListBuilder.create().texOffs(122, 0).addBox(-0.5f, -4.0f, -0.5f, 1, 4, 1),
                PartPose.offset(-2.3f, 0.2f, -8.4f));
        jaw.addOrReplaceChild("jsL6", CubeListBuilder.create().texOffs(122, 26).addBox(-0.5f, -2.0f, -0.5f, 1, 2, 1),
                PartPose.offset(2.5f, 0.2f, -6.4f));
        jaw.addOrReplaceChild("jsL4", CubeListBuilder.create().texOffs(122, 26).addBox(-0.5f, -2.0f, -0.5f, 1, 2, 1),
                PartPose.offset(2.5f, 0.2f, -4.6f));
        jaw.addOrReplaceChild("jsR6", CubeListBuilder.create().texOffs(122, 26).addBox(-0.5f, -2.0f, -0.5f, 1, 2, 1),
                PartPose.offset(-2.5f, 0.2f, -6.4f));
        jaw.addOrReplaceChild("jsR4", CubeListBuilder.create().texOffs(122, 26).addBox(-0.5f, -2.0f, -0.5f, 1, 2, 1),
                PartPose.offset(-2.5f, 0.2f, -4.6f));
        jaw.addOrReplaceChild("beard", CubeListBuilder.create().texOffs(116, 72).addBox(-2.0f, 0.0f, -1.0f, 4, 5, 2),
                PartPose.offsetAndRotation(0.0f, 1.6f, -6.0f, -0.25f, 0.0f, 0.0f));
        head.addOrReplaceChild("browL", CubeListBuilder.create().texOffs(64, 57).addBox(-2.5f, -1.0f, -1.0f, 5, 2, 2),
                PartPose.offsetAndRotation(2.6f, -1.7f, -8.6f, 0.15f, 0.0f, -0.42f));
        head.addOrReplaceChild("browR", CubeListBuilder.create().texOffs(64, 57).addBox(-2.5f, -1.0f, -1.0f, 5, 2, 2),
                PartPose.offsetAndRotation(-2.6f, -1.7f, -8.6f, 0.15f, 0.0f, 0.42f));
        PartDefinition hornL_0 = head.addOrReplaceChild("hornL_0", CubeListBuilder.create().texOffs(90, 102).addBox(-1.5f, -3.0f, -1.5f, 3, 3, 3),
                PartPose.offsetAndRotation(3.6f, -3.4f, -3.0f, -0.35f, 0.0f, 0.95f));
        PartDefinition hornL_1 = hornL_0.addOrReplaceChild("hornL_1", CubeListBuilder.create().texOffs(114, 102).addBox(-1.5f, -3.0f, -1.5f, 3, 3, 3),
                PartPose.offsetAndRotation(0.0f, -2.6f, 0.0f, 0.12f, 0.0f, -0.42f));
        PartDefinition hornL_2 = hornL_1.addOrReplaceChild("hornL_2", CubeListBuilder.create().texOffs(20, 108).addBox(-1.0f, -4.0f, -1.0f, 2, 4, 2),
                PartPose.offsetAndRotation(0.0f, -2.6f, 0.0f, 0.12f, 0.0f, -0.42f));
        hornL_2.addOrReplaceChild("hornL_3", CubeListBuilder.create().texOffs(122, 10).addBox(-0.5f, -3.0f, -0.5f, 1, 3, 1),
                PartPose.offsetAndRotation(0.0f, -3.6f, 0.0f, 0.12f, 0.0f, -0.42f));
        PartDefinition hornR_0 = head.addOrReplaceChild("hornR_0", CubeListBuilder.create().texOffs(90, 102).addBox(-1.5f, -3.0f, -1.5f, 3, 3, 3),
                PartPose.offsetAndRotation(-3.6f, -3.4f, -3.0f, -0.35f, 0.0f, -0.95f));
        PartDefinition hornR_1 = hornR_0.addOrReplaceChild("hornR_1", CubeListBuilder.create().texOffs(114, 102).addBox(-1.5f, -3.0f, -1.5f, 3, 3, 3),
                PartPose.offsetAndRotation(0.0f, -2.6f, 0.0f, 0.12f, 0.0f, 0.42f));
        PartDefinition hornR_2 = hornR_1.addOrReplaceChild("hornR_2", CubeListBuilder.create().texOffs(20, 108).addBox(-1.0f, -4.0f, -1.0f, 2, 4, 2),
                PartPose.offsetAndRotation(0.0f, -2.6f, 0.0f, 0.12f, 0.0f, 0.42f));
        hornR_2.addOrReplaceChild("hornR_3", CubeListBuilder.create().texOffs(122, 10).addBox(-0.5f, -3.0f, -0.5f, 1, 3, 1),
                PartPose.offsetAndRotation(0.0f, -3.6f, 0.0f, 0.12f, 0.0f, 0.42f));
        head.addOrReplaceChild("eyeL", CubeListBuilder.create().texOffs(54, 91).addBox(-1.0f, -0.5f, -1.2f, 2, 1, 2),
                PartPose.offsetAndRotation(3.1f, -0.7f, -8.1f, 0.0f, 0.0f, -0.3f));
        head.addOrReplaceChild("eyeR", CubeListBuilder.create().texOffs(54, 91).addBox(-1.0f, -0.5f, -1.2f, 2, 1, 2),
                PartPose.offsetAndRotation(-3.1f, -0.7f, -8.1f, 0.0f, 0.0f, 0.3f));
        head.addOrReplaceChild("fL", CubeListBuilder.create().texOffs(122, 5).addBox(-0.5f, 0.0f, -0.5f, 1, 4, 1),
                PartPose.offset(2.4f, 3.6f, -13.0f));
        head.addOrReplaceChild("fR", CubeListBuilder.create().texOffs(122, 5).addBox(-0.5f, 0.0f, -0.5f, 1, 4, 1),
                PartPose.offset(-2.4f, 3.6f, -13.0f));
        head.addOrReplaceChild("ft0", CubeListBuilder.create().texOffs(122, 29).addBox(-0.5f, 0.0f, -0.5f, 1, 2, 1),
                PartPose.offset(-0.8f, 3.6f, -13.2f));
        head.addOrReplaceChild("ft1", CubeListBuilder.create().texOffs(122, 29).addBox(-0.5f, 0.0f, -0.5f, 1, 2, 1),
                PartPose.offset(0.8f, 3.6f, -13.2f));
        head.addOrReplaceChild("fsL11", CubeListBuilder.create().texOffs(122, 29).addBox(-0.5f, 0.0f, -0.5f, 1, 2, 1),
                PartPose.offset(2.6f, 3.6f, -11.0f));
        head.addOrReplaceChild("fsL9", CubeListBuilder.create().texOffs(122, 29).addBox(-0.5f, 0.0f, -0.5f, 1, 2, 1),
                PartPose.offset(2.6f, 3.6f, -9.4f));
        head.addOrReplaceChild("fsR11", CubeListBuilder.create().texOffs(122, 29).addBox(-0.5f, 0.0f, -0.5f, 1, 2, 1),
                PartPose.offset(-2.6f, 3.6f, -11.0f));
        head.addOrReplaceChild("fsR9", CubeListBuilder.create().texOffs(122, 29).addBox(-0.5f, 0.0f, -0.5f, 1, 2, 1),
                PartPose.offset(-2.6f, 3.6f, -9.4f));
        head.addOrReplaceChild("ridge", CubeListBuilder.create().texOffs(106, 93).addBox(-1.0f, -1.0f, -4.0f, 2, 1, 8),
                PartPose.offset(0.0f, -4.0f, -5.0f));
        PartDefinition tail = root.addOrReplaceChild("tail", CubeListBuilder.create(),
                PartPose.offset(0.0f, 12.5f, 11.0f));
        PartDefinition t0 = tail.addOrReplaceChild("t0", CubeListBuilder.create().texOffs(84, 34).addBox(-3.5f, -3.5f, 0.0f, 7, 7, 7),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.1f, 0.0f, 0.0f));
        PartDefinition t1 = t0.addOrReplaceChild("t1", CubeListBuilder.create().texOffs(84, 48).addBox(-3.0f, -3.0f, 0.0f, 6, 6, 7),
                PartPose.offsetAndRotation(0.0f, 0.0f, 6.4f, 0.45f, 0.0f, 0.0f));
        PartDefinition t2 = t1.addOrReplaceChild("t2", CubeListBuilder.create().texOffs(88, 61).addBox(-2.5f, -2.5f, 0.0f, 5, 5, 7),
                PartPose.offsetAndRotation(0.0f, 0.0f, 6.4f, 0.55f, 0.0f, 0.0f));
        PartDefinition t3 = t2.addOrReplaceChild("t3", CubeListBuilder.create().texOffs(0, 81).addBox(-2.0f, -2.0f, 0.0f, 4, 4, 7),
                PartPose.offsetAndRotation(0.0f, 0.0f, 6.4f, 0.5f, 0.0f, 0.0f));
        PartDefinition t4 = t3.addOrReplaceChild("t4", CubeListBuilder.create().texOffs(86, 84).addBox(-1.5f, -1.5f, 0.0f, 3, 3, 7),
                PartPose.offsetAndRotation(0.0f, 0.0f, 6.4f, 0.55f, 0.0f, 0.0f));
        PartDefinition t5 = t4.addOrReplaceChild("t5", CubeListBuilder.create().texOffs(22, 81).addBox(-2.5f, -2.5f, 0.0f, 5, 5, 5),
                PartPose.offsetAndRotation(0.0f, 0.0f, 5.4f, 0.75f, 0.0f, 0.0f));
        PartDefinition sting_0 = t5.addOrReplaceChild("sting_0", CubeListBuilder.create().texOffs(116, 79).addBox(-1.5f, -2.0f, -1.5f, 3, 2, 3),
                PartPose.offsetAndRotation(0.0f, -0.5f, 4.4f, -1.9f, 0.0f, 0.0f));
        PartDefinition sting_1 = sting_0.addOrReplaceChild("sting_1", CubeListBuilder.create().texOffs(28, 108).addBox(-1.0f, -3.0f, -1.0f, 2, 3, 2),
                PartPose.offsetAndRotation(0.0f, -1.6f, 0.0f, -0.35f, 0.0f, 0.0f));
        sting_1.addOrReplaceChild("sting_2", CubeListBuilder.create().texOffs(122, 18).addBox(-0.5f, -3.0f, -0.5f, 1, 3, 1),
                PartPose.offsetAndRotation(0.0f, -2.6f, 0.0f, -0.35f, 0.0f, 0.0f));
        PartDefinition ts4_0 = t4.addOrReplaceChild("ts4_0", CubeListBuilder.create().texOffs(94, 108).addBox(-1.0f, -1.0f, -1.0f, 2, 1, 2),
                PartPose.offsetAndRotation(0.0f, -1.3f, 4.0f, -0.5f, 0.0f, 0.0f));
        ts4_0.addOrReplaceChild("ts4_1", CubeListBuilder.create().texOffs(84, 31).addBox(-0.5f, -2.0f, -0.5f, 1, 2, 1),
                PartPose.offset(0.0f, -0.6f, 0.0f));
        PartDefinition ts3_0 = t3.addOrReplaceChild("ts3_0", CubeListBuilder.create().texOffs(94, 108).addBox(-1.0f, -1.0f, -1.0f, 2, 1, 2),
                PartPose.offsetAndRotation(0.0f, -1.8f, 4.0f, -0.5f, 0.0f, 0.0f));
        ts3_0.addOrReplaceChild("ts3_1", CubeListBuilder.create().texOffs(84, 31).addBox(-0.5f, -2.0f, -0.5f, 1, 2, 1),
                PartPose.offset(0.0f, -0.6f, 0.0f));
        PartDefinition ts2_0 = t2.addOrReplaceChild("ts2_0", CubeListBuilder.create().texOffs(94, 108).addBox(-1.0f, -1.0f, -1.0f, 2, 1, 2),
                PartPose.offsetAndRotation(0.0f, -2.3f, 4.0f, -0.5f, 0.0f, 0.0f));
        ts2_0.addOrReplaceChild("ts2_1", CubeListBuilder.create().texOffs(84, 31).addBox(-0.5f, -2.0f, -0.5f, 1, 2, 1),
                PartPose.offset(0.0f, -0.6f, 0.0f));
        PartDefinition ts1_0 = t1.addOrReplaceChild("ts1_0", CubeListBuilder.create().texOffs(94, 108).addBox(-1.0f, -1.0f, -1.0f, 2, 1, 2),
                PartPose.offsetAndRotation(0.0f, -2.8f, 4.0f, -0.5f, 0.0f, 0.0f));
        ts1_0.addOrReplaceChild("ts1_1", CubeListBuilder.create().texOffs(84, 31).addBox(-0.5f, -2.0f, -0.5f, 1, 2, 1),
                PartPose.offset(0.0f, -0.6f, 0.0f));
        PartDefinition ts0_0 = t0.addOrReplaceChild("ts0_0", CubeListBuilder.create().texOffs(94, 108).addBox(-1.0f, -1.0f, -1.0f, 2, 1, 2),
                PartPose.offsetAndRotation(0.0f, -3.3f, 4.0f, -0.5f, 0.0f, 0.0f));
        ts0_0.addOrReplaceChild("ts0_1", CubeListBuilder.create().texOffs(84, 31).addBox(-0.5f, -2.0f, -0.5f, 1, 2, 1),
                PartPose.offset(0.0f, -0.6f, 0.0f));
        PartDefinition fl = root.addOrReplaceChild("fl", CubeListBuilder.create().texOffs(64, 61).addBox(-3.0f, -2.0f, -3.0f, 6, 6, 6),
                PartPose.offsetAndRotation(9.0f, 17.0f, -9.0f, 0.0f, 0.0f, -0.18f));
        PartDefinition fl_shin = fl.addOrReplaceChild("fl_shin", CubeListBuilder.create().texOffs(106, 84).addBox(-3.0f, 0.0f, -2.5f, 6, 4, 5),
                PartPose.offsetAndRotation(0.5f, 3.6f, 0.0f, 0.0f, 0.0f, 0.18f));
        PartDefinition fl_paw = fl_shin.addOrReplaceChild("fl_paw", CubeListBuilder.create().texOffs(20, 100).addBox(-3.5f, 0.0f, -4.0f, 7, 2, 6),
                PartPose.offset(0.0f, 1.6f, 0.0f));
        fl_paw.addOrReplaceChild("fl_claw0", CubeListBuilder.create().texOffs(70, 108).addBox(-0.5f, -1.2f, -3.0f, 1, 2, 3),
                PartPose.offsetAndRotation(-2.5f, 0.0f, -3.4f, 0.12f, 0.0f, 0.0f));
        fl_paw.addOrReplaceChild("fl_claw1", CubeListBuilder.create().texOffs(70, 108).addBox(-0.5f, -1.2f, -3.0f, 1, 2, 3),
                PartPose.offsetAndRotation(-0.8333f, 0.0f, -3.4f, 0.12f, 0.0f, 0.0f));
        fl_paw.addOrReplaceChild("fl_claw2", CubeListBuilder.create().texOffs(70, 108).addBox(-0.5f, -1.2f, -3.0f, 1, 2, 3),
                PartPose.offsetAndRotation(0.8333f, 0.0f, -3.4f, 0.12f, 0.0f, 0.0f));
        fl_paw.addOrReplaceChild("fl_claw3", CubeListBuilder.create().texOffs(70, 108).addBox(-0.5f, -1.2f, -3.0f, 1, 2, 3),
                PartPose.offsetAndRotation(2.5f, 0.0f, -3.4f, 0.12f, 0.0f, 0.0f));
        PartDefinition fr = root.addOrReplaceChild("fr", CubeListBuilder.create().texOffs(64, 61).addBox(-3.0f, -2.0f, -3.0f, 6, 6, 6),
                PartPose.offsetAndRotation(-9.0f, 17.0f, -9.0f, 0.0f, 0.0f, 0.18f));
        PartDefinition fr_shin = fr.addOrReplaceChild("fr_shin", CubeListBuilder.create().texOffs(106, 84).addBox(-3.0f, 0.0f, -2.5f, 6, 4, 5),
                PartPose.offsetAndRotation(-0.5f, 3.6f, 0.0f, 0.0f, 0.0f, -0.18f));
        PartDefinition fr_paw = fr_shin.addOrReplaceChild("fr_paw", CubeListBuilder.create().texOffs(20, 100).addBox(-3.5f, 0.0f, -4.0f, 7, 2, 6),
                PartPose.offset(0.0f, 1.6f, 0.0f));
        fr_paw.addOrReplaceChild("fr_claw0", CubeListBuilder.create().texOffs(70, 108).addBox(-0.5f, -1.2f, -3.0f, 1, 2, 3),
                PartPose.offsetAndRotation(-2.5f, 0.0f, -3.4f, 0.12f, 0.0f, 0.0f));
        fr_paw.addOrReplaceChild("fr_claw1", CubeListBuilder.create().texOffs(70, 108).addBox(-0.5f, -1.2f, -3.0f, 1, 2, 3),
                PartPose.offsetAndRotation(-0.8333f, 0.0f, -3.4f, 0.12f, 0.0f, 0.0f));
        fr_paw.addOrReplaceChild("fr_claw2", CubeListBuilder.create().texOffs(70, 108).addBox(-0.5f, -1.2f, -3.0f, 1, 2, 3),
                PartPose.offsetAndRotation(0.8333f, 0.0f, -3.4f, 0.12f, 0.0f, 0.0f));
        fr_paw.addOrReplaceChild("fr_claw3", CubeListBuilder.create().texOffs(70, 108).addBox(-0.5f, -1.2f, -3.0f, 1, 2, 3),
                PartPose.offsetAndRotation(2.5f, 0.0f, -3.4f, 0.12f, 0.0f, 0.0f));
        PartDefinition ml = root.addOrReplaceChild("ml", CubeListBuilder.create().texOffs(64, 73).addBox(-2.5f, -2.0f, -3.0f, 5, 6, 6),
                PartPose.offsetAndRotation(9.4f, 17.0f, 0.0f, 0.0f, 0.0f, -0.18f));
        PartDefinition ml_shin = ml.addOrReplaceChild("ml_shin", CubeListBuilder.create().texOffs(0, 92).addBox(-2.5f, 0.0f, -2.5f, 5, 4, 5),
                PartPose.offsetAndRotation(0.5f, 3.6f, 0.0f, 0.0f, 0.0f, 0.18f));
        PartDefinition ml_paw = ml_shin.addOrReplaceChild("ml_paw", CubeListBuilder.create().texOffs(46, 102).addBox(-3.0f, 0.0f, -4.0f, 6, 2, 6),
                PartPose.offset(0.0f, 1.6f, 0.0f));
        ml_paw.addOrReplaceChild("ml_claw0", CubeListBuilder.create().texOffs(70, 108).addBox(-0.5f, -1.2f, -3.0f, 1, 2, 3),
                PartPose.offsetAndRotation(-2.0f, 0.0f, -3.4f, 0.12f, 0.0f, 0.0f));
        ml_paw.addOrReplaceChild("ml_claw1", CubeListBuilder.create().texOffs(70, 108).addBox(-0.5f, -1.2f, -3.0f, 1, 2, 3),
                PartPose.offsetAndRotation(-0.6667f, 0.0f, -3.4f, 0.12f, 0.0f, 0.0f));
        ml_paw.addOrReplaceChild("ml_claw2", CubeListBuilder.create().texOffs(70, 108).addBox(-0.5f, -1.2f, -3.0f, 1, 2, 3),
                PartPose.offsetAndRotation(0.6667f, 0.0f, -3.4f, 0.12f, 0.0f, 0.0f));
        ml_paw.addOrReplaceChild("ml_claw3", CubeListBuilder.create().texOffs(70, 108).addBox(-0.5f, -1.2f, -3.0f, 1, 2, 3),
                PartPose.offsetAndRotation(2.0f, 0.0f, -3.4f, 0.12f, 0.0f, 0.0f));
        PartDefinition mr = root.addOrReplaceChild("mr", CubeListBuilder.create().texOffs(64, 73).addBox(-2.5f, -2.0f, -3.0f, 5, 6, 6),
                PartPose.offsetAndRotation(-9.4f, 17.0f, 0.0f, 0.0f, 0.0f, 0.18f));
        PartDefinition mr_shin = mr.addOrReplaceChild("mr_shin", CubeListBuilder.create().texOffs(0, 92).addBox(-2.5f, 0.0f, -2.5f, 5, 4, 5),
                PartPose.offsetAndRotation(-0.5f, 3.6f, 0.0f, 0.0f, 0.0f, -0.18f));
        PartDefinition mr_paw = mr_shin.addOrReplaceChild("mr_paw", CubeListBuilder.create().texOffs(46, 102).addBox(-3.0f, 0.0f, -4.0f, 6, 2, 6),
                PartPose.offset(0.0f, 1.6f, 0.0f));
        mr_paw.addOrReplaceChild("mr_claw0", CubeListBuilder.create().texOffs(70, 108).addBox(-0.5f, -1.2f, -3.0f, 1, 2, 3),
                PartPose.offsetAndRotation(-2.0f, 0.0f, -3.4f, 0.12f, 0.0f, 0.0f));
        mr_paw.addOrReplaceChild("mr_claw1", CubeListBuilder.create().texOffs(70, 108).addBox(-0.5f, -1.2f, -3.0f, 1, 2, 3),
                PartPose.offsetAndRotation(-0.6667f, 0.0f, -3.4f, 0.12f, 0.0f, 0.0f));
        mr_paw.addOrReplaceChild("mr_claw2", CubeListBuilder.create().texOffs(70, 108).addBox(-0.5f, -1.2f, -3.0f, 1, 2, 3),
                PartPose.offsetAndRotation(0.6667f, 0.0f, -3.4f, 0.12f, 0.0f, 0.0f));
        mr_paw.addOrReplaceChild("mr_claw3", CubeListBuilder.create().texOffs(70, 108).addBox(-0.5f, -1.2f, -3.0f, 1, 2, 3),
                PartPose.offsetAndRotation(2.0f, 0.0f, -3.4f, 0.12f, 0.0f, 0.0f));
        PartDefinition bl = root.addOrReplaceChild("bl", CubeListBuilder.create().texOffs(64, 61).addBox(-3.0f, -2.0f, -3.0f, 6, 6, 6),
                PartPose.offsetAndRotation(9.0f, 17.0f, 9.0f, 0.0f, 0.0f, -0.18f));
        PartDefinition bl_shin = bl.addOrReplaceChild("bl_shin", CubeListBuilder.create().texOffs(106, 84).addBox(-3.0f, 0.0f, -2.5f, 6, 4, 5),
                PartPose.offsetAndRotation(0.5f, 3.6f, 0.0f, 0.0f, 0.0f, 0.18f));
        PartDefinition bl_paw = bl_shin.addOrReplaceChild("bl_paw", CubeListBuilder.create().texOffs(20, 100).addBox(-3.5f, 0.0f, -4.0f, 7, 2, 6),
                PartPose.offset(0.0f, 1.6f, 0.0f));
        bl_paw.addOrReplaceChild("bl_claw0", CubeListBuilder.create().texOffs(70, 108).addBox(-0.5f, -1.2f, -3.0f, 1, 2, 3),
                PartPose.offsetAndRotation(-2.5f, 0.0f, -3.4f, 0.12f, 0.0f, 0.0f));
        bl_paw.addOrReplaceChild("bl_claw1", CubeListBuilder.create().texOffs(70, 108).addBox(-0.5f, -1.2f, -3.0f, 1, 2, 3),
                PartPose.offsetAndRotation(-0.8333f, 0.0f, -3.4f, 0.12f, 0.0f, 0.0f));
        bl_paw.addOrReplaceChild("bl_claw2", CubeListBuilder.create().texOffs(70, 108).addBox(-0.5f, -1.2f, -3.0f, 1, 2, 3),
                PartPose.offsetAndRotation(0.8333f, 0.0f, -3.4f, 0.12f, 0.0f, 0.0f));
        bl_paw.addOrReplaceChild("bl_claw3", CubeListBuilder.create().texOffs(70, 108).addBox(-0.5f, -1.2f, -3.0f, 1, 2, 3),
                PartPose.offsetAndRotation(2.5f, 0.0f, -3.4f, 0.12f, 0.0f, 0.0f));
        PartDefinition br = root.addOrReplaceChild("br", CubeListBuilder.create().texOffs(64, 61).addBox(-3.0f, -2.0f, -3.0f, 6, 6, 6),
                PartPose.offsetAndRotation(-9.0f, 17.0f, 9.0f, 0.0f, 0.0f, 0.18f));
        PartDefinition br_shin = br.addOrReplaceChild("br_shin", CubeListBuilder.create().texOffs(106, 84).addBox(-3.0f, 0.0f, -2.5f, 6, 4, 5),
                PartPose.offsetAndRotation(-0.5f, 3.6f, 0.0f, 0.0f, 0.0f, -0.18f));
        PartDefinition br_paw = br_shin.addOrReplaceChild("br_paw", CubeListBuilder.create().texOffs(20, 100).addBox(-3.5f, 0.0f, -4.0f, 7, 2, 6),
                PartPose.offset(0.0f, 1.6f, 0.0f));
        br_paw.addOrReplaceChild("br_claw0", CubeListBuilder.create().texOffs(70, 108).addBox(-0.5f, -1.2f, -3.0f, 1, 2, 3),
                PartPose.offsetAndRotation(-2.5f, 0.0f, -3.4f, 0.12f, 0.0f, 0.0f));
        br_paw.addOrReplaceChild("br_claw1", CubeListBuilder.create().texOffs(70, 108).addBox(-0.5f, -1.2f, -3.0f, 1, 2, 3),
                PartPose.offsetAndRotation(-0.8333f, 0.0f, -3.4f, 0.12f, 0.0f, 0.0f));
        br_paw.addOrReplaceChild("br_claw2", CubeListBuilder.create().texOffs(70, 108).addBox(-0.5f, -1.2f, -3.0f, 1, 2, 3),
                PartPose.offsetAndRotation(0.8333f, 0.0f, -3.4f, 0.12f, 0.0f, 0.0f));
        br_paw.addOrReplaceChild("br_claw3", CubeListBuilder.create().texOffs(70, 108).addBox(-0.5f, -1.2f, -3.0f, 1, 2, 3),
                PartPose.offsetAndRotation(2.5f, 0.0f, -3.4f, 0.12f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 128, 128);
    }
}
