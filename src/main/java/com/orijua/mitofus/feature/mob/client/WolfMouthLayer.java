package com.orijua.mitofus.feature.mob.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.orijua.mitofus.Mitofus;
import net.minecraft.client.model.WolfModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.WolfRenderer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Wolf;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * The open mouth of a wolf that is about to bite (ReadableAttacks sets the synced "aggressive" flag for it). The vanilla
 * snout is one solid box, so it stays as the upper jaw and this layer hangs a lower jaw under it, in the wolf's own fur.
 */
public final class WolfMouthLayer extends RenderLayer<Wolf, WolfModel<Wolf>> {
    private static final ModelLayerLocation LAYER = new ModelLayerLocation(Mitofus.id("wolf_mouth"), "main");
    private static final ResourceLocation INSIDE = Mitofus.id("textures/entity/wolf_mouth.png");
    private static final float OPEN = 0.7f;

    /** The vanilla model with nothing in it but the mouth, so that it follows the head, also a pup's. */
    private final WolfModel<Wolf> model;
    private final ModelPart fur;
    private final ModelPart inside;

    private WolfMouthLayer(RenderLayerParent<Wolf, WolfModel<Wolf>> parent, EntityModelSet models) {
        super(parent);
        ModelPart root = models.bakeLayer(LAYER);
        model = new WolfModel<>(root);
        fur = root.getChild("head").getChild("real_head").getChild("fur");
        inside = root.getChild("head").getChild("real_head").getChild("inside");
    }

    public static void registerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(LAYER, WolfMouthLayer::create);
    }

    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        if (event.getRenderer(EntityType.WOLF) instanceof WolfRenderer wolves) {
            wolves.addLayer(new WolfMouthLayer(wolves, event.getEntityModels()));
        }
    }

    private static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        CubeListBuilder nothing = CubeListBuilder.create();
        for (String part : new String[]{"body", "upper_body", "right_hind_leg", "left_hind_leg", "right_front_leg", "left_front_leg"}) {
            root.addOrReplaceChild(part, nothing, PartPose.ZERO);
        }
        root.addOrReplaceChild("tail", nothing, PartPose.ZERO).addOrReplaceChild("real_tail", nothing, PartPose.ZERO);
        PartDefinition head = root.addOrReplaceChild("head", nothing, PartPose.offset(-1.0f, 13.5f, -7.0f))
                .addOrReplaceChild("real_head", nothing, PartPose.ZERO);
        PartPose hinge = PartPose.offsetAndRotation(1.0f, 2.6f, -2.0f, OPEN, 0, 0);
        // The lower jaw takes the bottom row of the snout's own pixels in every wolf's texture.
        head.addOrReplaceChild("fur", CubeListBuilder.create().texOffs(0, 12).addBox(-1.5f, 0, -3, 3, 1, 4), hinge);
        CubeDeformation small = new CubeDeformation(-0.2f);
        PartDefinition inside = head.addOrReplaceChild("inside", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-0.5f, 3.1f, -5, 3, 0, 3) // palate
                .texOffs(0, 8).addBox(-0.6f, 2.8f, -5.1f, 1, 1, 1, small)
                .texOffs(0, 8).addBox(1.6f, 2.8f, -5.1f, 1, 1, 1, small), PartPose.ZERO);
        inside.addOrReplaceChild("tongue", CubeListBuilder.create()
                .texOffs(0, 4).addBox(-1.5f, -0.1f, -3, 3, 0, 3)
                .texOffs(0, 8).addBox(-1.5f, -0.8f, -3, 1, 1, 1, small)
                .texOffs(0, 8).addBox(0.5f, -0.8f, -3, 1, 1, 1, small), hinge);
        return LayerDefinition.create(mesh, 64, 32);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, Wolf wolf, float swing, float amount, float partialTick, float age,
                       float headYaw, float headPitch) {
        if (!wolf.isAggressive() || wolf.isInvisible()) {
            return;
        }
        getParentModel().copyPropertiesTo(model);
        model.prepareMobModel(wolf, swing, amount, partialTick);
        model.setupAnim(wolf, swing, amount, age, headYaw, headPitch);
        int overlay = LivingEntityRenderer.getOverlayCoords(wolf, 0);
        fur.visible = true;
        inside.visible = false;
        model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(getTextureLocation(wolf))), light, overlay);
        fur.visible = false;
        inside.visible = true;
        model.renderToBuffer(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(INSIDE)), light, overlay);
    }
}
