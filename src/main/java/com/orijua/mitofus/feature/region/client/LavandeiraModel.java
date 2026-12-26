package com.orijua.mitofus.feature.region.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.region.Lavandeira;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import org.joml.Vector3f;

/**
 * Moves the lavandeira: she scrubs, holds out the sheet, leans and twists to one side, nods, raises the sheet over her head and
 * cracks it. Each state has a pose and she goes from the last one shown to the next. The sheet hangs from her hands: it starts
 * where they are.
 */
public final class LavandeiraModel extends HierarchicalModel<Lavandeira> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Mitofus.id("lavandeira"), "main");

    private static final int SEGMENTS = 8;
    /** The sheet's length at rest, in pixels. */
    private static final float LENGTH = 24.0f;

    /**
     * Rotations in radians, the same numbers as the art generator's review drawing. {@code first} and {@code bend} are the
     * pitch of the sheet's first piece and of each next one; {@code right} is 1 when only the right hand holds it.
     */
    private record Pose(float trunkX, float trunkY, float headX, float headY, float armLx, float armLy, float armLz, float armRx, float armRy,
                        float armRz, float foreL, float foreR, float first, float bend, float right) {
        static final Pose WASH = new Pose(0.72f, 0, -0.3f, 0, -1.35f, 0.15f, 0, -1.5f, -0.1f, 0, -0.25f, -0.1f, 0.42f, -0.02f, 0);
        static final Pose HOLD = new Pose(0.36f, 0, -0.3f, 0, -1.35f, 0.25f, 0, -1.35f, -0.25f, 0, -0.35f, -0.35f, -0.05f, 0, 0);
        static final Pose CHASE = new Pose(0.3f, 0, -0.25f, 0, -0.5f, 0, -0.2f, -0.9f, 0, 0.1f, -0.5f, -0.5f, 0.9f, 0.05f, 1);
        static final Pose WARN = new Pose(-0.05f, -0.3f, 0.05f, 0.25f, -0.6f, 0, -0.35f, -2.9f, 0, 0.3f, -0.5f, -0.5f, -1.2f, -0.42f, 1);
        static final Pose WHIP = new Pose(0.45f, 0.3f, -0.35f, -0.25f, -0.3f, 0, -0.4f, -1.15f, 0, 0.1f, -0.4f, -0.1f, 0.05f, 0.03f, 1);

        static Pose of(Lavandeira.State state) {
            return switch (state) {
                case WASHING -> WASH;
                case OFFERING, LEANING, NODDING -> HOLD;
                case CHASING -> CHASE;
                case WARNING -> WARN;
                case RECOVERING -> WHIP;
            };
        }

        Pose to(Pose other, float t) {
            return new Pose(Mth.lerp(t, trunkX, other.trunkX), Mth.lerp(t, trunkY, other.trunkY), Mth.lerp(t, headX, other.headX),
                    Mth.lerp(t, headY, other.headY), Mth.lerp(t, armLx, other.armLx), Mth.lerp(t, armLy, other.armLy),
                    Mth.lerp(t, armLz, other.armLz), Mth.lerp(t, armRx, other.armRx), Mth.lerp(t, armRy, other.armRy),
                    Mth.lerp(t, armRz, other.armRz), Mth.lerp(t, foreL, other.foreL), Mth.lerp(t, foreR, other.foreR),
                    Mth.lerp(t, first, other.first), Mth.lerp(t, bend, other.bend), Mth.lerp(t, right, other.right));
        }
    }

    private final ModelPart root;
    private final ModelPart hips;
    private final ModelPart trunk;
    private final ModelPart head;
    private final ModelPart armL;
    private final ModelPart armR;
    private final ModelPart foreL;
    private final ModelPart foreR;
    private final ModelPart clogL;
    private final ModelPart clogR;
    private final ModelPart kerchief;
    private final ModelPart[] sheet = new ModelPart[SEGMENTS];
    private float partialTick;

    public LavandeiraModel(ModelPart root) {
        this.root = root;
        hips = root.getChild("hips");
        trunk = hips.getChild("trunk");
        head = trunk.getChild("head");
        kerchief = head.getChild("kerchief");
        armL = trunk.getChild("armL");
        armR = trunk.getChild("armR");
        foreL = armL.getChild("foreL");
        foreR = armR.getChild("foreR");
        clogL = root.getChild("clogL");
        clogR = root.getChild("clogR");
        ModelPart parent = root;
        for (int i = 0; i < SEGMENTS; i++) {
            sheet[i] = parent.getChild("sheet" + i);
            parent = sheet[i];
        }
    }

    public static LayerDefinition createLayer() {
        return LavandeiraMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(Lavandeira mob, float swing, float amount, float partialTick) {
        this.partialTick = partialTick;
    }

    @Override
    public void setupAnim(Lavandeira mob, float swing, float amount, float age, float headYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        Lavandeira.State state = mob.state();
        float seconds = mob.shownSeconds(partialTick);
        // The crack is quick; the rest takes a moment. A wrung sheet starts from the state before it in the encounter.
        Pose from = switch (state) {
            case OFFERING -> Pose.WASH;
            case LEANING, NODDING, CHASING -> Pose.HOLD;
            case WARNING -> Pose.CHASE;
            case RECOVERING -> Pose.WARN;
            case WASHING -> Pose.WASH;
        };
        Pose pose = from.to(Pose.of(state), smooth(seconds / (state == Lavandeira.State.RECOVERING ? 0.12f : 0.35f)));
        if (state == Lavandeira.State.RECOVERING) {
            pose = pose.to(Pose.CHASE, smooth((seconds - 0.5f) / 0.5f));
        }
        float breath = Mth.sin(age * 0.08f);
        float twist = 0.25f;
        float lean = 0;

        trunk.xRot += pose.trunkX + breath * 0.02f;
        trunk.yRot += pose.trunkY;
        head.xRot += pose.headX - breath * 0.02f;
        head.yRot += pose.headY;
        armL.setRotation(pose.armLx, pose.armLy, pose.armLz);
        armR.setRotation(pose.armRx, pose.armRy, pose.armRz);
        foreL.xRot += pose.foreL;
        foreR.xRot += pose.foreR;

        switch (state) {
            case WASHING -> {
                // She scrubs: both arms go out and back, one a little after the other, and she stops now and then.
                float work = smooth(Mth.sin(age * 0.035f) * 3 + 2);
                armL.xRot += Mth.sin(age * 0.35f) * 0.22f * work;
                armR.xRot += Mth.sin(age * 0.35f + 0.7f) * 0.22f * work;
                trunk.xRot += Mth.sin(age * 0.35f) * 0.05f * work;
                head.yRot += Mth.sin(age * 0.03f) * 0.12f;
            }
            case LEANING -> lean = mob.leanSide() * smooth(seconds / 0.35f);
            case NODDING -> {
                lean = mob.leanSide() * (1 - smooth(seconds / 0.3f));
                head.xRot += 0.35f * Math.max(0, Mth.sin(seconds * 9));
            }
            case CHASING, RECOVERING -> {
                head.yRot += Mth.clamp(headYaw, -40, 40) * Mth.DEG_TO_RAD * (state == Lavandeira.State.CHASING ? 1 : 0);
                kerchief.xRot += amount * 0.5f;
            }
            default -> {
            }
        }
        if (lean != 0) {
            // Her whole body goes to the side she twists to, her hands turn over each other and the sheet winds that way.
            float effort = 1 + Mth.sin(age * 1.1f) * 0.04f;
            hips.zRot += lean * 0.3f * effort;
            hips.x += lean * 2.2f;
            trunk.zRot += lean * 0.3f * effort;
            trunk.yRot += lean * 0.2f;
            head.zRot += lean * 0.25f;
            head.yRot -= lean * 0.15f;
            armL.xRot += lean * 0.35f;
            armR.xRot -= lean * 0.35f;
            twist = Mth.lerp(Math.abs(lean), twist, Math.signum(lean) * 0.45f);
        }
        // Short steps under a long skirt.
        clogL.z += Mth.cos(swing * 1.1f) * 3 * amount;
        clogR.z -= Mth.cos(swing * 1.1f) * 3 * amount;
        clogL.y -= Math.max(0, Mth.sin(swing * 1.1f)) * 1.2f * amount;
        clogR.y -= Math.max(0, -Mth.sin(swing * 1.1f)) * 1.2f * amount;
        hips.y += Math.abs(Mth.cos(swing * 1.1f)) * 0.6f * amount;

        hang(mob, pose, state.wringing() || state == Lavandeira.State.NODDING, twist, lean, age);
        if (state == Lavandeira.State.RECOVERING) {
            sheet[0].zScale = Mth.lerp(smooth((seconds - 0.4f) / 0.4f), 2.0f, 1.0f); // it snaps out to its full reach
        }
    }

    /** Puts the sheet in her hands and, while a player holds the other end, stretches it to them. */
    private void hang(Lavandeira mob, Pose pose, boolean shared, float twist, float lean, float age) {
        Vector3f left = hand(armL, foreL, "handL");
        Vector3f right = hand(armR, foreR, "handR");
        Vector3f grip = left.lerp(right, Mth.lerp(pose.right, 0.5f, 1.0f));
        sheet[0].setPos(grip.x, grip.y, grip.z);
        sheet[0].xRot = pose.first;
        sheet[0].zRot = lean * 0.5f;
        for (int i = 1; i < SEGMENTS; i++) {
            sheet[i].xRot = pose.bend + Mth.sin(age * 0.12f + i * 0.7f) * 0.015f;
            sheet[i].zRot = twist;
        }
        Player player = shared ? mob.holder() : null;
        if (player != null) {
            float away = (float) mob.position().subtract(player.position()).horizontalDistance() * 16;
            sheet[0].zScale = Mth.clamp((away + grip.z - 5) / LENGTH, 0.6f, 2.5f);
        }
    }

    /** Where a hand is, in the model's pixels. */
    private Vector3f hand(ModelPart arm, ModelPart fore, String name) {
        PoseStack stack = new PoseStack();
        for (ModelPart part : new ModelPart[]{hips, trunk, arm, fore, fore.getChild(name)}) {
            part.translateAndRotate(stack);
        }
        return stack.last().pose().transformPosition(new Vector3f(0, 1.5f / 16, 0)).mul(16);
    }

    /** From 0 to 1 with a soft start and end. */
    private static float smooth(float time) {
        float t = Mth.clamp(time, 0, 1);
        return t * t * (3 - 2 * t);
    }
}
