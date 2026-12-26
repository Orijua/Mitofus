package com.orijua.mitofus.feature.training.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.TrainingBalance;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.form.ElementTypeDefinition;
import com.orijua.mitofus.feature.training.TrainingDummy;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.util.FastColor;

import java.util.Optional;

/**
 * A straw body on a wooden cross foot, arms out, with a sackcloth head. It wears its profile: a red ring when neutral, an iron
 * breastplate and helmet when it has armor, a ring and bands in the element's color when it has one. 128x64 texture; the ring
 * and the bands are grey in it and tinted here.
 */
public final class TrainingDummyModel extends EntityModel<TrainingDummy> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Mitofus.id("training_dummy"), "main");
    private static final int NEUTRAL_RING = 0xFFDC2626;
    /** The bands' middle grey in the texture: their tint is raised so that this grey shows the element's own color. */
    private static final float BAND_GREY = 0xBE / 255.0f;

    private final ModelPart body;
    private final ModelPart tuft;
    private final ModelPart armor;
    private final ModelPart ring;
    private final ModelPart bands;
    private int ringColor = NEUTRAL_RING;
    private int bandColor = -1;

    public TrainingDummyModel(ModelPart root) {
        this.body = root.getChild("body");
        this.tuft = body.getChild("tuft");
        this.armor = root.getChild("armor");
        this.ring = root.getChild("ring");
        this.bands = root.getChild("bands");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(38, 0).addBox(-4.5f, 4.0f, -3.0f, 9, 11, 6)
                .texOffs(86, 0).addBox(-3.5f, -3.0f, -3.5f, 7, 7, 7)
                .texOffs(0, 29).addBox(-7.0f, 22.0f, -1.5f, 14, 2, 3)
                .texOffs(34, 29).addBox(-1.5f, 15.0f, -1.5f, 3, 7, 3)
                .texOffs(46, 29).addBox(-10.0f, 4.0f, -2.0f, 5, 4, 4)
                .texOffs(46, 29).addBox(5.0f, 4.0f, -2.0f, 5, 4, 4)
                .texOffs(64, 29).addBox(-12.0f, 5.0f, -1.0f, 8, 2, 2)
                .texOffs(64, 29).addBox(4.0f, 5.0f, -1.0f, 8, 2, 2), PartPose.ZERO);
        body.addOrReplaceChild("cross_foot", CubeListBuilder.create()
                .texOffs(0, 29).addBox(-7.0f, 22.0f, -1.5f, 14, 2, 3), PartPose.rotation(0.0f, (float) Math.PI / 2, 0.0f));
        body.addOrReplaceChild("tuft", CubeListBuilder.create()
                .texOffs(114, 0).addBox(-1.5f, -5.0f, -1.5f, 3, 2, 3), PartPose.ZERO);
        root.addOrReplaceChild("armor", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-5.5f, 4.0f, -4.0f, 11, 9, 8)
                .texOffs(0, 17).addBox(-4.0f, -5.0f, -4.0f, 8, 4, 8)
                .texOffs(32, 17).addBox(-4.5f, -1.0f, -4.5f, 9, 1, 9), PartPose.ZERO);
        root.addOrReplaceChild("ring", CubeListBuilder.create()
                .texOffs(68, 0).addBox(-4.5f, 4.0f, -3.0f, 9, 11, 0, new CubeDeformation(0.1f)), PartPose.ZERO);
        CubeDeformation around = new CubeDeformation(0.2f);
        root.addOrReplaceChild("bands", CubeListBuilder.create()
                .texOffs(68, 17).addBox(-4.0f, 2.0f, -4.0f, 8, 2, 8)
                .texOffs(100, 17).addBox(-3.5f, -1.0f, -3.5f, 7, 1, 7, new CubeDeformation(0.3f))
                .texOffs(114, 6).addBox(-8.0f, 4.0f, -2.0f, 1, 4, 4, around)
                .texOffs(114, 6).addBox(7.0f, 4.0f, -2.0f, 1, 4, 4, around), PartPose.ZERO);
        return LayerDefinition.create(mesh, 128, 64);
    }

    /** It does not move; it only shows what its profile stands in for. */
    @Override
    public void setupAnim(TrainingDummy dummy, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        TrainingBalance.Profile profile = dummy.profile();
        Optional<Integer> element = profile.element()
                .flatMap(id -> Definitions.get(dummy.level(), ModDatapackRegistries.ELEMENT_TYPE, id))
                .map(ElementTypeDefinition::color);
        boolean armored = profile.armor() > 0 || profile.armorToughness() > 0;
        armor.visible = armored;
        tuft.visible = !armored;
        ring.visible = !armored;
        bands.visible = element.isPresent();
        ringColor = element.map(FastColor.ARGB32::opaque).orElse(NEUTRAL_RING);
        bandColor = element.map(TrainingDummyModel::raised).orElse(-1);
    }

    /** {@code color} as bright as {@link #BAND_GREY} asks for, or as its strongest channel allows without changing the hue. */
    private static int raised(int color) {
        int red = FastColor.ARGB32.red(color);
        int green = FastColor.ARGB32.green(color);
        int blue = FastColor.ARGB32.blue(color);
        float factor = Math.min(1 / BAND_GREY, 255.0f / Math.max(1, Math.max(red, Math.max(green, blue))));
        return FastColor.ARGB32.color(255, (int) (red * factor), (int) (green * factor), (int) (blue * factor));
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
        body.render(poseStack, buffer, packedLight, packedOverlay, color);
        armor.render(poseStack, buffer, packedLight, packedOverlay, color);
        ring.render(poseStack, buffer, packedLight, packedOverlay, FastColor.ARGB32.multiply(color, ringColor));
        bands.render(poseStack, buffer, packedLight, packedOverlay, FastColor.ARGB32.multiply(color, bandColor));
    }
}
