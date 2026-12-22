package com.orijua.mitofus.feature.mob.client;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.mob.BoneLord;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.Mth;

/**
 * The Lord of the Bones: a long skull deep in a shroud that hides his legs, bare forearms, a notched bone blade and the
 * broken spears and torn banners of his last battle in his back. 128x64 texture. The blade is part of the model, so the
 * item he holds is not drawn. Animations only follow what the server already syncs: his target, his swing and his steps.
 */
public final class BoneLordModel extends HierarchicalModel<BoneLord> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Mitofus.id("bone_lord"), "main");
    private static final int[] FLAGGED_SPEARS = {0, 3};

    private final ModelPart root;
    private final ModelPart torso;
    private final ModelPart head;
    private final ModelPart jaw;
    private final Arm right;
    private final Arm left;
    private final ModelPart[] flags;
    private final ModelPart skirt;
    private final ModelPart train;

    /** An arm's three joints. */
    private record Arm(ModelPart upper, ModelPart forearm, ModelPart hand) {
        static Arm of(ModelPart torso, String side) {
            ModelPart upper = torso.getChild(side + "_arm");
            ModelPart forearm = upper.getChild(side + "_forearm");
            return new Arm(upper, forearm, forearm.getChild(side + "_hand"));
        }

        void bend(float upperX, float upperZ, float forearmX, float handX) {
            upper.xRot = upperX;
            upper.zRot = upperZ;
            forearm.xRot = forearmX;
            hand.xRot = handX;
        }
    }

    public BoneLordModel(ModelPart root) {
        this.root = root;
        this.torso = root.getChild("torso");
        this.head = torso.getChild("head");
        this.jaw = head.getChild("face").getChild("jaw");
        this.right = Arm.of(torso, "right");
        this.left = Arm.of(torso, "left");
        this.flags = new ModelPart[FLAGGED_SPEARS.length];
        for (int i = 0; i < flags.length; i++) {
            flags[i] = torso.getChild("spear_" + FLAGGED_SPEARS[i]).getChild("flag");
        }
        this.skirt = root.getChild("skirt");
        this.train = skirt.getChild("train");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition torso = root.addOrReplaceChild("torso", CubeListBuilder.create()
                .texOffs(98, 21).addBox(-4.0f, -14.0f, -2.5f, 8, 12, 5), PartPose.offset(0.0f, 9.5f, 0.0f));
        PartDefinition head = torso.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(74, 0).addBox(-5.0f, -10.0f, -5.0f, 10, 11, 10), PartPose.offsetAndRotation(0.0f, -13.5f, 0.0f, 0.15f, 0.0f, 0.0f));
        PartDefinition face = head.addOrReplaceChild("face", CubeListBuilder.create()
                .texOffs(0, 32).addBox(-4.0f, -8.0f, -7.0f, 8, 7, 8, new CubeDeformation(-0.35f))
                .texOffs(98, 38).addBox(-3.0f, -1.3f, -6.8f, 6, 5, 4), PartPose.offset(0.0f, 0.0f, -0.2f));
        face.addOrReplaceChild("jaw", CubeListBuilder.create()
                .texOffs(48, 36).addBox(-3.0f, 0.0f, -6.0f, 6, 3, 6), PartPose.offsetAndRotation(0.0f, 2.5f, -1.0f, 0.2f, 0.0f, 0.0f));
        addSword(addArm(torso, "right", -1));
        addArm(torso, "left", 1);
        // Spears: x at the back, tilt back, fan out, length and the shaft's texture column.
        addSpear(torso, 0, -3.5f, -0.12f, -0.72f, 25, 12);
        addSpear(torso, 1, -1.8f, -0.16f, -0.36f, 29, 4);
        addSpear(torso, 2, 0.5f, -0.2f, 0.02f, 26, 8);
        addSpear(torso, 3, 2.2f, -0.14f, 0.3f, 31, 0);
        addSpear(torso, 4, 3.6f, -0.12f, 0.66f, 25, 12);
        // The shroud down to the ground: a front and a torn train on the other three sides.
        PartDefinition skirt = root.addOrReplaceChild("skirt", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-5.0f, -1.0f, -3.5f, 10, 17, 7), PartPose.offset(0.0f, 7.5f, 0.0f));
        skirt.addOrReplaceChild("train", CubeListBuilder.create()
                .texOffs(74, 21).addBox(-5.5f, 0.0f, 0.0f, 11, 19, 1), PartPose.offsetAndRotation(0.0f, -3.0f, 3.0f, 0.28f, 0.0f, 0.0f));
        CubeListBuilder side = CubeListBuilder.create().texOffs(16, 0).addBox(-0.5f, 0.0f, -3.0f, 1, 18, 7);
        skirt.addOrReplaceChild("left_train", side, PartPose.offsetAndRotation(5.0f, -3.0f, 0.0f, 0.0f, 0.0f, -0.2f));
        skirt.addOrReplaceChild("right_train", side, PartPose.offsetAndRotation(-5.0f, -3.0f, 0.0f, 0.0f, 0.0f, 0.2f));
        return LayerDefinition.create(mesh, 128, 64);
    }

    /** A torn sleeve, a bare forearm and a hand of long fingers. Returns the hand. {@code side} is -1 for the right arm. */
    private static PartDefinition addArm(PartDefinition torso, String name, int side) {
        PartDefinition upper = torso.addOrReplaceChild(name + "_arm", CubeListBuilder.create()
                .texOffs(32, 24).addBox(-2.0f, -1.0f, -2.0f, 4, 12, 4), PartPose.offsetAndRotation(5.5f * side, -12.0f, 0.0f, 0.0f, 0.0f, -0.1f * side));
        PartDefinition forearm = upper.addOrReplaceChild(name + "_forearm", CubeListBuilder.create()
                .texOffs(114, 0).addBox(-1.0f, 0.0f, -1.0f, 2, 11, 2), PartPose.offsetAndRotation(0.0f, 8.0f, 0.0f, -0.25f, 0.0f, 0.0f));
        PartDefinition hand = forearm.addOrReplaceChild(name + "_hand", CubeListBuilder.create()
                .texOffs(114, 13).addBox(-1.5f, 0.0f, -1.0f, 3, 3, 2), PartPose.offset(0.0f, 10.5f, 0.0f));
        CubeListBuilder finger = CubeListBuilder.create().texOffs(122, 7).addBox(-0.5f, 0.0f, -0.5f, 1, 5, 1);
        CubeListBuilder shortFinger = CubeListBuilder.create().texOffs(124, 13).addBox(-0.5f, 0.0f, -0.5f, 1, 4, 1);
        hand.addOrReplaceChild("finger_0", finger, PartPose.offsetAndRotation(-1.2f, 2.6f, -0.2f, -0.25f, 0.0f, 0.18f));
        hand.addOrReplaceChild("finger_1", finger, PartPose.offsetAndRotation(0.0f, 2.6f, -0.2f, -0.25f, 0.0f, 0.0f));
        hand.addOrReplaceChild("finger_2", shortFinger, PartPose.offsetAndRotation(1.2f, 2.6f, -0.2f, -0.25f, 0.0f, -0.18f));
        return hand;
    }

    /** The bone blade, square to the forearm, with real notches along both edges. */
    private static void addSword(PartDefinition hand) {
        CubeListBuilder sword = CubeListBuilder.create()
                .texOffs(66, 0).addBox(-0.5f, -23.0f, -2.0f, 1, 19, 3)
                .texOffs(114, 18).addBox(-0.5f, -24.0f, -1.0f, 1, 1, 2)
                .texOffs(16, 25).addBox(-1.0f, -4.0f, -3.5f, 2, 1, 6)
                .texOffs(122, 0).addBox(-0.5f, -3.0f, -1.0f, 1, 5, 2)
                .texOffs(64, 24).addBox(-1.0f, 2.0f, -1.5f, 2, 1, 3)
                .texOffs(120, 18);
        for (int y : new int[] {8, 14, 19, 21}) {
            sword.addBox(-0.5f, -y, -3.0f, 1, 1, 1);
        }
        for (int y : new int[] {11, 17}) {
            sword.addBox(-0.5f, -y, 1.0f, 1, 1, 1);
        }
        hand.addOrReplaceChild("sword", sword, PartPose.offsetAndRotation(0.0f, 3.0f, -1.0f, -Mth.HALF_PI, 0.0f, 0.0f));
    }

    private static void addSpear(PartDefinition torso, int index, float x, float back, float fan, int length, int column) {
        PartDefinition spear = torso.addOrReplaceChild("spear_" + index, CubeListBuilder.create()
                .texOffs(column, 0).addBox(-0.5f, -length, -0.5f, 1, length, 1), PartPose.offsetAndRotation(x, -4.0f, 2.5f, back, 0.0f, fan));
        if (index == FLAGGED_SPEARS[0] || index == FLAGGED_SPEARS[1]) {
            spear.addOrReplaceChild("flag", CubeListBuilder.create()
                    .texOffs(48, 24).addBox(0.0f, 0.0f, 0.0f, 7, 11, 1), PartPose.offset(0.0f, 4.0f - length, 0.0f));
        }
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(BoneLord lord, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        head.yRot = netHeadYaw * Mth.DEG_TO_RAD;
        head.xRot += headPitch * Mth.DEG_TO_RAD;
        // He glides: the body leans into the way and the shroud trails behind, with no steps to see.
        float pace = Math.min(1.0f, limbSwingAmount);
        float breath = Mth.sin(ageInTicks * 0.07f);
        torso.xRot = 0.12f * pace;
        head.xRot -= 0.12f * pace;
        torso.y += breath * 0.25f;
        train.xRot += 0.22f * pace + breath * 0.03f;
        skirt.zRot = Mth.sin(limbSwing * 0.4f) * 0.05f * pace;
        for (int i = 0; i < flags.length; i++) {
            flags[i].yRot = Mth.sin(ageInTicks * 0.09f + i * 2.0f) * 0.25f + 0.3f * pace;
        }
        if (lord.isAggressive()) {
            // Hunting: the blade held low ahead, the empty hand open, the mouth agape.
            right.bend(-0.45f, 0.25f, -1.0f, -0.35f);
            left.bend(-0.3f + breath * 0.06f, -0.42f, -0.55f, -0.15f);
            jaw.xRot = 0.5f + breath * 0.05f;
        } else {
            // At rest he stands guard, the blade upright before him with its point to the ground.
            right.bend(-0.35f + breath * 0.03f, 0.15f, -1.0f, -0.2f);
            left.upper().xRot -= breath * 0.03f;
            jaw.xRot += breath * 0.04f;
        }
        if (attackTime > 0.0f) {
            blow(attackTime);
        }
    }

    /** One swing: the blade goes over the head in the first quarter, falls in line with the arm, and returns to the pose it left. */
    private void blow(float time) {
        float raise = Math.min(1.0f, time / 0.25f);
        float fall = Mth.clamp((time - 0.25f) / 0.4f, 0.0f, 1.0f);
        float rest = Mth.clamp((time - 0.75f) / 0.25f, 0.0f, 1.0f);
        right.bend(swing(right.upper().xRot, -2.7f, -0.8f, raise, fall, rest), swing(right.upper().zRot, 0.12f, 0.0f, raise, fall, rest),
                swing(right.forearm().xRot, -0.55f, -0.25f, raise, fall, rest), swing(right.hand().xRot, -0.45f, -1.2f, raise, fall, rest));
        // Inwards as it falls, so the blade crosses in front of whoever he strikes.
        right.upper().yRot = swing(0.0f, 0.0f, -0.55f, raise, fall, rest);
        torso.xRot = swing(torso.xRot, -0.12f, 0.25f, raise, fall, rest);
        jaw.xRot = swing(jaw.xRot, 1.0f, 0.9f, raise, fall, rest);
    }

    private static float swing(float from, float up, float down, float raise, float fall, float rest) {
        return Mth.lerp(rest, Mth.lerp(fall, Mth.lerp(raise, from, up), down), from);
    }
}
