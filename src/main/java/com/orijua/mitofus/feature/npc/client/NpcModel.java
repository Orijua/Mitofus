package com.orijua.mitofus.feature.npc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.orijua.mitofus.Mitofus;
import java.util.EnumSet;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ArmedModel;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.AbstractVillager;

/**
 * The body of the mod's people: free arms with elbows and hands, knees and a skirt split for each leg, on the same 64x64
 * textures as vanilla's villager model. They breathe, blink, walk, wave when the player comes near and have gestures of
 * their own ({@link Manner}).
 */
public final class NpcModel<T extends Mob> extends HierarchicalModel<T> implements ArmedModel {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Mitofus.id("npc"), "main");

    /** How a character stands and what he does now and then. */
    public enum Manner {
        /** Arms folded; he nods. */
        PLAIN(13),
        APPRENTICE(12),
        COACHMAN(14),
        /** Fists on his hips; he wipes his forehead. */
        BLACKSMITH(13),
        /** Arms folded; he strokes his beard. */
        CHIEF(13);

        /** The row of the texture where his eyes are, for the eyelids. */
        private final int eyeRow;

        Manner(int eyeRow) {
            this.eyeRow = eyeRow;
        }
    }

    /** An arm bent at the shoulder (x, y, z) and at the elbow (x, z), as for the right one; the left one mirrors it. */
    private record ArmPose(float x, float y, float z, float elbowX, float elbowZ) {
    }

    /** {@code side} is -1 for the right one and 1 for the left one. */
    private record Limb(ModelPart upper, ModelPart lower, int side) {
        /** Goes from where it is to a pose, all the way at {@code amount} 1. */
        void ease(float amount, ArmPose pose) {
            upper.xRot = Mth.lerp(amount, upper.xRot, pose.x);
            upper.yRot = Mth.lerp(amount, upper.yRot, -side * pose.y);
            upper.zRot = Mth.lerp(amount, upper.zRot, -side * pose.z);
            lower.xRot = Mth.lerp(amount, lower.xRot, pose.elbowX);
            lower.zRot = Mth.lerp(amount, lower.zRot, -side * pose.elbowZ);
        }
    }

    private static final int GESTURE_EVERY = 200;
    private static final int GESTURE_TICKS = 62;
    private static final int GREETING_TICKS = 38;
    /** He waves at a player who comes this near, and again only after he has gone farther than the second distance. */
    private static final double GREETS_WITHIN = 5.5;
    private static final double FORGETS_BEYOND = 8;

    private final Manner manner;
    private final ModelPart root;
    private final ModelPart hips;
    private final ModelPart torso;
    private final ModelPart head;
    private final ModelPart lids;
    private final Limb rightArm;
    private final Limb leftArm;
    private final Limb rightLeg;
    private final Limb leftLeg;
    private final ModelPart rightSkirt;
    private final ModelPart leftSkirt;
    /** Who has seen the player come near, and at what age. */
    private final Map<Mob, Float> greeted = new WeakHashMap<>();

    public NpcModel(ModelPart root, Manner manner) {
        this.root = root;
        this.manner = manner;
        hips = root.getChild("hips");
        torso = hips.getChild("torso");
        head = torso.getChild("head");
        lids = head.getChild("lids");
        rightArm = limb(torso, "right_arm", -1);
        leftArm = limb(torso, "left_arm", 1);
        rightLeg = limb(hips, "right_leg", -1);
        leftLeg = limb(hips, "left_leg", 1);
        rightSkirt = hips.getChild("right_skirt");
        leftSkirt = hips.getChild("left_skirt");
        lids.y = manner.eyeRow - 13;
        lids.setInitialPose(lids.storePose());
    }

    private static Limb limb(ModelPart parent, String name, int side) {
        ModelPart upper = parent.getChild(name);
        return new Limb(upper, upper.getChild("lower"), side);
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition hips = mesh.getRoot().addOrReplaceChild("hips", CubeListBuilder.create(), PartPose.offset(0, 12, 0));
        PartDefinition torso = hips.addOrReplaceChild("torso", CubeListBuilder.create()
                .texOffs(16, 20).addBox(-4, -12, -3, 8, 12, 6)
                .texOffs(0, 38).addBox(-4, -12.25f, -3, 8, 12, 6, new CubeDeformation(0.5f, 0.25f, 0.5f)), PartPose.ZERO);
        addHead(torso);
        for (int side : new int[]{-1, 1}) {
            addArm(torso, side);
            addLeg(hips, side);
            addSkirt(hips, side);
        }
        return LayerDefinition.create(mesh, 64, 64);
    }

    private static void addHead(PartDefinition torso) {
        PartDefinition head = torso.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4, -10, -4, 8, 10, 8), PartPose.offset(0, -12, 0));
        PartDefinition hat = head.addOrReplaceChild("hat", CubeListBuilder.create()
                .texOffs(32, 0).addBox(-4, -10, -4, 8, 10, 8, new CubeDeformation(0.51f)), PartPose.ZERO);
        hat.addOrReplaceChild("rim", CubeListBuilder.create()
                .texOffs(30, 47).addBox(-8, -8, -6, 16, 16, 1), PartPose.rotation(-Mth.HALF_PI, 0, 0));
        head.addOrReplaceChild("nose", CubeListBuilder.create()
                .texOffs(24, 0).addBox(-1, -1, -6, 2, 4, 2), PartPose.offset(0, -2, 0));
        // Two bits of the forehead, a hair in front of the eyes.
        head.addOrReplaceChild("lids", CubeListBuilder.create()
                .texOffs(11, 10).addBox(-3, -5, -4.02f, 2, 1, 0, EnumSet.of(Direction.NORTH))
                .texOffs(11, 10).addBox(1, -5, -4.02f, 2, 1, 0, EnumSet.of(Direction.NORTH)), PartPose.ZERO);
    }

    /** The sleeve comes from the folded arms of the villager texture, and the hand from the skin of the nose. */
    private static void addArm(PartDefinition torso, int side) {
        boolean mirror = side > 0;
        PartDefinition arm = torso.addOrReplaceChild(name(side, "arm"), CubeListBuilder.create()
                .texOffs(44, 22).mirror(mirror).addBox(-2, -2, -2, 4, 6, 4), PartPose.offset(6 * side, -10, 0));
        CubeListBuilder lower = CubeListBuilder.create()
                .texOffs(40, 38).mirror(mirror).addBox(-2, -0.5f, -2, 4, 4, 4, new CubeDeformation(0.12f)).mirror(false);
        arm.addOrReplaceChild("lower", addHand(lower), PartPose.offset(0, 4, 0));
    }

    /** The texture has no room for a hand, so each side of this cube shows the same strip of skin. */
    private static CubeListBuilder addHand(CubeListBuilder arm) {
        float top = 3.4f;
        int u = 24;
        int v = 3;
        Direction[] sides = {Direction.WEST, Direction.NORTH, Direction.EAST, Direction.SOUTH};
        for (int i = 0; i < sides.length; i++) {
            arm.texOffs(u - 4 * i, v - 4).addBox(-2, top, -2, 4, 2, 4, EnumSet.of(sides[i]));
        }
        return arm.texOffs(u - 4, v).addBox(-2, top, -2, 4, 2, 4, EnumSet.of(Direction.DOWN))
                .texOffs(u - 8, v).addBox(-2, top, -2, 4, 2, 4, EnumSet.of(Direction.UP));
    }

    private static void addLeg(PartDefinition hips, int side) {
        boolean mirror = side > 0;
        PartDefinition leg = hips.addOrReplaceChild(name(side, "leg"), CubeListBuilder.create()
                .texOffs(0, 22).mirror(mirror).addBox(-2, 0, -2, 4, 6, 4), PartPose.offset(2 * side, 0, 0));
        leg.addOrReplaceChild("lower", CubeListBuilder.create()
                .texOffs(0, 28).mirror(mirror).addBox(-2, 0, -2, 4, 6, 4, new CubeDeformation(0.02f)), PartPose.offset(0, 6, 0));
    }

    /** Half of the lower robe: its front, its back and its outer side. */
    private static void addSkirt(PartDefinition hips, int side) {
        boolean right = side < 0;
        float x = right ? -4.25f : 0.25f;
        hips.addOrReplaceChild(name(side, "skirt"), CubeListBuilder.create()
                .texOffs(right ? 0 : 4, 50).addBox(x, 0, -3, 4, 8, 6, EnumSet.of(Direction.NORTH, right ? Direction.WEST : Direction.EAST))
                .texOffs(right ? 8 : 4, 50).addBox(x, 0, -3, 4, 8, 6, EnumSet.of(Direction.SOUTH)), PartPose.ZERO);
    }

    private static String name(int side, String limb) {
        return (side < 0 ? "right_" : "left_") + limb;
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(T npc, float swing, float amount, float age, float headYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        // Each one at his own moment, so that two neighbours do not move as one.
        float time = age + npc.getId() * 37;
        float walking = Math.min(1, amount * 1.6f);
        float still = 1 - walking;
        head.xRot = headPitch * Mth.DEG_TO_RAD;
        head.yRot = headYaw * Mth.DEG_TO_RAD;
        lids.visible = time % 74 < 3;

        float breath = wave(time, 64);
        breathe(time, breath, still);
        walk(swing * 0.6662f, walking, breath);
        if (npc.getMainHandItem().isEmpty()) {
            stand(breath, still);
        }
        float gesture = time % GESTURE_EVERY - 90;
        gesture(time, still * smooth(gesture / 10) * smooth((GESTURE_TICKS - gesture) / 10));
        greet(sinceGreeting(npc, age), still);
        if (npc instanceof AbstractVillager villager && villager.getUnhappyCounter() > 0) {
            head.xRot = 0.4f;
            head.zRot = 0.3f * Mth.sin(0.45f * age);
        }
        strike();
    }

    /** The chest fills and the weight goes from one leg to the other while he stands. */
    private void breathe(float time, float breath, float still) {
        float shift = still * Mth.clamp(wave(time, 230) * 2.2f, -1, 1);
        torso.xRot += breath * 0.012f;
        torso.y += breath * 0.12f;
        torso.zRot += shift * 0.035f;
        head.xRot -= breath * 0.02f;
        head.zRot -= shift * 0.06f;
        hips.x += shift * 0.7f;
        rightLeg.upper.zRot += shift * 0.06f;
        leftLeg.upper.zRot += shift * 0.06f;
        Limb resting = shift > 0 ? rightLeg : leftLeg;
        resting.upper.xRot -= Math.abs(shift) * 0.08f;
        resting.lower.xRot += Math.abs(shift) * 0.12f;
    }

    /** The shoulders turn against the hips and each half of the skirt follows its leg. */
    private void walk(float angle, float walking, float breath) {
        float cos = Mth.cos(angle);
        float sin = Mth.sin(angle);
        hips.y += Math.abs(cos) * 1.3f * walking;
        hips.yRot -= cos * 0.08f * walking;
        hips.zRot += sin * 0.03f * walking;
        torso.xRot += 0.07f * walking;
        torso.yRot += cos * 0.2f * walking;
        head.xRot -= (0.05f - Math.abs(cos) * 0.04f) * walking;
        head.yRot -= cos * 0.12f * walking;
        for (Limb leg : new Limb[]{rightLeg, leftLeg}) {
            leg.upper.xRot -= (leg.side * cos * 0.62f + 0.05f) * walking;
            leg.lower.xRot += Math.max(0, -leg.side * sin) * walking;
            ModelPart skirt = leg == rightLeg ? rightSkirt : leftSkirt;
            skirt.xRot = leg.upper.xRot * 0.7f;
            skirt.zRot = leg.upper.zRot - leg.side * 0.04f * walking;
        }
        for (Limb arm : new Limb[]{rightArm, leftArm}) {
            arm.upper.xRot = arm.side * cos * 0.65f * walking;
            arm.upper.zRot = -arm.side * (0.07f + breath * 0.015f);
            arm.lower.xRot = -0.12f - (0.25f + Math.max(0, -arm.side * cos) * 0.45f) * walking;
        }
    }

    private void stand(float breath, float still) {
        if (manner == Manner.BLACKSMITH) {
            ArmPose fistOnHip = new ArmPose(0.25f, 0, 0.62f, -0.25f, -1.15f);
            rightArm.ease(still, fistOnHip);
            leftArm.ease(still, fistOnHip);
        } else {
            rightArm.ease(still, new ArmPose(-0.62f + breath * 0.03f, 0, 0.1f, -0.1f, -1.5f));
            leftArm.ease(still, new ArmPose(-0.85f + breath * 0.03f, 0, 0.1f, -0.1f, -1.5f));
        }
    }

    /** What he does every ten seconds or so. */
    private void gesture(float time, float amount) {
        switch (manner) {
            case CHIEF -> {
                float stroke = wave(time, 26);
                rightArm.ease(amount, new ArmPose(-0.95f + stroke * 0.05f, -0.25f, 0.05f, -1.45f + stroke * 0.16f, -0.35f));
                head.xRot += amount * 0.1f;
                head.zRot += amount * 0.07f;
            }
            case BLACKSMITH -> {
                rightArm.ease(amount, new ArmPose(-2.2f, -0.2f, 0.15f, -1.1f, -0.5f + wave(time, 22) * 0.35f));
                head.xRot -= amount * 0.08f;
            }
            default -> {
                head.xRot += amount * 0.14f * wave(time, 24);
                torso.xRot += amount * 0.03f;
            }
        }
    }

    /** How long ago the player of this client came near, in ticks; below 0 while he is far. */
    private float sinceGreeting(T npc, float age) {
        LocalPlayer player = Minecraft.getInstance().player;
        double distance = player == null ? Double.MAX_VALUE : player.distanceTo(npc);
        if (distance > FORGETS_BEYOND) {
            greeted.remove(npc);
        } else if (distance < GREETS_WITHIN) {
            greeted.putIfAbsent(npc, age);
        }
        Float start = greeted.get(npc);
        return start == null ? -1 : age - start;
    }

    private void greet(float since, float still) {
        float time = since - 6;
        float amount = still * smooth(time / 7) * smooth((GREETING_TICKS - time) / 8);
        rightArm.ease(amount, new ArmPose(-0.25f, 0, 2.35f, 0, 0.35f + Mth.sin(time * 0.75f) * 0.35f));
        torso.zRot -= amount * 0.04f;
        head.zRot += amount * 0.06f;
    }

    /** A hammer blow, or a notice nailed to the board: the arm goes up and comes down. */
    private void strike() {
        if (attackTime <= 0) {
            return;
        }
        float raised = Mth.sin(Mth.clamp(attackTime, 0, 1) * Mth.PI);
        rightArm.ease(raised, new ArmPose(-2.1f, 0, 0.1f, -0.6f, 0));
        torso.xRot += raised * 0.08f;
    }

    /** Where a held item goes: in the hand, as vanilla places it from the shoulder of a straight arm. */
    @Override
    public void translateToHand(HumanoidArm side, PoseStack poseStack) {
        Limb arm = side == HumanoidArm.RIGHT ? rightArm : leftArm;
        for (ModelPart part : new ModelPart[]{root, hips, torso, arm.upper, arm.lower}) {
            part.translateAndRotate(poseStack);
        }
        poseStack.translate(-arm.side / 16f, -4 / 16f, 0);
    }

    private static float wave(float time, float period) {
        return Mth.sin(time / period * Mth.TWO_PI);
    }

    /** From 0 to 1 with a soft start and end. */
    private static float smooth(float time) {
        float t = Mth.clamp(time, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
