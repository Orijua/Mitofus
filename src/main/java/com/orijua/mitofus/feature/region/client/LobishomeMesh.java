package com.orijua.mitofus.feature.region.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * The Lobishome's shape, written by the art generator together with its texture.
 * Do not edit by hand: change the generator. {@link LobishomeModel} moves it.
 */
final class LobishomeMesh {
    private LobishomeMesh() {
    }

    static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create(),
                PartPose.offset(0.0f, 14.0f, 2.0f));
        PartDefinition trunk = body.addOrReplaceChild("trunk", CubeListBuilder.create(),
                PartPose.offset(0.0f, -14.0f, -2.0f));
        trunk.addOrReplaceChild("chest", CubeListBuilder.create().texOffs(0, 0).addBox(-4.5f, -3.6f, -4.0f, 9, 7, 8),
                PartPose.offsetAndRotation(0.0f, 12.2f, -1.0f, 0.06f, 0.0f, 0.0f));
        trunk.addOrReplaceChild("waist", CubeListBuilder.create().texOffs(92, 11).addBox(-3.0f, -2.2f, -2.5f, 6, 5, 5),
                PartPose.offsetAndRotation(0.0f, 12.6f, 4.5f, 0.02f, 0.0f, 0.0f));
        trunk.addOrReplaceChild("hips", CubeListBuilder.create().texOffs(92, 0).addBox(-3.5f, -2.6f, -2.5f, 7, 6, 5),
                PartPose.offsetAndRotation(0.0f, 13.4f, 8.2f, -0.12f, 0.0f, 0.0f));
        trunk.addOrReplaceChild("hackle0", CubeListBuilder.create().texOffs(0, 22).addBox(-3.5f, -4.0f, -0.5f, 7, 4, 1),
                PartPose.offsetAndRotation(0.0f, 9.6f, -4.8f, -0.5f, 0.0f, 0.0f));
        trunk.addOrReplaceChild("hackle1", CubeListBuilder.create().texOffs(114, 18).addBox(-3.0f, -5.0f, -0.5f, 6, 5, 1),
                PartPose.offsetAndRotation(0.0f, 8.7f, -2.6f, -0.75f, 0.0f, 0.0f));
        trunk.addOrReplaceChild("hackle2", CubeListBuilder.create().texOffs(52, 20).addBox(-2.5f, -5.0f, -0.5f, 5, 5, 1),
                PartPose.offsetAndRotation(0.0f, 8.6f, 0.0f, -0.95f, 0.0f, 0.0f));
        trunk.addOrReplaceChild("hackle3", CubeListBuilder.create().texOffs(102, 21).addBox(-2.0f, -4.0f, -0.5f, 4, 4, 1),
                PartPose.offsetAndRotation(0.0f, 9.2f, 2.4f, -1.05f, 0.0f, 0.0f));
        trunk.addOrReplaceChild("hackle4", CubeListBuilder.create().texOffs(70, 26).addBox(-1.5f, -4.0f, -0.5f, 3, 4, 1),
                PartPose.offsetAndRotation(0.0f, 10.6f, 5.0f, -1.1f, 0.0f, 0.0f));
        trunk.addOrReplaceChild("shirtL0", CubeListBuilder.create().texOffs(112, 24).addBox(-2.0f, 0.0f, -0.5f, 4, 4, 1),
                PartPose.offsetAndRotation(4.3f, 15.0f, -1.6f, 0.0f, 1.57f, 0.0f));
        trunk.addOrReplaceChild("shirtL1", CubeListBuilder.create().texOffs(102, 26).addBox(-1.5f, 0.0f, -0.5f, 3, 3, 1),
                PartPose.offsetAndRotation(3.6f, 14.4f, 3.0f, 0.0f, 1.57f, 0.0f));
        trunk.addOrReplaceChild("shirtR0", CubeListBuilder.create().texOffs(112, 24).addBox(-2.0f, 0.0f, -0.5f, 4, 4, 1),
                PartPose.offsetAndRotation(-4.3f, 15.0f, -1.6f, 0.0f, -1.57f, 0.0f));
        trunk.addOrReplaceChild("shirtR1", CubeListBuilder.create().texOffs(102, 26).addBox(-1.5f, 0.0f, -0.5f, 3, 3, 1),
                PartPose.offsetAndRotation(-3.6f, 14.4f, 3.0f, 0.0f, -1.57f, 0.0f));
        PartDefinition neck = trunk.addOrReplaceChild("neck", CubeListBuilder.create().texOffs(34, 12).addBox(-2.5f, -2.5f, -3.0f, 5, 5, 4),
                PartPose.offsetAndRotation(0.0f, 11.4f, -4.6f, 0.05f, 0.0f, 0.0f));
        PartDefinition mane0 = neck.addOrReplaceChild("mane0", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-1.9388f, 1.7323f, 0.4f, 0.0f, 0.0f, -2.3f));
        mane0.addOrReplaceChild("manet0", CubeListBuilder.create().texOffs(64, 20).addBox(-2.0f, -5.0f, -0.5f, 4, 5, 1),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.95f, 0.0f, 0.0f));
        PartDefinition mane1 = neck.addOrReplaceChild("mane1", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-2.5982f, -0.0974f, 0.4f, 0.0f, 0.0f, -1.5333f));
        mane1.addOrReplaceChild("manet1", CubeListBuilder.create().texOffs(64, 20).addBox(-2.0f, -5.0f, -0.5f, 4, 5, 1),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.95f, 0.0f, 0.0f));
        PartDefinition mane2 = neck.addOrReplaceChild("mane2", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-1.8037f, -1.8726f, 0.4f, 0.0f, 0.0f, -0.7667f));
        mane2.addOrReplaceChild("manet2", CubeListBuilder.create().texOffs(64, 20).addBox(-2.0f, -5.0f, -0.5f, 4, 5, 1),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.95f, 0.0f, 0.0f));
        PartDefinition mane3 = neck.addOrReplaceChild("mane3", CubeListBuilder.create(),
                PartPose.offset(0.0f, -2.6f, 0.4f));
        mane3.addOrReplaceChild("manet3", CubeListBuilder.create().texOffs(64, 20).addBox(-2.0f, -5.0f, -0.5f, 4, 5, 1),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.95f, 0.0f, 0.0f));
        PartDefinition mane4 = neck.addOrReplaceChild("mane4", CubeListBuilder.create(),
                PartPose.offsetAndRotation(1.8037f, -1.8726f, 0.4f, 0.0f, 0.0f, 0.7667f));
        mane4.addOrReplaceChild("manet4", CubeListBuilder.create().texOffs(64, 20).addBox(-2.0f, -5.0f, -0.5f, 4, 5, 1),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.95f, 0.0f, 0.0f));
        PartDefinition mane5 = neck.addOrReplaceChild("mane5", CubeListBuilder.create(),
                PartPose.offsetAndRotation(2.5982f, -0.0974f, 0.4f, 0.0f, 0.0f, 1.5333f));
        mane5.addOrReplaceChild("manet5", CubeListBuilder.create().texOffs(64, 20).addBox(-2.0f, -5.0f, -0.5f, 4, 5, 1),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.95f, 0.0f, 0.0f));
        PartDefinition mane6 = neck.addOrReplaceChild("mane6", CubeListBuilder.create(),
                PartPose.offsetAndRotation(1.9388f, 1.7323f, 0.4f, 0.0f, 0.0f, 2.3f));
        mane6.addOrReplaceChild("manet6", CubeListBuilder.create().texOffs(64, 20).addBox(-2.0f, -5.0f, -0.5f, 4, 5, 1),
                PartPose.offsetAndRotation(0.0f, 0.0f, 0.0f, -0.95f, 0.0f, 0.0f));
        PartDefinition head = neck.addOrReplaceChild("head", CubeListBuilder.create().texOffs(34, 0).addBox(-3.0f, -3.0f, -5.5f, 6, 6, 6).texOffs(52, 12).addBox(-2.0f, -0.4f, -9.5f, 4, 3, 5),
                PartPose.offsetAndRotation(0.0f, -0.6f, -2.6f, 0.16f, 0.0f, 0.0f));
        PartDefinition jaw = head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(16, 15).addBox(-1.5f, 0.0f, -6.0f, 3, 1, 6).texOffs(16, 22).addBox(-2.0f, 0.0f, -2.0f, 4, 2, 3),
                PartPose.offsetAndRotation(0.0f, 2.4f, -2.6f, 0.5f, 0.0f, 0.0f));
        jaw.addOrReplaceChild("jawFangL", CubeListBuilder.create().texOffs(30, 25).addBox(-0.5f, -2.0f, -0.5f, 1, 2, 1),
                PartPose.offset(1.1f, 0.2f, -5.5f));
        jaw.addOrReplaceChild("jawFangR", CubeListBuilder.create().texOffs(30, 25).addBox(-0.5f, -2.0f, -0.5f, 1, 2, 1),
                PartPose.offset(-1.1f, 0.2f, -5.5f));
        jaw.addOrReplaceChild("beard", CubeListBuilder.create().texOffs(78, 26).addBox(-1.5f, 0.0f, -1.0f, 3, 3, 1),
                PartPose.offsetAndRotation(0.0f, 1.0f, -2.6f, -0.2f, 0.0f, 0.0f));
        jaw.addOrReplaceChild("rag0", CubeListBuilder.create().texOffs(86, 12).addBox(-0.5f, 0.0f, -0.5f, 1, 4, 1),
                PartPose.offsetAndRotation(-1.8f, -0.2f, -4.6f, 0.0f, 0.0f, 0.06f));
        jaw.addOrReplaceChild("rag1", CubeListBuilder.create().texOffs(30, 22).addBox(-0.5f, 0.0f, -0.5f, 1, 2, 1),
                PartPose.offsetAndRotation(-1.8f, 0.0f, -3.3f, 0.0f, 0.0f, 0.16f));
        head.addOrReplaceChild("browL", CubeListBuilder.create().texOffs(8, 27).addBox(-1.5f, -0.5f, -0.6f, 3, 1, 1),
                PartPose.offsetAndRotation(1.7f, -1.4f, -5.9f, 0.1f, 0.0f, -0.3f));
        head.addOrReplaceChild("browR", CubeListBuilder.create().texOffs(8, 27).addBox(-1.5f, -0.5f, -0.6f, 3, 1, 1),
                PartPose.offsetAndRotation(-1.7f, -1.4f, -5.9f, 0.1f, 0.0f, 0.3f));
        head.addOrReplaceChild("eyeL", CubeListBuilder.create().texOffs(16, 27).addBox(-1.0f, -0.5f, -0.25f, 2, 1, 1),
                PartPose.offsetAndRotation(1.85f, -0.35f, -5.6f, 0.0f, 0.0f, -0.12f));
        head.addOrReplaceChild("eyeR", CubeListBuilder.create().texOffs(16, 27).addBox(-1.0f, -0.5f, -0.25f, 2, 1, 1),
                PartPose.offsetAndRotation(-1.85f, -0.35f, -5.6f, 0.0f, 0.0f, 0.12f));
        head.addOrReplaceChild("fangL", CubeListBuilder.create().texOffs(46, 21).addBox(-0.5f, 0.0f, -0.5f, 1, 3, 1),
                PartPose.offset(1.5f, 2.6f, -8.4f));
        head.addOrReplaceChild("fangR", CubeListBuilder.create().texOffs(46, 21).addBox(-0.5f, 0.0f, -0.5f, 1, 3, 1),
                PartPose.offset(-1.5f, 2.6f, -8.4f));
        head.addOrReplaceChild("ftL", CubeListBuilder.create().texOffs(22, 27).addBox(-0.5f, 0.0f, -0.5f, 1, 1, 1),
                PartPose.offset(0.45f, 2.6f, -8.6f));
        head.addOrReplaceChild("ftR", CubeListBuilder.create().texOffs(22, 27).addBox(-0.5f, 0.0f, -0.5f, 1, 1, 1),
                PartPose.offset(-0.55f, 2.6f, -8.6f));
        head.addOrReplaceChild("fsL0", CubeListBuilder.create().texOffs(86, 26).addBox(-0.5f, 0.0f, -0.5f, 1, 2, 1),
                PartPose.offset(1.6f, 2.6f, -6.6f));
        head.addOrReplaceChild("fsL1", CubeListBuilder.create().texOffs(22, 27).addBox(-0.5f, 0.0f, -0.5f, 1, 1, 1),
                PartPose.offset(1.6f, 2.6f, -4.9f));
        head.addOrReplaceChild("fsR0", CubeListBuilder.create().texOffs(86, 26).addBox(-0.5f, 0.0f, -0.5f, 1, 2, 1),
                PartPose.offset(-1.6f, 2.6f, -6.6f));
        head.addOrReplaceChild("fsR1", CubeListBuilder.create().texOffs(22, 27).addBox(-0.5f, 0.0f, -0.5f, 1, 1, 1),
                PartPose.offset(-1.6f, 2.6f, -4.9f));
        head.addOrReplaceChild("earL", CubeListBuilder.create().texOffs(54, 26).addBox(-1.5f, -4.0f, -0.5f, 3, 4, 1),
                PartPose.offsetAndRotation(2.3f, -2.4f, -1.6f, -0.45f, -0.25f, 0.42f));
        head.addOrReplaceChild("earR", CubeListBuilder.create().texOffs(62, 26).addBox(-1.5f, -4.0f, -0.5f, 3, 4, 1),
                PartPose.offsetAndRotation(-2.3f, -2.4f, -1.6f, -0.45f, 0.25f, -0.42f));
        PartDefinition cheekL0 = head.addOrReplaceChild("cheekL0", CubeListBuilder.create(),
                PartPose.offsetAndRotation(2.8f, 0.0f, -1.5f, 0.0f, 0.9f, 1.75f));
        cheekL0.addOrReplaceChild("cheektL0", CubeListBuilder.create().texOffs(46, 26).addBox(-1.5f, -4.0f, -0.5f, 3, 4, 1),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        PartDefinition cheekL1 = head.addOrReplaceChild("cheekL1", CubeListBuilder.create(),
                PartPose.offsetAndRotation(2.8f, 2.0f, -1.5f, 0.0f, 0.7f, 2.2f));
        cheekL1.addOrReplaceChild("cheektL1", CubeListBuilder.create().texOffs(46, 26).addBox(-1.5f, -4.0f, -0.5f, 3, 4, 1),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        PartDefinition cheekR0 = head.addOrReplaceChild("cheekR0", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-2.8f, 0.0f, -1.5f, 0.0f, -0.9f, -1.75f));
        cheekR0.addOrReplaceChild("cheektR0", CubeListBuilder.create().texOffs(46, 26).addBox(-1.5f, -4.0f, -0.5f, 3, 4, 1),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        PartDefinition cheekR1 = head.addOrReplaceChild("cheekR1", CubeListBuilder.create(),
                PartPose.offsetAndRotation(-2.8f, 2.0f, -1.5f, 0.0f, -0.7f, -2.2f));
        cheekR1.addOrReplaceChild("cheektR1", CubeListBuilder.create().texOffs(46, 26).addBox(-1.5f, -4.0f, -0.5f, 3, 4, 1),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        PartDefinition tail0 = trunk.addOrReplaceChild("tail0", CubeListBuilder.create().texOffs(34, 21).addBox(-1.0f, -1.0f, 0.0f, 2, 2, 4),
                PartPose.offsetAndRotation(0.0f, 11.8f, 10.4f, -0.75f, 0.0f, 0.0f));
        PartDefinition tail1 = tail0.addOrReplaceChild("tail1", CubeListBuilder.create().texOffs(70, 12).addBox(-1.5f, -1.5f, 0.0f, 3, 3, 5),
                PartPose.offsetAndRotation(0.0f, 0.0f, 3.4f, 0.2f, 0.0f, 0.0f));
        tail1.addOrReplaceChild("tail2", CubeListBuilder.create().texOffs(90, 21).addBox(-1.0f, -1.0f, 0.0f, 2, 2, 4),
                PartPose.offsetAndRotation(0.0f, 0.0f, 4.4f, 0.25f, 0.0f, 0.0f));
        PartDefinition armL = trunk.addOrReplaceChild("armL", CubeListBuilder.create().texOffs(76, 0).addBox(-2.0f, -1.5f, -2.0f, 4, 8, 4),
                PartPose.offsetAndRotation(4.6f, 11.0f, -3.0f, 0.5f, 0.0f, -0.32f));
        PartDefinition foreL = armL.addOrReplaceChild("foreL", CubeListBuilder.create().texOffs(116, 0).addBox(-1.5f, 0.0f, -1.5f, 3, 6, 3),
                PartPose.offsetAndRotation(0.0f, 5.8f, 0.0f, -0.72f, 0.0f, 0.26f));
        PartDefinition handL = foreL.addOrReplaceChild("handL", CubeListBuilder.create().texOffs(74, 20).addBox(-2.0f, -0.3f, -2.0f, 4, 2, 4),
                PartPose.offset(0.0f, 6.0f, 0.0f));
        PartDefinition fingerL0 = handL.addOrReplaceChild("fingerL0", CubeListBuilder.create().texOffs(0, 27).addBox(-0.5f, -0.5f, -3.0f, 1, 1, 3),
                PartPose.offsetAndRotation(-1.65f, 0.4f, -1.6f, 0.1f, 0.264f, 0.0f));
        fingerL0.addOrReplaceChild("nailL0", CubeListBuilder.create().texOffs(86, 17).addBox(-0.5f, -0.5f, -2.0f, 1, 1, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, -2.7f, 0.35f, 0.0f, 0.0f));
        PartDefinition fingerL1 = handL.addOrReplaceChild("fingerL1", CubeListBuilder.create().texOffs(0, 27).addBox(-0.5f, -0.5f, -3.0f, 1, 1, 3),
                PartPose.offsetAndRotation(-0.55f, 0.4f, -1.6f, 0.1f, 0.088f, 0.0f));
        fingerL1.addOrReplaceChild("nailL1", CubeListBuilder.create().texOffs(86, 17).addBox(-0.5f, -0.5f, -2.0f, 1, 1, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, -2.7f, 0.35f, 0.0f, 0.0f));
        PartDefinition fingerL2 = handL.addOrReplaceChild("fingerL2", CubeListBuilder.create().texOffs(0, 27).addBox(-0.5f, -0.5f, -3.0f, 1, 1, 3),
                PartPose.offsetAndRotation(0.55f, 0.4f, -1.6f, 0.1f, -0.088f, 0.0f));
        fingerL2.addOrReplaceChild("nailL2", CubeListBuilder.create().texOffs(86, 17).addBox(-0.5f, -0.5f, -2.0f, 1, 1, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, -2.7f, 0.35f, 0.0f, 0.0f));
        PartDefinition fingerL3 = handL.addOrReplaceChild("fingerL3", CubeListBuilder.create().texOffs(0, 27).addBox(-0.5f, -0.5f, -3.0f, 1, 1, 3),
                PartPose.offsetAndRotation(1.65f, 0.4f, -1.6f, 0.1f, -0.264f, 0.0f));
        fingerL3.addOrReplaceChild("nailL3", CubeListBuilder.create().texOffs(86, 17).addBox(-0.5f, -0.5f, -2.0f, 1, 1, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, -2.7f, 0.35f, 0.0f, 0.0f));
        PartDefinition armR = trunk.addOrReplaceChild("armR", CubeListBuilder.create().texOffs(76, 0).addBox(-2.0f, -1.5f, -2.0f, 4, 8, 4),
                PartPose.offsetAndRotation(-4.6f, 11.0f, -3.0f, 0.5f, 0.0f, 0.32f));
        PartDefinition foreR = armR.addOrReplaceChild("foreR", CubeListBuilder.create().texOffs(116, 0).addBox(-1.5f, 0.0f, -1.5f, 3, 6, 3),
                PartPose.offsetAndRotation(0.0f, 5.8f, 0.0f, -0.72f, 0.0f, -0.26f));
        PartDefinition handR = foreR.addOrReplaceChild("handR", CubeListBuilder.create().texOffs(74, 20).addBox(-2.0f, -0.3f, -2.0f, 4, 2, 4),
                PartPose.offset(0.0f, 6.0f, 0.0f));
        PartDefinition fingerR0 = handR.addOrReplaceChild("fingerR0", CubeListBuilder.create().texOffs(0, 27).addBox(-0.5f, -0.5f, -3.0f, 1, 1, 3),
                PartPose.offsetAndRotation(-1.65f, 0.4f, -1.6f, 0.1f, 0.264f, 0.0f));
        fingerR0.addOrReplaceChild("nailR0", CubeListBuilder.create().texOffs(86, 17).addBox(-0.5f, -0.5f, -2.0f, 1, 1, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, -2.7f, 0.35f, 0.0f, 0.0f));
        PartDefinition fingerR1 = handR.addOrReplaceChild("fingerR1", CubeListBuilder.create().texOffs(0, 27).addBox(-0.5f, -0.5f, -3.0f, 1, 1, 3),
                PartPose.offsetAndRotation(-0.55f, 0.4f, -1.6f, 0.1f, 0.088f, 0.0f));
        fingerR1.addOrReplaceChild("nailR1", CubeListBuilder.create().texOffs(86, 17).addBox(-0.5f, -0.5f, -2.0f, 1, 1, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, -2.7f, 0.35f, 0.0f, 0.0f));
        PartDefinition fingerR2 = handR.addOrReplaceChild("fingerR2", CubeListBuilder.create().texOffs(0, 27).addBox(-0.5f, -0.5f, -3.0f, 1, 1, 3),
                PartPose.offsetAndRotation(0.55f, 0.4f, -1.6f, 0.1f, -0.088f, 0.0f));
        fingerR2.addOrReplaceChild("nailR2", CubeListBuilder.create().texOffs(86, 17).addBox(-0.5f, -0.5f, -2.0f, 1, 1, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, -2.7f, 0.35f, 0.0f, 0.0f));
        PartDefinition fingerR3 = handR.addOrReplaceChild("fingerR3", CubeListBuilder.create().texOffs(0, 27).addBox(-0.5f, -0.5f, -3.0f, 1, 1, 3),
                PartPose.offsetAndRotation(1.65f, 0.4f, -1.6f, 0.1f, -0.264f, 0.0f));
        fingerR3.addOrReplaceChild("nailR3", CubeListBuilder.create().texOffs(86, 17).addBox(-0.5f, -0.5f, -2.0f, 1, 1, 2),
                PartPose.offsetAndRotation(0.0f, 0.0f, -2.7f, 0.35f, 0.0f, 0.0f));
        PartDefinition legL = trunk.addOrReplaceChild("legL", CubeListBuilder.create().texOffs(58, 0).addBox(-2.0f, -2.0f, -2.5f, 4, 7, 5),
                PartPose.offsetAndRotation(2.9f, 14.0f, 7.5f, -0.62f, 0.0f, -0.12f));
        PartDefinition shinL = legL.addOrReplaceChild("shinL", CubeListBuilder.create().texOffs(116, 9).addBox(-1.5f, 0.0f, -1.5f, 3, 6, 3),
                PartPose.offsetAndRotation(0.0f, 4.0f, 0.3f, 1.25f, 0.0f, 0.12f));
        PartDefinition footL = shinL.addOrReplaceChild("footL", CubeListBuilder.create().texOffs(0, 15).addBox(-1.5f, -0.4f, -4.0f, 3, 2, 5),
                PartPose.offsetAndRotation(0.0f, 5.2f, 0.0f, -0.63f, 0.0f, 0.0f));
        footL.addOrReplaceChild("toeL0", CubeListBuilder.create().texOffs(122, 24).addBox(-0.5f, -0.5f, -2.0f, 1, 1, 2),
                PartPose.offsetAndRotation(-1.0f, 0.9f, -3.6f, 0.2f, 0.0f, 0.0f));
        footL.addOrReplaceChild("toeL1", CubeListBuilder.create().texOffs(122, 24).addBox(-0.5f, -0.5f, -2.0f, 1, 1, 2),
                PartPose.offsetAndRotation(0.0f, 0.9f, -3.6f, 0.2f, 0.0f, 0.0f));
        footL.addOrReplaceChild("toeL2", CubeListBuilder.create().texOffs(122, 24).addBox(-0.5f, -0.5f, -2.0f, 1, 1, 2),
                PartPose.offsetAndRotation(1.0f, 0.9f, -3.6f, 0.2f, 0.0f, 0.0f));
        PartDefinition legR = trunk.addOrReplaceChild("legR", CubeListBuilder.create().texOffs(58, 0).addBox(-2.0f, -2.0f, -2.5f, 4, 7, 5),
                PartPose.offsetAndRotation(-2.9f, 14.0f, 7.5f, -0.62f, 0.0f, 0.12f));
        PartDefinition shinR = legR.addOrReplaceChild("shinR", CubeListBuilder.create().texOffs(116, 9).addBox(-1.5f, 0.0f, -1.5f, 3, 6, 3),
                PartPose.offsetAndRotation(0.0f, 4.0f, 0.3f, 1.25f, 0.0f, -0.12f));
        PartDefinition footR = shinR.addOrReplaceChild("footR", CubeListBuilder.create().texOffs(0, 15).addBox(-1.5f, -0.4f, -4.0f, 3, 2, 5),
                PartPose.offsetAndRotation(0.0f, 5.2f, 0.0f, -0.63f, 0.0f, 0.0f));
        footR.addOrReplaceChild("toeR0", CubeListBuilder.create().texOffs(122, 24).addBox(-0.5f, -0.5f, -2.0f, 1, 1, 2),
                PartPose.offsetAndRotation(-1.0f, 0.9f, -3.6f, 0.2f, 0.0f, 0.0f));
        footR.addOrReplaceChild("toeR1", CubeListBuilder.create().texOffs(122, 24).addBox(-0.5f, -0.5f, -2.0f, 1, 1, 2),
                PartPose.offsetAndRotation(0.0f, 0.9f, -3.6f, 0.2f, 0.0f, 0.0f));
        footR.addOrReplaceChild("toeR2", CubeListBuilder.create().texOffs(122, 24).addBox(-0.5f, -0.5f, -2.0f, 1, 1, 2),
                PartPose.offsetAndRotation(1.0f, 0.9f, -3.6f, 0.2f, 0.0f, 0.0f));
        return LayerDefinition.create(mesh, 128, 128);
    }
}
