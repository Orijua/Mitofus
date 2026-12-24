package com.orijua.mitofus.feature.mob.client;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.mob.Tarasca;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;

/**
 * La Tarasca as her legend tells it (#624): a lion-faced, horned dragon with a horse's mane, a spiked shell, six clawed legs
 * and a raised serpent's tail. {@link TarascaMesh} holds the shape; this class moves it, always from the rest pose.
 * Rolling hides everything but the shell and spins it. The renderer draws her 1.5x.
 */
public final class TarascaModel extends HierarchicalModel<Tarasca> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Mitofus.id("tarasca"), "main");
    /** Two groups of three legs take turns: front left, middle right and back left against the other three. */
    private static final String[] LEGS = {"fl", "mr", "bl", "fr", "ml", "br"};
    private static final int FRONT_RIGHT = 3;
    private static final int TAIL_PARTS = 6;
    /** How far the shell drops to lie on the ground. */
    private static final float SHELL_DROP = 7.0f;

    private final ModelPart root;
    private final ModelPart shell;
    private final ModelPart neck;
    private final ModelPart upperNeck;
    private final ModelPart head;
    private final ModelPart jaw;
    private final ModelPart[] legs = new ModelPart[LEGS.length];
    private final ModelPart[] tail = new ModelPart[TAIL_PARTS];

    public TarascaModel(ModelPart root) {
        this.root = root;
        this.shell = root.getChild("shell");
        this.neck = root.getChild("neck");
        this.upperNeck = neck.getChild("neck2");
        this.head = upperNeck.getChild("head");
        this.jaw = head.getChild("jaw");
        for (int i = 0; i < LEGS.length; i++) {
            legs[i] = root.getChild(LEGS[i]);
        }
        ModelPart part = root.getChild("tail");
        for (int i = 0; i < TAIL_PARTS; i++) {
            part = part.getChild("t" + i);
            tail[i] = part;
        }
    }

    public static LayerDefinition createLayer() {
        return TarascaMesh.create();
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
        neck.visible = !rolling;
        tail[0].visible = !rolling;
        for (ModelPart leg : legs) {
            leg.visible = !rolling;
        }
        if (rolling) {
            // Pulled into the shell, which drops to the ground and spins.
            shell.y += SHELL_DROP;
            shell.yRot = ageInTicks * 0.9f;
            return;
        }
        // The look is shared between the neck and the head, so the long neck bends instead of breaking.
        float yaw = netHeadYaw * Mth.DEG_TO_RAD * 0.35f;
        float pitch = headPitch * Mth.DEG_TO_RAD * 0.25f;
        upperNeck.yRot += yaw;
        upperNeck.xRot += pitch;
        head.yRot += yaw;
        head.xRot += pitch;
        neck.xRot += Mth.cos(ageInTicks * 0.07f) * 0.03f;
        for (int i = 0; i < TAIL_PARTS; i++) {
            tail[i].yRot += Mth.cos(ageInTicks * 0.06f - i * 0.6f) * 0.07f;
        }
        switch (state) {
            case WINDUP -> {
                // Head low, mouth open, tail up, a front leg pawing the ground.
                neck.xRot += 0.35f;
                upperNeck.xRot -= 0.25f;
                head.xRot += 0.2f;
                jaw.xRot += 0.45f;
                tail[1].xRot += 0.2f;
                legs[FRONT_RIGHT].xRot += -0.6f + Mth.cos(ageInTicks * 0.9f) * 0.5f;
            }
            case CHARGE -> {
                // Neck drawn into the shell and horns first: the head stays over the body, where the hit lands.
                neck.z += 9.0f;
                neck.y += 1.0f;
                neck.xRot += 0.45f;
                head.xRot += 0.3f;
                jaw.xRot += 0.35f;
                for (int i = 1; i < TAIL_PARTS - 1; i++) {
                    tail[i].xRot -= 0.3f;
                }
                gallop(ageInTicks * 1.2f);
            }
            case DAZED -> {
                // Head on the ground, lolling, and the tail dropped.
                neck.xRot += 0.95f;
                upperNeck.xRot -= 0.55f;
                head.zRot += Mth.cos(ageInTicks * 0.25f) * 0.25f;
                jaw.xRot += 0.3f;
                for (int i = 0; i < TAIL_PARTS - 1; i++) {
                    tail[i].xRot -= 0.35f;
                }
            }
            default -> {
                walk(limbSwing * 0.6662f, limbSwingAmount);
                jaw.xRot += Math.max(0.0f, Mth.cos(ageInTicks * 0.05f)) * 0.12f;
                // The bite: she rears her head and opens her mouth wide, then snaps.
                float bite = Mth.sin(attackTime * Mth.PI);
                head.xRot -= bite * 0.3f;
                jaw.xRot += bite * 0.6f;
            }
        }
    }

    private void walk(float step, float amount) {
        float swing = Mth.cos(step) * 0.6f * Math.min(1.0f, amount);
        for (int i = 0; i < legs.length; i++) {
            legs[i].xRot += i < legs.length / 2 ? swing : -swing;
        }
        shell.zRot += swing * 0.05f;
        tail[0].yRot += swing * 0.15f;
    }

    /** Front, middle and back pairs, one after the other. */
    private void gallop(float step) {
        for (int i = 0; i < legs.length; i++) {
            char pair = LEGS[i].charAt(0);
            float delay = pair == 'f' ? 0.0f : pair == 'm' ? Mth.TWO_PI / 3.0f : Mth.TWO_PI * 2.0f / 3.0f;
            legs[i].xRot += Mth.cos(step - delay) * 0.7f;
        }
    }
}
