package com.orijua.mitofus.feature.mob.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/**
 * The shape of the Cuélebre: its head, and the rings of its neck and coils, each apart, written by the art generator together with its texture.
 * Do not edit by hand: change the generator. {@link CuelebreRenderer} moves it.
 */
final class CuelebreMesh {
    private CuelebreMesh() {
    }

    static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition neck0 = root.addOrReplaceChild("neck0", CubeListBuilder.create().texOffs(62, 26).addBox(-7.0f, -6.5f, -11.0f, 14, 13, 11),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        neck0.addOrReplaceChild("sp", CubeListBuilder.create().texOffs(132, 119).addBox(-1.5f, -4.0f, -2.0f, 3, 5, 4),
                PartPose.offsetAndRotation(0.0f, -6.0f, -4.5f, -0.35f, 0.0f, -0.12f));
        root.addOrReplaceChild("neck1", CubeListBuilder.create().texOffs(96, 50).addBox(-6.5f, -6.0f, -10.0f, 13, 12, 10),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        PartDefinition neck2 = root.addOrReplaceChild("neck2", CubeListBuilder.create().texOffs(142, 50).addBox(-6.0f, -6.0f, -10.0f, 12, 12, 10),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        neck2.addOrReplaceChild("sp_b", CubeListBuilder.create().texOffs(242, 121).addBox(-1.5f, -3.0f, -2.0f, 3, 4, 4),
                PartPose.offsetAndRotation(0.0f, -5.5f, -4.0f, -0.35f, 0.0f, 0.12f));
        root.addOrReplaceChild("neck3", CubeListBuilder.create().texOffs(96, 72).addBox(-6.0f, -5.5f, -10.0f, 12, 11, 10),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        PartDefinition neck4 = root.addOrReplaceChild("neck4", CubeListBuilder.create().texOffs(0, 76).addBox(-5.5f, -5.0f, -9.0f, 11, 10, 9),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        neck4.addOrReplaceChild("sp_c", CubeListBuilder.create().texOffs(142, 110).addBox(-1.5f, -4.0f, -2.0f, 3, 5, 4),
                PartPose.offsetAndRotation(0.0f, -4.5f, -3.5f, -0.35f, 0.0f, -0.12f));
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(108, 93).addBox(-7.0f, -5.0f, -8.0f, 14, 7, 10).texOffs(0, 95).addBox(-5.5f, -3.6f, -16.0f, 11, 5, 9).texOffs(28, 126).addBox(-4.5f, -2.4f, -18.0f, 9, 3, 3).texOffs(48, 48).addBox(-3.0f, -1.8f, -18.3f, 1, 1, 1).texOffs(44, 71).addBox(2.0f, -1.8f, -18.3f, 1, 1, 1),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        PartDefinition jaw = head.addOrReplaceChild("jaw", CubeListBuilder.create().texOffs(58, 110).addBox(-6.5f, 0.0f, -6.0f, 13, 3, 8).texOffs(214, 109).addBox(-5.0f, 0.0f, -15.5f, 10, 2, 10),
                PartPose.offset(0.0f, 2.0f, -2.0f));
        jaw.addOrReplaceChild("th", CubeListBuilder.create().texOffs(44, 67).addBox(-0.5f, -2.0f, -0.5f, 1, 3, 1),
                PartPose.offset(-4.2f, 0.3f, -14.6f));
        jaw.addOrReplaceChild("th_b", CubeListBuilder.create().texOffs(40, 76).addBox(-0.5f, -2.0f, -0.5f, 1, 2, 1),
                PartPose.offset(-4.2f, 0.3f, -11.4f));
        jaw.addOrReplaceChild("th_c", CubeListBuilder.create().texOffs(40, 79).addBox(-0.5f, -2.0f, -0.5f, 1, 2, 1),
                PartPose.offset(-4.2f, 0.3f, -8.2f));
        jaw.addOrReplaceChild("th_d", CubeListBuilder.create().texOffs(44, 63).addBox(-0.5f, -2.0f, -0.5f, 1, 3, 1),
                PartPose.offset(4.2f, 0.3f, -14.6f));
        jaw.addOrReplaceChild("th_e", CubeListBuilder.create().texOffs(40, 82).addBox(-0.5f, -2.0f, -0.5f, 1, 2, 1),
                PartPose.offset(4.2f, 0.3f, -11.4f));
        jaw.addOrReplaceChild("th_f", CubeListBuilder.create().texOffs(40, 85).addBox(-0.5f, -2.0f, -0.5f, 1, 2, 1),
                PartPose.offset(4.2f, 0.3f, -8.2f));
        PartDefinition tg0 = jaw.addOrReplaceChild("tg0", CubeListBuilder.create().texOffs(226, 87).addBox(-1.5f, 0.0f, -4.0f, 3, 1, 4),
                PartPose.offset(0.0f, -0.6f, -4.0f));
        PartDefinition tg1 = tg0.addOrReplaceChild("tg1", CubeListBuilder.create().texOffs(232, 67).addBox(-1.5f, 0.0f, -4.0f, 3, 1, 4),
                PartPose.offset(0.0f, 0.0f, -3.6f));
        PartDefinition tg2 = tg1.addOrReplaceChild("tg2", CubeListBuilder.create().texOffs(240, 87).addBox(-1.0f, 0.0f, -4.0f, 2, 1, 4),
                PartPose.offset(0.0f, 0.0f, -3.6f));
        PartDefinition tg3 = tg2.addOrReplaceChild("tg3", CubeListBuilder.create().texOffs(84, 87).addBox(-1.0f, 0.0f, -4.0f, 2, 1, 4),
                PartPose.offset(0.0f, 0.0f, -3.6f));
        tg3.addOrReplaceChild("fk", CubeListBuilder.create().texOffs(92, 129).addBox(-0.5f, 0.0f, -3.0f, 1, 1, 3),
                PartPose.offsetAndRotation(-0.6f, 0.0f, -3.6f, 0.0f, 0.45f, 0.0f));
        tg3.addOrReplaceChild("fk_b", CubeListBuilder.create().texOffs(248, 129).addBox(-0.5f, 0.0f, -3.0f, 1, 1, 3),
                PartPose.offsetAndRotation(0.6f, 0.0f, -3.6f, 0.0f, -0.45f, 0.0f));
        jaw.addOrReplaceChild("bm", CubeListBuilder.create().texOffs(162, 33).addBox(-1.0f, 0.0f, -0.5f, 2, 5, 1),
                PartPose.offsetAndRotation(-2.0f, 2.0f, -13.0f, 0.12f, 0.0f, -0.12f));
        jaw.addOrReplaceChild("bm_b", CubeListBuilder.create().texOffs(162, 45).addBox(-1.0f, 0.0f, -0.5f, 2, 4, 1),
                PartPose.offsetAndRotation(-3.0f, 2.0f, -9.0f, 0.12f, 0.0f, -0.12f));
        jaw.addOrReplaceChild("bm_c", CubeListBuilder.create().texOffs(250, 59).addBox(-1.0f, 0.0f, -0.5f, 2, 3, 1),
                PartPose.offsetAndRotation(-4.0f, 2.0f, -5.0f, 0.12f, 0.0f, -0.12f));
        jaw.addOrReplaceChild("bm_d", CubeListBuilder.create().texOffs(162, 26).addBox(-1.0f, 0.0f, -0.5f, 2, 6, 1),
                PartPose.offsetAndRotation(2.0f, 2.0f, -13.0f, 0.12f, 0.0f, 0.12f));
        jaw.addOrReplaceChild("bm_e", CubeListBuilder.create().texOffs(162, 39).addBox(-1.0f, 0.0f, -0.5f, 2, 5, 1),
                PartPose.offsetAndRotation(3.0f, 2.0f, -9.0f, 0.12f, 0.0f, 0.12f));
        jaw.addOrReplaceChild("bm_f", CubeListBuilder.create().texOffs(250, 49).addBox(-1.0f, 0.0f, -0.5f, 2, 4, 1),
                PartPose.offsetAndRotation(4.0f, 2.0f, -5.0f, 0.12f, 0.0f, 0.12f));
        head.addOrReplaceChild("fg", CubeListBuilder.create().texOffs(44, 54).addBox(-0.5f, 0.0f, -0.5f, 1, 4, 1),
                PartPose.offsetAndRotation(-3.6f, 1.0f, -16.2f, 0.1f, 0.0f, 0.0f));
        head.addOrReplaceChild("fg_b", CubeListBuilder.create().texOffs(250, 54).addBox(-0.5f, 0.0f, -0.5f, 1, 4, 1),
                PartPose.offsetAndRotation(3.6f, 1.0f, -16.2f, 0.1f, 0.0f, 0.0f));
        head.addOrReplaceChild("th_g", CubeListBuilder.create().texOffs(252, 87).addBox(-0.5f, 0.0f, -0.5f, 1, 2, 1),
                PartPose.offset(-4.9f, 1.2f, -13.6f));
        head.addOrReplaceChild("th_h", CubeListBuilder.create().texOffs(52, 48).addBox(-0.5f, 0.0f, -0.5f, 1, 1, 1),
                PartPose.offset(-4.9f, 1.2f, -10.6f));
        head.addOrReplaceChild("th_i", CubeListBuilder.create().texOffs(56, 48).addBox(-0.5f, 0.0f, -0.5f, 1, 1, 1),
                PartPose.offset(-4.9f, 1.2f, -7.6f));
        head.addOrReplaceChild("th_j", CubeListBuilder.create().texOffs(252, 90).addBox(-0.5f, 0.0f, -0.5f, 1, 1, 1),
                PartPose.offset(-4.9f, 1.2f, -4.6f));
        head.addOrReplaceChild("th_k", CubeListBuilder.create().texOffs(40, 88).addBox(-0.5f, 0.0f, -0.5f, 1, 2, 1),
                PartPose.offset(4.9f, 1.2f, -13.6f));
        head.addOrReplaceChild("th_l", CubeListBuilder.create().texOffs(40, 91).addBox(-0.5f, 0.0f, -0.5f, 1, 1, 1),
                PartPose.offset(4.9f, 1.2f, -10.6f));
        head.addOrReplaceChild("th_m", CubeListBuilder.create().texOffs(252, 92).addBox(-0.5f, 0.0f, -0.5f, 1, 1, 1),
                PartPose.offset(4.9f, 1.2f, -7.6f));
        head.addOrReplaceChild("th_n", CubeListBuilder.create().texOffs(252, 94).addBox(-0.5f, 0.0f, -0.5f, 1, 1, 1),
                PartPose.offset(4.9f, 1.2f, -4.6f));
        head.addOrReplaceChild("ey", CubeListBuilder.create().texOffs(84, 73).addBox(-1.0f, -1.5f, -2.0f, 2, 3, 4),
                PartPose.offset(-6.7f, -1.2f, -5.4f));
        head.addOrReplaceChild("ey_b", CubeListBuilder.create().texOffs(84, 80).addBox(-1.0f, -1.5f, -2.0f, 2, 3, 4),
                PartPose.offset(6.7f, -1.2f, -5.4f));
        head.addOrReplaceChild("br", CubeListBuilder.create().texOffs(146, 125).addBox(-1.5f, -1.0f, -3.0f, 3, 2, 6),
                PartPose.offsetAndRotation(-6.5f, -3.3f, -5.4f, 0.22f, 0.0f, -0.16f));
        head.addOrReplaceChild("br_b", CubeListBuilder.create().texOffs(164, 125).addBox(-1.5f, -1.0f, -3.0f, 3, 2, 6),
                PartPose.offsetAndRotation(6.5f, -3.3f, -5.4f, 0.22f, 0.0f, 0.16f));
        PartDefinition hn = head.addOrReplaceChild("hn", CubeListBuilder.create().texOffs(232, 49).addBox(-2.0f, -2.0f, 0.0f, 4, 4, 5),
                PartPose.offsetAndRotation(-4.6f, -4.0f, 1.0f, 0.25f, -0.42f, 0.0f));
        PartDefinition hn_b = hn.addOrReplaceChild("hn_b", CubeListBuilder.create().texOffs(0, 126).addBox(-1.5f, -1.5f, 0.0f, 3, 3, 4),
                PartPose.offsetAndRotation(0.0f, 0.0f, 4.0f, 0.28f, 0.0f, 0.0f));
        hn_b.addOrReplaceChild("hn_c", CubeListBuilder.create().texOffs(246, 67).addBox(-1.0f, -1.0f, 0.0f, 2, 2, 3),
                PartPose.offsetAndRotation(0.0f, 0.0f, 3.0f, 0.28f, 0.0f, 0.0f));
        PartDefinition hn_d = head.addOrReplaceChild("hn_d", CubeListBuilder.create().texOffs(232, 58).addBox(-2.0f, -2.0f, 0.0f, 4, 4, 5),
                PartPose.offsetAndRotation(4.6f, -4.0f, 1.0f, 0.25f, 0.42f, 0.0f));
        PartDefinition hn_e = hn_d.addOrReplaceChild("hn_e", CubeListBuilder.create().texOffs(14, 126).addBox(-1.5f, -1.5f, 0.0f, 3, 3, 4),
                PartPose.offsetAndRotation(0.0f, 0.0f, 4.0f, 0.28f, 0.0f, 0.0f));
        hn_e.addOrReplaceChild("hn_f", CubeListBuilder.create().texOffs(146, 119).addBox(-1.0f, -1.0f, 0.0f, 2, 2, 3),
                PartPose.offsetAndRotation(0.0f, 0.0f, 3.0f, 0.28f, 0.0f, 0.0f));
        head.addOrReplaceChild("kn", CubeListBuilder.create().texOffs(182, 125).addBox(-1.0f, -1.5f, -3.0f, 2, 2, 6),
                PartPose.offsetAndRotation(-2.2f, -5.0f, -4.0f, -0.2f, 0.0f, 0.0f));
        head.addOrReplaceChild("kn_b", CubeListBuilder.create().texOffs(198, 125).addBox(-1.0f, -1.5f, -3.0f, 2, 2, 6),
                PartPose.offsetAndRotation(2.2f, -5.0f, -4.0f, -0.2f, 0.0f, 0.0f));
        head.addOrReplaceChild("lidR", CubeListBuilder.create().texOffs(100, 119).addBox(-1.4f, -2.0f, -2.5f, 3, 4, 5),
                PartPose.offset(-6.7f, -1.2f, -5.4f));
        head.addOrReplaceChild("lidL", CubeListBuilder.create().texOffs(116, 119).addBox(-1.4f, -2.0f, -2.5f, 3, 4, 5),
                PartPose.offset(6.7f, -1.2f, -5.4f));
        PartDefinition coil0 = root.addOrReplaceChild("coil0", CubeListBuilder.create().texOffs(116, 0).addBox(-7.5f, -7.0f, 0.0f, 15, 14, 12),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        coil0.addOrReplaceChild("sp_d", CubeListBuilder.create().texOffs(114, 110).addBox(-1.5f, -4.0f, -2.0f, 3, 5, 4),
                PartPose.offsetAndRotation(0.0f, -6.5f, 5.0f, -0.35f, 0.0f, -0.12f));
        root.addOrReplaceChild("coil1", CubeListBuilder.create().texOffs(62, 0).addBox(-7.5f, -7.0f, 0.0f, 15, 14, 12),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        PartDefinition coil2 = root.addOrReplaceChild("coil2", CubeListBuilder.create().texOffs(170, 25).addBox(-7.0f, -6.5f, 0.0f, 14, 13, 12),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        coil2.addOrReplaceChild("sp_e", CubeListBuilder.create().texOffs(228, 121).addBox(-1.5f, -3.0f, -2.0f, 3, 4, 4),
                PartPose.offsetAndRotation(0.0f, -6.0f, 5.0f, -0.35f, 0.0f, 0.12f));
        root.addOrReplaceChild("coil3", CubeListBuilder.create().texOffs(170, 0).addBox(-7.0f, -6.5f, 0.0f, 14, 13, 12),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        PartDefinition coil4 = root.addOrReplaceChild("coil4", CubeListBuilder.create().texOffs(112, 26).addBox(-6.5f, -6.0f, 0.0f, 13, 12, 12),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        coil4.addOrReplaceChild("sp_f", CubeListBuilder.create().texOffs(100, 110).addBox(-1.5f, -4.0f, -2.0f, 3, 5, 4),
                PartPose.offsetAndRotation(0.0f, -5.5f, 5.0f, -0.35f, 0.0f, -0.12f));
        root.addOrReplaceChild("coil5", CubeListBuilder.create().texOffs(0, 30).addBox(-6.0f, -6.0f, 0.0f, 12, 12, 12),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        PartDefinition coil6 = root.addOrReplaceChild("coil6", CubeListBuilder.create().texOffs(48, 50).addBox(-6.0f, -5.5f, 0.0f, 12, 11, 12),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        coil6.addOrReplaceChild("sp_g", CubeListBuilder.create().texOffs(214, 121).addBox(-1.5f, -3.0f, -2.0f, 3, 4, 4),
                PartPose.offsetAndRotation(0.0f, -5.0f, 5.0f, -0.35f, 0.0f, 0.12f));
        root.addOrReplaceChild("coil7", CubeListBuilder.create().texOffs(186, 50).addBox(-5.5f, -5.0f, 0.0f, 11, 10, 12),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        PartDefinition coil8 = root.addOrReplaceChild("coil8", CubeListBuilder.create().texOffs(0, 54).addBox(-5.0f, -5.0f, 0.0f, 10, 10, 12),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        coil8.addOrReplaceChild("sp_h", CubeListBuilder.create().texOffs(48, 39).addBox(-1.5f, -4.0f, -2.0f, 3, 5, 4),
                PartPose.offsetAndRotation(0.0f, -4.5f, 5.0f, -0.35f, 0.0f, -0.12f));
        root.addOrReplaceChild("coil9", CubeListBuilder.create().texOffs(140, 72).addBox(-5.0f, -4.5f, 0.0f, 10, 9, 12),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        PartDefinition coil10 = root.addOrReplaceChild("coil10", CubeListBuilder.create().texOffs(184, 72).addBox(-4.5f, -4.0f, 0.0f, 9, 8, 12),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        coil10.addOrReplaceChild("sp_i", CubeListBuilder.create().texOffs(86, 121).addBox(-1.5f, -3.0f, -2.0f, 3, 4, 4),
                PartPose.offsetAndRotation(0.0f, -3.5f, 5.0f, -0.35f, 0.0f, 0.12f));
        root.addOrReplaceChild("coil11", CubeListBuilder.create().texOffs(44, 73).addBox(-4.0f, -4.0f, 0.0f, 8, 8, 12),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        PartDefinition coil12 = root.addOrReplaceChild("coil12", CubeListBuilder.create().texOffs(222, 0).addBox(-3.5f, -3.5f, 0.0f, 7, 7, 10),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        coil12.addOrReplaceChild("sp_j", CubeListBuilder.create().texOffs(48, 30).addBox(-1.5f, -4.0f, -2.0f, 3, 5, 4),
                PartPose.offsetAndRotation(0.0f, -3.0f, 4.0f, -0.35f, 0.0f, -0.12f));
        root.addOrReplaceChild("coil13", CubeListBuilder.create().texOffs(222, 17).addBox(-3.5f, -3.0f, 0.0f, 7, 6, 10),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        PartDefinition coil14 = root.addOrReplaceChild("coil14", CubeListBuilder.create().texOffs(222, 33).addBox(-3.0f, -3.0f, 0.0f, 6, 6, 10),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        coil14.addOrReplaceChild("sp_k", CubeListBuilder.create().texOffs(72, 121).addBox(-1.5f, -3.0f, -2.0f, 3, 4, 4),
                PartPose.offsetAndRotation(0.0f, -2.5f, 4.0f, -0.35f, 0.0f, 0.12f));
        root.addOrReplaceChild("coil15", CubeListBuilder.create().texOffs(226, 72).addBox(-2.5f, -2.5f, 0.0f, 5, 5, 10),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        PartDefinition coil16 = root.addOrReplaceChild("coil16", CubeListBuilder.create().texOffs(156, 93).addBox(-2.0f, -2.0f, 0.0f, 4, 4, 10),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        coil16.addOrReplaceChild("te", CubeListBuilder.create().texOffs(134, 128).addBox(-0.5f, -0.5f, 0.0f, 1, 1, 4),
                PartPose.offset(0.0f, 0.0f, 6.0f));
        coil16.addOrReplaceChild("sp_l", CubeListBuilder.create().texOffs(58, 121).addBox(-1.5f, -4.0f, -2.0f, 3, 5, 4),
                PartPose.offsetAndRotation(0.0f, -1.5f, 4.0f, -0.35f, 0.0f, -0.12f));
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(0, 0).addBox(-8.0f, -7.5f, -7.0f, 16, 15, 15),
                PartPose.offset(0.0f, 0.0f, 0.0f));
        PartDefinition w1 = body.addOrReplaceChild("w1", CubeListBuilder.create().texOffs(100, 128).addBox(0.0f, -1.5f, -1.5f, 14, 3, 3).texOffs(156, 109).addBox(0.0f, -0.5f, 1.0f, 14, 1, 15),
                PartPose.offset(5.5f, -6.0f, -3.0f));
        PartDefinition v1 = w1.addOrReplaceChild("v1", CubeListBuilder.create().texOffs(52, 130).addBox(0.0f, -1.0f, -1.0f, 18, 2, 2).texOffs(184, 92).addBox(0.0f, -0.5f, 0.0f, 18, 1, 16),
                PartPose.offset(14.0f, 0.0f, 0.0f));
        v1.addOrReplaceChild("hook", CubeListBuilder.create().texOffs(44, 59).addBox(-0.5f, -3.0f, -0.5f, 1, 3, 1),
                PartPose.offsetAndRotation(0.0f, -1.0f, -1.0f, -0.5f, 0.0f, 0.0f));
        PartDefinition w_1 = body.addOrReplaceChild("w_1", CubeListBuilder.create().texOffs(214, 129).addBox(-14.0f, -1.5f, -1.5f, 14, 3, 3).texOffs(0, 110).addBox(-14.0f, -0.5f, 1.0f, 14, 1, 15),
                PartPose.offset(-5.5f, -6.0f, -3.0f));
        PartDefinition v_1 = w_1.addOrReplaceChild("v_1", CubeListBuilder.create().texOffs(0, 133).addBox(-18.0f, -1.0f, -1.0f, 18, 2, 2).texOffs(40, 93).addBox(-18.0f, -0.5f, 0.0f, 18, 1, 16),
                PartPose.offset(-14.0f, 0.0f, 0.0f));
        v_1.addOrReplaceChild("hook_b", CubeListBuilder.create().texOffs(250, 63).addBox(-0.5f, -3.0f, -0.5f, 1, 3, 1),
                PartPose.offsetAndRotation(0.0f, -1.0f, -1.0f, -0.5f, 0.0f, 0.0f));
        body.addOrReplaceChild("sp_m", CubeListBuilder.create().texOffs(128, 110).addBox(-1.5f, -4.0f, -2.0f, 3, 5, 4),
                PartPose.offsetAndRotation(0.0f, -7.0f, 2.0f, -0.35f, 0.0f, -0.12f));
        return LayerDefinition.create(mesh, 256, 256);
    }
}
