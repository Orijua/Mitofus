package com.orijua.mitofus.feature.sancho.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.sancho.Mesnada;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Conde Nuno and his knights. Their mail, helmets and shields are part of the model: the armor items they wear only
 * give armor points and are not drawn.
 */
public final class NunoRenderer<T extends Mesnada> extends HumanoidMobRenderer<T, MesnadaModel<T>> {
    private static final ModelLayerLocation NUNO = new ModelLayerLocation(Mitofus.id("conde_nuno"), "main");
    private static final ModelLayerLocation KNIGHT = new ModelLayerLocation(Mitofus.id("mesnadero"), "main");
    /** How far the helmet, shield and cape reach out of the hitbox, in blocks. */
    private static final double REACH = 0.6;

    /** The name floats this much higher than vanilla's, clear of the helmet. */
    private static final double NAME_LIFT = 0.3;

    private final ResourceLocation texture;

    private NunoRenderer(EntityRendererProvider.Context context, ModelLayerLocation layer) {
        super(context, new MesnadaModel<>(context.bakeLayer(layer)), 0.5f);
        this.texture = layer.getModel().withPath(name -> "textures/entity/" + name + ".png");
    }

    public static <T extends Mesnada> NunoRenderer<T> nuno(EntityRendererProvider.Context context) {
        return new NunoRenderer<>(context, NUNO);
    }

    public static <T extends Mesnada> NunoRenderer<T> knight(EntityRendererProvider.Context context) {
        return new NunoRenderer<>(context, KNIGHT);
    }

    public static void registerLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(NUNO, NunoMesh::create);
        event.registerLayerDefinition(KNIGHT, KnightMesh::create);
    }

    /** Also drawn while only what sticks out of the hitbox is on screen. */
    @Override
    public boolean shouldRender(T entity, Frustum frustum, double cameraX, double cameraY, double cameraZ) {
        return super.shouldRender(entity, frustum, cameraX, cameraY, cameraZ)
                || entity.shouldRender(cameraX, cameraY, cameraZ) && frustum.isVisible(entity.getBoundingBox().inflate(REACH));
    }

    @Override
    protected void renderNameTag(T entity, Component name, PoseStack pose, MultiBufferSource buffers, int light, float partialTick) {
        pose.pushPose();
        pose.translate(0, NAME_LIFT, 0);
        super.renderNameTag(entity, name, pose, buffers, light, partialTick);
        pose.popPose();
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return texture;
    }
}
