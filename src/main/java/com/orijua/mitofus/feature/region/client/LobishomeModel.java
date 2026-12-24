package com.orijua.mitofus.feature.region.client;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.region.Lobishome;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;

/** Moves the Lobishome: a walk on hands and feet, a gallop, a leap with both arms out and a claw blow with a bite. */
public final class LobishomeModel extends HierarchicalModel<Lobishome> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Mitofus.id("lobishome"), "main");

    private final ModelPart root;
    private final ModelPart body;
    private final ModelPart neck;
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart browL;
    private final ModelPart browR;
    private final ModelPart armL;
    private final ModelPart armR;
    private final ModelPart foreL;
    private final ModelPart foreR;
    private final ModelPart handL;
    private final ModelPart handR;
    private final ModelPart legL;
    private final ModelPart legR;
    private final ModelPart shinL;
    private final ModelPart shinR;
    private final ModelPart tail0;
    private final ModelPart tail1;
    private final ModelPart tail2;
    /** 0 on the ground, 1 in the middle of a leap. */
    private float leap;
    /** 0 calm, 1 after a prey. */
    private float hunt;

    public LobishomeModel(ModelPart root) {
        this.root = root;
        body = root.getChild("body");
        ModelPart trunk = body.getChild("trunk");
        neck = trunk.getChild("neck");
        head = neck.getChild("head");
        jaw = head.getChild("jaw");
        browL = head.getChild("browL");
        browR = head.getChild("browR");
        armL = trunk.getChild("armL");
        armR = trunk.getChild("armR");
        foreL = armL.getChild("foreL");
        foreR = armR.getChild("foreR");
        handL = foreL.getChild("handL");
        handR = foreR.getChild("handR");
        legL = trunk.getChild("legL");
        legR = trunk.getChild("legR");
        shinL = legL.getChild("shinL");
        shinR = legR.getChild("shinR");
        tail0 = trunk.getChild("tail0");
        tail1 = tail0.getChild("tail1");
        tail2 = tail1.getChild("tail2");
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
        leap = mob.leapAmount(partialTick);
        hunt = mob.huntAmount(partialTick);
    }

    @Override
    public void setupAnim(Lobishome mob, float swing, float amount, float age, float headYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float ground = 1.0f - leap;
        float a = Math.min(amount, 1.0f) * ground;
        float gallop = Mth.clamp((amount - 0.55f) / 0.3f, 0.0f, 1.0f);
        float p = swing * 0.6662f;
        // Calm: head low and sad brows. Hunting: head up, frown, open jaw.
        neck.xRot += Mth.lerp(hunt, 0.35f, 0.0f) + Mth.sin(age * 0.08f) * 0.03f;
        head.yRot += Mth.clamp(headYaw, -60, 60) * Mth.DEG_TO_RAD;
        head.xRot += Mth.clamp(headPitch, -22, 40) * Mth.DEG_TO_RAD;
        browL.zRot += (1.0f - hunt) * 0.55f;
        browR.zRot -= (1.0f - hunt) * 0.55f;
        jaw.xRot += Mth.lerp(hunt, -0.38f, 0.12f + Mth.sin(age * 0.5f) * 0.05f);
        // Diagonal walk that turns into a gallop: both arms together, then both legs.
        float armPhaseL = Mth.cos(p + Mth.lerp(gallop, 0, 0.35f)), armPhaseR = Mth.cos(p + Mth.lerp(gallop, Mth.PI, 0));
        float legPhaseL = Mth.cos(p + Mth.PI), legPhaseR = Mth.cos(p + Mth.lerp(gallop, 0, Mth.PI + 0.35f));
        arm(armL, foreL, handL, armPhaseL * a, Mth.sin(p) * a);
        arm(armR, foreR, handR, armPhaseR * a, -Mth.sin(p) * a);
        legL.xRot += legPhaseL * a * 0.9f;
        legR.xRot += legPhaseR * a * 0.9f;
        shinL.xRot -= Math.max(0, -legPhaseL) * a * 0.5f;
        shinR.xRot -= Math.max(0, -legPhaseR) * a * 0.5f;
        body.xRot += Mth.sin(p) * a * gallop * 0.16f;
        body.y -= Math.abs(Mth.sin(p)) * a * gallop * 1.6f;
        neck.xRot -= Mth.sin(p) * a * gallop * 0.14f;
        tail0.yRot += Mth.cos(p) * 0.3f * a + Mth.sin(age * 0.07f) * 0.08f;
        tail1.yRot += Mth.cos(p - 0.7f) * 0.25f * a;
        tail0.xRot += (gallop * a + leap) * 0.75f;
        tail2.xRot += leap * 0.2f;
        // Leap: stretched out, claws first.
        if (leap > 0) {
            body.xRot -= leap * 0.28f;
            armL.xRot -= leap * 1.5f;
            armR.xRot -= leap * 1.5f;
            armL.yRot -= leap * 0.5f;
            armR.yRot += leap * 0.5f;
            foreL.xRot += leap * 0.35f;
            foreR.xRot += leap * 0.35f;
            handL.xRot += leap * 0.5f;
            handR.xRot += leap * 0.5f;
            legL.xRot += leap * 1.25f;
            legR.xRot += leap * 1.0f;
            shinL.xRot -= leap * 0.55f;
            shinR.xRot -= leap * 0.55f;
            neck.xRot += leap * 0.1f;
            jaw.xRot += leap * 0.4f;
        }
        // Blow: the right claw goes up and rakes across while he bites.
        if (attackTime > 0) {
            float t = attackTime;
            float up = Mth.sin(Mth.clamp(t / 0.45f, 0, 1) * Mth.HALF_PI) * (1 - Mth.clamp((t - 0.45f) / 0.25f, 0, 1));
            float rake = Mth.sin(Mth.clamp((t - 0.4f) / 0.6f, 0, 1) * Mth.PI);
            armR.xRot -= up * 2.3f + rake * 1.5f;
            armR.yRot += up * 0.55f - rake * 0.75f;
            armR.zRot -= up * 0.75f;
            foreR.xRot -= up * 0.1f - rake * 0.4f;
            handR.xRot += rake * 0.4f - up * 0.2f;
            body.xRot -= up * 0.22f;
            body.yRot += up * 0.18f - rake * 0.25f;
            jaw.xRot += up * 0.45f - rake * 0.35f;
            neck.xRot += rake * 0.3f - up * 0.1f;
        }
    }

    private static void arm(ModelPart arm, ModelPart fore, ModelPart hand, float phase, float lift) {
        arm.xRot += phase * 0.75f;
        float bend = Math.max(0, lift);
        arm.xRot -= bend * 0.15f;
        fore.xRot -= bend * 0.7f;
        hand.xRot += bend * 0.7f - phase * 0.25f;
    }
}
