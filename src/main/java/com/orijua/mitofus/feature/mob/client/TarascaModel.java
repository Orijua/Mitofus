package com.orijua.mitofus.feature.mob.client;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.mob.Tarasca;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * La Tarasca: a low beast under a three-tier shell with blunt bone spikes, a horned head with a jaw,
 * four thick legs and a two-part tail. 128x64 texture; the renderer draws it 1.5x.
 * Rolling hides head, legs and tail and spins the shell.
 */
public final class TarascaModel extends HierarchicalModel<Tarasca> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Mitofus.id("tarasca"), "main");
    private static final float LEG_HEIGHT = 6.0f;

    private final ModelPart root;
    private final ModelPart shell;
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart tail;
    private final ModelPart tailTip;
    private final ModelPart[] legs;

    public TarascaModel(ModelPart root) {
        this.root = root;
        this.shell = root.getChild("shell");
        this.head = root.getChild("head");
        this.jaw = head.getChild("jaw");
        this.tail = root.getChild("tail");
        this.tailTip = tail.getChild("tail_tip");
        this.legs = new ModelPart[] {root.getChild("front_left_leg"), root.getChild("front_right_leg"),
                root.getChild("back_left_leg"), root.getChild("back_right_leg")};
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        // Shell: base tier (its underside is the belly), middle and top tiers, and blunt spikes.
        PartDefinition shell = root.addOrReplaceChild("shell", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-11.0f, -6.0f, -14.0f, 22, 6, 28)
                .texOffs(0, 34).addBox(-8.0f, -10.0f, -10.0f, 16, 4, 20)
                .texOffs(72, 34).addBox(-5.0f, -13.0f, -6.0f, 10, 3, 12), PartPose.offset(0.0f, 18.0f, 0.0f));
        CubeListBuilder spike = CubeListBuilder.create().texOffs(116, 40).addBox(-1.0f, -2.0f, -1.0f, 2, 2, 2);
        float[][] spikes = {{0, -13, -4}, {0, -13, 0}, {0, -13, 4}, {-6, -10, -7}, {6, -10, -7}, {-6, -10, 7}, {6, -10, 7}};
        for (int i = 0; i < spikes.length; i++) {
            shell.addOrReplaceChild("spike_" + i, spike, PartPose.offset(spikes[i][0], spikes[i][1], spikes[i][2]));
        }
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(72, 49).addBox(-4.0f, -3.0f, -8.0f, 8, 6, 8), PartPose.offset(0.0f, 14.0f, -13.0f));
        head.addOrReplaceChild("jaw", CubeListBuilder.create()
                .texOffs(100, 0).addBox(-3.0f, 0.0f, -6.0f, 6, 2, 6), PartPose.offset(0.0f, 3.0f, -1.5f));
        CubeListBuilder horn = CubeListBuilder.create().texOffs(116, 34).addBox(-0.5f, -0.5f, 0.0f, 1, 1, 4);
        head.addOrReplaceChild("left_horn", horn, PartPose.offsetAndRotation(3.0f, -3.0f, -2.0f, 0.6f, 0.2f, 0.0f));
        head.addOrReplaceChild("right_horn", horn, PartPose.offsetAndRotation(-3.0f, -3.0f, -2.0f, 0.6f, -0.2f, 0.0f));
        PartDefinition tail = root.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(100, 20).addBox(-2.5f, -2.0f, 0.0f, 5, 4, 9), PartPose.offsetAndRotation(0.0f, 15.0f, 13.0f, -0.25f, 0.0f, 0.0f));
        tail.addOrReplaceChild("tail_tip", CubeListBuilder.create()
                .texOffs(104, 49).addBox(-1.5f, -1.5f, 0.0f, 3, 3, 7), PartPose.offsetAndRotation(0.0f, 0.5f, 8.5f, 0.3f, 0.0f, 0.0f));
        CubeListBuilder leg = CubeListBuilder.create().texOffs(100, 8).addBox(-3.0f, 0.0f, -3.0f, 6, 6, 6);
        CubeListBuilder mirrored = CubeListBuilder.create().texOffs(100, 8).mirror().addBox(-3.0f, 0.0f, -3.0f, 6, 6, 6);
        root.addOrReplaceChild("front_left_leg", leg, PartPose.offset(7.5f, 18.0f, -9.0f));
        root.addOrReplaceChild("front_right_leg", mirrored, PartPose.offset(-7.5f, 18.0f, -9.0f));
        root.addOrReplaceChild("back_left_leg", leg, PartPose.offset(7.5f, 18.0f, 9.0f));
        root.addOrReplaceChild("back_right_leg", mirrored, PartPose.offset(-7.5f, 18.0f, 9.0f));
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(Tarasca tarasca, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        Tarasca.State state = tarasca.state();
        boolean rolling = state == Tarasca.State.ROLL;
        head.visible = !rolling;
        tail.visible = !rolling;
        for (ModelPart leg : legs) {
            leg.visible = !rolling;
        }
        if (rolling) {
            // Pulled into the shell, which drops to the ground and spins.
            shell.y += LEG_HEIGHT;
            shell.yRot = ageInTicks * 0.9f;
            return;
        }
        head.yRot = netHeadYaw * Mth.DEG_TO_RAD * 0.5f;
        head.xRot = headPitch * Mth.DEG_TO_RAD * 0.5f;
        float swing = Mth.cos(limbSwing * 0.6662f) * 1.2f * limbSwingAmount;
        legs[0].xRot = swing;
        legs[3].xRot = swing;
        legs[1].xRot = -swing;
        legs[2].xRot = -swing;
        tail.yRot = Mth.cos(ageInTicks * 0.08f) * 0.15f + swing * 0.2f;
        tailTip.yRot = tail.yRot * 0.8f;
        switch (state) {
            case WINDUP -> {
                // Head low, mouth open, a front leg pawing the ground.
                head.xRot = 0.35f;
                jaw.xRot = 0.5f;
                legs[1].xRot = -0.6f + Mth.cos(ageInTicks * 0.9f) * 0.6f;
            }
            case CHARGE -> {
                head.xRot = 0.3f;
                jaw.xRot = 0.6f;
                float gallop = Mth.cos(ageInTicks * 1.2f) * 0.9f;
                legs[0].xRot = gallop;
                legs[1].xRot = gallop;
                legs[2].xRot = -gallop;
                legs[3].xRot = -gallop;
            }
            case DAZED -> {
                head.xRot = 0.5f;
                head.zRot = Mth.cos(ageInTicks * 0.25f) * 0.25f;
                jaw.xRot = 0.25f;
            }
            default -> jaw.xRot = Math.max(0.0f, Mth.cos(ageInTicks * 0.05f)) * 0.08f;
        }
    }
}
