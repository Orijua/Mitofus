package com.orijua.mitofus.feature.region.client;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.region.Lobishome;
import com.orijua.mitofus.feature.region.LobishomeMotion;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;

/**
 * Moves the Lobishome: a walk on hands and feet, a gallop, a leap with both arms out, claw blows with one hand and then the
 * other, a roar, a howl, and how it takes a hit and dies. Each part adds its own movement to the pose, so they blend.
 */
public final class LobishomeModel extends HierarchicalModel<Lobishome> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Mitofus.id("lobishome"), "main");

    private static final float TURN = Mth.TWO_PI;
    private static final int HACKLES = 5;

    /** An arm or a leg. {@code side} is 1 for the left one and -1 for the right one. */
    private record Limb(ModelPart upper, ModelPart lower, ModelPart end, int side) {
    }

    /** Where a foot is in its step: {@code along} from 1, in front, to -1, behind; {@code lift} above 0 on its way back. */
    private record Step(float along, float lift) {
    }

    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart trunk;
    private final ModelPart chest;
    private final ModelPart neck;
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart browL;
    private final ModelPart browR;
    private final ModelPart earL;
    private final ModelPart earR;
    private final Limb armL;
    private final Limb armR;
    private final Limb legL;
    private final Limb legR;
    private final Limb[] arms;
    private final Limb[] legs;
    private final ModelPart[] hackles = new ModelPart[HACKLES];
    private final ModelPart[] tail;

    private float partialTick;
    /** 0 on the ground, 1 in the middle of a leap. */
    private float leap;
    /** 0 calm, 1 after a prey. */
    private float hunt;

    public LobishomeModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        trunk = body.getChild("trunk");
        chest = trunk.getChild("chest");
        neck = trunk.getChild("neck");
        head = neck.getChild("head");
        jaw = head.getChild("jaw");
        browL = head.getChild("browL");
        browR = head.getChild("browR");
        earL = head.getChild("earL");
        earR = head.getChild("earR");
        armL = arm("L", 1);
        armR = arm("R", -1);
        legL = leg("L", 1);
        legR = leg("R", -1);
        arms = new Limb[]{armL, armR};
        legs = new Limb[]{legL, legR};
        for (int i = 0; i < HACKLES; i++) {
            hackles[i] = trunk.getChild("hackle" + i);
        }
        ModelPart tail0 = trunk.getChild("tail0");
        ModelPart tail1 = tail0.getChild("tail1");
        tail = new ModelPart[]{tail0, tail1, tail1.getChild("tail2")};
    }

    private Limb arm(String name, int side) {
        ModelPart fore = trunk.getChild("arm" + name).getChild("fore" + name);
        return new Limb(trunk.getChild("arm" + name), fore, fore.getChild("hand" + name), side);
    }

    private Limb leg(String name, int side) {
        ModelPart shin = trunk.getChild("leg" + name).getChild("shin" + name);
        return new Limb(trunk.getChild("leg" + name), shin, shin, side);
    }

    public static LayerDefinition createLayer() {
        return LobishomeMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void prepareMobModel(Lobishome mob, float swing, float amount, float partialTick) {
        this.partialTick = partialTick;
        leap = mob.motion().leap(partialTick);
        hunt = mob.motion().hunt(partialTick);
    }

    @Override
    public void setupAnim(Lobishome mob, float swing, float amount, float age, float headYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        LobishomeMotion motion = mob.motion();
        float moving = Math.min(amount * 1.15f, 1) * (1 - leap);
        float gallop = smooth((amount - 0.5f) / 0.3f);
        float cycle = swing * 0.6662f / TURN;
        breathe(age, 1 - moving);
        look(headYaw, headPitch);
        face(mob, age, moving);
        stalk(motion.reach(partialTick), moving, gallop);
        run(cycle, moving, gallop);
        swishTail(age, cycle, moving, gallop);
        leap(motion.climb(partialTick));
        land(motion.landing(partialTick));
        roar(motion.roar(partialTick), age);
        howl(motion.howl(partialTick), age);
        claw(motion.claw(partialTick), motion.clawSide());
        if (mob.hurtTime > 0) {
            flinch((mob.hurtTime - partialTick) / 10, mob.getId() % 2 == 0 ? -1 : 1);
        }
        if (mob.deathTime > 0) {
            collapse((mob.deathTime + partialTick) / 14);
        }
    }

    /** The chest fills, faster in the hunt, and the weight goes from one side to the other while it stands. */
    private void breathe(float age, float still) {
        float breath = breath(age);
        chest.xScale = 1 + 0.025f * breath;
        chest.yScale = 1 + 0.03f * breath;
        float shift = Mth.sin(age * 0.043f) * still;
        body.x += shift * 0.6f;
        body.zRot += shift * 0.035f;
        neck.zRot -= shift * 0.05f;
        for (Limb arm : arms) {
            arm.upper.zRot -= shift * 0.05f;
        }
        for (Limb leg : legs) {
            leg.upper.zRot -= shift * 0.05f;
        }
    }

    private float breath(float age) {
        return Mth.sin(age * Mth.lerp(hunt, 0.1f, 0.28f));
    }

    private void look(float headYaw, float headPitch) {
        float yaw = Mth.clamp(headYaw, -60, 60) * Mth.DEG_TO_RAD;
        neck.yRot += yaw * 0.4f;
        head.yRot += yaw * 0.6f;
        head.zRot += yaw * 0.18f;
        head.xRot += Mth.clamp(headPitch, -22, 40) * Mth.DEG_TO_RAD;
    }

    /** Calm: head low, sad brows and an ear that twitches now and then. Hunting: head up, frown, ears back, open jaw. */
    private void face(Lobishome mob, float age, float moving) {
        float breath = breath(age);
        neck.xRot += Mth.lerp(hunt, 0.42f, -0.05f) + breath * 0.035f;
        browL.zRot += (1 - hunt) * 0.55f;
        browR.zRot -= (1 - hunt) * 0.55f;
        jaw.xRot += Mth.lerp(hunt, -0.4f, 0.02f + 0.07f * breath + Mth.sin(age * 1.9f) * 0.025f);
        float ownTime = mob.getId() * 13 + age;
        earL.zRot += twitch(ownTime / 61, 9) * 0.5f - hunt * 0.25f;
        earR.zRot -= twitch(ownTime / 83, 11) * 0.5f - hunt * 0.25f;
        earL.xRot -= hunt * 0.35f;
        earR.xRot -= hunt * 0.35f;
        for (int i = 0; i < HACKLES; i++) {
            hackles[i].xRot += hunt * (0.38f - i * 0.03f) + Mth.sin(age * 0.5f + i) * 0.03f * (hunt + moving);
        }
    }

    /** A quick movement in the first 1/{@code speed} of each cycle. */
    private static float twitch(float cycle, float speed) {
        return bell(Mth.frac(cycle) * speed, 0.3f, 0.6f);
    }

    /** Low in front while it closes in; with its prey in reach, it half rises with its hands open at its sides. */
    private void stalk(float reach, float moving, float gallop) {
        float stalk = hunt * (1 - gallop * moving) * (1 - leap);
        float still = stalk * (1 - moving * 0.7f);
        body.xRot += stalk * moving * 0.1f;
        body.z += reach * 8;
        rear(still * 0.36f);
        neck.xRot += still * 0.3f;
        for (Limb arm : arms) {
            arm.upper.xRot -= still * 0.1f;
            arm.upper.zRot -= arm.side * still * 0.3f;
            arm.lower.xRot -= still * 0.35f;
            arm.end.xRot += still * 0.35f;
        }
    }

    /** A four-beat walk that turns into a gallop: both hands almost together, then both feet. */
    private void run(float cycle, float moving, float gallop) {
        float stance = Mth.lerp(gallop, 0.64f, 0.42f);
        float stride = Mth.lerp(gallop, 0.52f, 0.95f) * moving;
        stepArm(armL, step(cycle + Mth.lerp(gallop, 0.75f, 0.08f), stance), stride, moving);
        stepArm(armR, step(cycle + Mth.lerp(gallop, 0.25f, 0), stance), stride, moving);
        stepLeg(legL, step(cycle + Mth.lerp(gallop, 0.5f, 0.52f), stance), stride, moving);
        stepLeg(legR, step(cycle + Mth.lerp(gallop, 0, 0.44f), stance), stride, moving);

        float angle = cycle * TURN;
        float walking = moving * (1 - gallop);
        body.y += Mth.cos(2 * angle) * 0.55f * walking;
        body.yRot += Mth.cos(angle) * 0.08f * walking;
        body.zRot += Mth.sin(angle) * 0.07f * walking;
        neck.xRot += Mth.sin(2 * angle) * 0.06f * walking;
        neck.yRot -= Mth.cos(angle) * 0.08f * walking;
        neck.zRot -= Mth.sin(angle) * 0.05f * walking;

        float galloping = moving * gallop;
        float pitch = pitch(angle);
        body.xRot += pitch * galloping;
        body.y -= (1.4f + 1.6f * Mth.cos(2 * angle)) * galloping;
        neck.xRot -= (pitch + 0.12f) * galloping;
        head.xRot += 0.06f * galloping;
        trunk.zScale = 1 + 0.05f * Mth.cos(angle) * galloping;
    }

    /** How the trunk rocks in the gallop. */
    private static float pitch(float angle) {
        return Mth.sin(angle + 0.5f) * 0.2f;
    }

    /** On the ground for {@code stance} of the cycle, moving back at a steady pace, and then a quick lifted return. */
    private static Step step(float cycle, float stance) {
        float at = Mth.frac(cycle);
        if (at < stance) {
            return new Step(1 - 2 * at / stance, 0);
        }
        float back = (at - stance) / (1 - stance);
        return new Step(2 * smooth(back) - 1, Mth.sin(back * Mth.PI));
    }

    private static void stepArm(Limb arm, Step step, float stride, float moving) {
        arm.upper.xRot -= step.along * stride + step.lift * 0.25f * moving;
        arm.lower.xRot -= step.lift * 0.95f * moving;
        arm.end.xRot += step.along * stride * 0.55f + step.lift * 1.3f * moving;
    }

    private static void stepLeg(Limb leg, Step step, float stride, float moving) {
        leg.upper.xRot -= step.along * stride + step.lift * 0.2f * moving;
        leg.lower.xRot += step.lift * 0.55f * moving - Math.max(0, -step.along) * 0.35f * stride;
    }

    /** Each piece of the tail follows the one before it, a moment later. */
    private void swishTail(float age, float cycle, float moving, float gallop) {
        float angle = cycle * TURN;
        float galloping = moving * gallop;
        for (int i = 0; i < tail.length; i++) {
            tail[i].yRot += Mth.sin(age * 0.06f - i * 0.6f) * (0.1f + 0.05f * i) * (1 - moving)
                    + Mth.cos(angle - i * 0.8f) * (0.16f + 0.08f * i) * moving;
            tail[i].xRot += (galloping * 0.5f + leap * 0.4f) / (i + 1) + pitch(angle) * galloping * (i + 1) * 0.5f
                    - hunt * 0.1f * (1 - moving);
        }
    }

    /** Going up it stretches out, claws first; coming down it gathers its legs under it. */
    private void leap(float climb) {
        float up = Mth.clamp(climb * 3.2f, -1, 1);
        float rise = (up + 1) / 2;
        body.xRot -= leap * up * 0.5f;
        neck.xRot += leap * up * 0.3f;
        jaw.xRot += leap * 0.65f;
        for (Limb arm : arms) {
            arm.upper.xRot -= leap * Mth.lerp(rise, 1.35f, 2.1f);
            arm.upper.zRot -= arm.side * leap * 0.45f * rise;
            arm.lower.xRot += leap * 0.45f;
            arm.end.xRot -= leap * 0.5f * rise;
        }
        for (Limb leg : legs) {
            leg.upper.xRot += leap * Mth.lerp(rise, -0.5f, 1.25f);
            leg.lower.xRot += leap * Mth.lerp(rise, 0.35f, -0.75f);
        }
    }

    /** Its weight sinks into arms and legs. */
    private void land(float time) {
        float sink = bell(time, 0.25f, 0.25f);
        body.y += 2.6f * sink;
        body.xRot += 0.12f * sink;
        neck.xRot -= 0.15f * sink;
        for (Limb arm : arms) {
            arm.upper.xRot -= 0.35f * sink;
            arm.upper.zRot -= arm.side * 0.35f * sink;
            arm.lower.xRot -= 0.35f * sink;
        }
        for (Limb leg : legs) {
            leg.upper.xRot -= 0.35f * sink;
            leg.lower.xRot += 0.5f * sink;
        }
    }

    /** It has seen a prey: it rears up with its arms open. */
    private void roar(float time, float age) {
        float roar = bell(time, 0.28f, 0.6f) * (1 - leap);
        rear(0.72f * roar);
        neck.xRot += 0.25f * roar;
        head.xRot -= 0.15f * roar;
        head.zRot += Mth.sin(age * 1.7f) * 0.05f * roar;
        jaw.xRot += (0.6f + Mth.sin(age * 2.4f) * 0.08f) * roar;
        for (Limb arm : arms) {
            arm.upper.xRot -= 0.55f * roar;
            arm.upper.zRot -= arm.side * 0.75f * roar;
            arm.lower.xRot -= 0.3f * roar;
            arm.end.xRot -= 0.5f * roar;
        }
    }

    private void howl(float time, float age) {
        float howl = bell(time, 0.2f, 0.8f);
        rear(0.22f * howl);
        neck.xRot -= 1.15f * howl;
        head.xRot -= 0.75f * howl;
        jaw.xRot += (0.8f + Mth.sin(age * 0.9f) * 0.05f) * howl;
        for (Limb arm : arms) {
            arm.upper.xRot += 0.2f * howl;
        }
    }

    /** One hand goes up in a blink and rakes across while it bites. The hit lands when the rake starts. */
    private void claw(float time, int side) {
        if (time >= 1) {
            return;
        }
        float raised = 0.12f;
        float rake = smooth((time - raised) / 0.26f);
        float blow = time < raised ? smooth(time / 0.14f) : 1 - smooth((time - 0.5f) / 0.5f);
        Limb arm = side > 0 ? armL : armR;
        Limb other = side > 0 ? armR : armL;
        rear(0.12f * blow);
        body.z -= 4 * rake * blow;
        body.yRot += side * Mth.lerp(rake, -0.35f, 0.4f) * blow;
        body.zRot += side * Mth.lerp(rake, -0.12f, 0.16f) * blow;
        neck.xRot += 0.35f * rake * blow;
        neck.yRot -= side * Mth.lerp(rake, -0.3f, 0.3f) * blow;
        jaw.xRot += 0.7f * smooth((time - 0.1f) / 0.15f) * (1 - smooth((time - 0.38f) / 0.08f));
        arm.upper.xRot += Mth.lerp(rake, -2.5f, -0.85f) * blow;
        arm.upper.yRot += side * Mth.lerp(rake, -0.7f, 0.95f) * blow;
        arm.upper.zRot -= side * Mth.lerp(rake, 0.9f, -0.1f) * blow;
        arm.lower.xRot += 0.5f * blow;
        arm.end.xRot += Mth.lerp(rake, -0.7f, 0.8f) * blow;
        other.upper.xRot -= 0.25f * blow;
    }

    /** A hit turns its head away and bends it to one side. */
    private void flinch(float left, int side) {
        float pain = Mth.sin(Mth.clamp(left, 0, 1) * Mth.PI);
        neck.xRot += 0.3f * pain;
        neck.yRot += side * 0.55f * pain;
        jaw.xRot += 0.5f * pain;
        body.y += 1.2f * pain;
        body.zRot += side * 0.16f * pain;
    }

    /** Its limbs give way while it falls on its side. */
    private void collapse(float time) {
        float limp = smooth(time);
        neck.xRot += 0.5f * limp;
        jaw.xRot += 0.3f * limp;
        armL.upper.xRot -= 0.8f * limp;
        armR.upper.xRot -= 0.5f * limp;
        legL.upper.xRot -= 0.6f * limp;
        legL.lower.xRot += 0.4f * limp;
        legR.upper.xRot -= 0.3f * limp;
        tail[0].xRot -= 0.4f * limp;
    }

    /** Raises the front about the hips; the feet stay down. */
    private void rear(float angle) {
        body.xRot -= angle;
        body.y -= 5.5f * Mth.sin(angle);
        body.z += 5.5f * (1 - Mth.cos(angle));
        for (Limb leg : legs) {
            leg.upper.xRot += angle;
        }
    }

    /** From 0 to 1 with a soft start and end. */
    private static float smooth(float time) {
        float t = Mth.clamp(time, 0, 1);
        return t * t * (3 - 2 * t);
    }

    /** Goes up until {@code top}, stays, and comes down from {@code fall} to 1. Flat outside 0 to 1. */
    private static float bell(float time, float top, float fall) {
        if (time <= 0 || time >= 1) {
            return 0;
        }
        return time < top ? smooth(time / top) : time > fall ? smooth((1 - time) / (1 - fall)) : 1;
    }
}
