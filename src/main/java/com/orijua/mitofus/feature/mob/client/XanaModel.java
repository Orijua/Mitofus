package com.orijua.mitofus.feature.mob.client;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.mob.Xana;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.util.Mth;

/** Moves the xana ({@link XanaMesh}): captive she reaches for the water, free she carries the stone in her right hand and walks. */
public final class XanaModel extends HierarchicalModel<Xana> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Mitofus.id("xana"), "main");

    private final ModelPart root;
    private final ModelPart head;
    private final ModelPart skirt;
    private final ModelPart footRight;
    private final ModelPart footLeft;
    private final ModelPart armRight;
    private final ModelPart armLeft;
    private final ModelPart foreRight;
    private final ModelPart foreLeft;
    private final ModelPart stone;

    public XanaModel(ModelPart root) {
        this.root = root;
        ModelPart body = root.getChild("w").getChild("b");
        head = body.getChild("head");
        skirt = body.getChild("skirt");
        footRight = body.getChild("footR");
        footLeft = body.getChild("footL");
        armRight = body.getChild("armR");
        armLeft = body.getChild("armL");
        foreRight = armRight.getChild("foreR");
        foreLeft = armLeft.getChild("foreL");
        stone = foreRight.getChild("handR").getChild("stone");
    }

    public static LayerDefinition createLayer() {
        return XanaMesh.create();
    }

    @Override
    public ModelPart root() {
        return root;
    }

    @Override
    public void setupAnim(Xana xana, float walk, float pace, float age, float headYaw, float headPitch) {
        root.getAllParts().forEach(ModelPart::resetPose);
        float step = Mth.cos(walk * 0.66f) * Math.min(1.0f, pace);
        float breath = Mth.sin(age * 0.07f) * 0.03f;
        stone.visible = xana.carriesStone();
        head.setRotation(0.06f + breath, headYaw * Mth.DEG_TO_RAD, 0.0f);
        skirt.zRot = step * 0.05f;
        footRight.z += step * 2.5f;
        footLeft.z -= step * 2.5f;
        if (xana.isCaptive()) {
            armRight.setRotation(-1.25f + breath, 0.0f, 0.12f);
            foreRight.setRotation(-0.35f, 0.0f, 0.0f);
            armLeft.setRotation(-0.3f, 0.0f, -0.14f);
            foreLeft.setRotation(-0.35f, 0.0f, 0.0f);
        } else if (xana.carriesStone()) {
            armRight.setRotation(-0.95f + breath, 0.0f, 0.05f);
            foreRight.setRotation(-0.5f, 0.35f, 0.0f);
            armLeft.setRotation(-0.7f - breath, 0.0f, -0.05f);
            foreLeft.setRotation(-0.6f, -0.35f, 0.0f);
        } else {
            armRight.setRotation(-0.2f - step * 0.4f, 0.0f, 0.1f);
            foreRight.setRotation(-0.25f, 0.0f, 0.0f);
            armLeft.setRotation(-0.2f + step * 0.4f, 0.0f, -0.1f);
            foreLeft.setRotation(-0.25f, 0.0f, 0.0f);
        }
    }
}
