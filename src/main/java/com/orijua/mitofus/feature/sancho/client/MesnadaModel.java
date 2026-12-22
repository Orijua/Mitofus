package com.orijua.mitofus.feature.sancho.client;

import com.orijua.mitofus.feature.sancho.Mesnada;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;

/** Moves Conde Nuno and his knights: vanilla's humanoid with the shield arm held up and a cape that trails behind. */
public final class MesnadaModel<T extends Mesnada> extends HumanoidModel<T> {
    /** The angle at which the shield stands upright: ARM in the art generator. */
    private static final float SHIELD_ARM_X = -0.62f;
    private static final float SHIELD_ARM_Y = 0.2f;

    /** The cape's panels from the shoulders down: three for Nuno, two for a knight. */
    private final ModelPart[] cape;

    public MesnadaModel(ModelPart root) {
        super(root);
        ModelPart top = body.getChild("capeA");
        ModelPart middle = top.getChild("capeB");
        cape = middle.hasChild("capeC") ? new ModelPart[]{top, middle, middle.getChild("capeC")} : new ModelPart[]{top, middle};
    }

    @Override
    public void setupAnim(T mob, float swing, float amount, float age, float headYaw, float headPitch) {
        super.setupAnim(mob, swing, amount, age, headYaw, headPitch);
        leftArm.xRot = SHIELD_ARM_X + leftArm.xRot * 0.12f;
        leftArm.yRot += SHIELD_ARM_Y;
        leftArm.zRot = 0;
        float walk = Math.min(amount, 1.0f);
        for (int i = 0; i < cape.length; i++) {
            cape[i].resetPose();
            cape[i].xRot += walk * (i == 0 ? 0.45f : 0.15f) + Mth.sin(age * 0.07f - i * 0.8f) * 0.02f;
            if (i > 0) {
                cape[i].xRot += Mth.sin(swing * 1.33f - i * 0.8f) * walk * 0.06f;
            }
        }
    }
}
