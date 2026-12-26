package com.orijua.mitofus.feature.region.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.region.Lobishome;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;

/** The Lobishome: a man half changed into a wolf, with eyes that glow in the dark; the scale attribute makes it bigger. */
public final class LobishomeRenderer extends MobRenderer<Lobishome, LobishomeModel> {
    private static final ResourceLocation TEXTURE = Mitofus.id("textures/entity/lobishome.png");
    private static final RenderType EYES = RenderType.eyes(Mitofus.id("textures/entity/lobishome_eyes.png"));
    /** How far its head, hands and tail reach out of the hitbox, in blocks. */
    private static final double REACH = 1.2;

    public LobishomeRenderer(EntityRendererProvider.Context context) {
        super(context, new LobishomeModel(context.bakeLayer(LobishomeModel.LAYER)), 0.5f);
        addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return EYES;
            }
        });
    }

    /** Also drawn while only the head or the tail, outside the hitbox, is on screen. */
    @Override
    public boolean shouldRender(Lobishome entity, Frustum frustum, double cameraX, double cameraY, double cameraZ) {
        return super.shouldRender(entity, frustum, cameraX, cameraY, cameraZ)
                || entity.shouldRender(cameraX, cameraY, cameraZ) && frustum.isVisible(entity.getBoundingBox().inflate(REACH));
    }

    @Override
    protected void scale(Lobishome entity, PoseStack pose, float partialTick) {
        if (entity.isBaby()) {
            pose.scale(0.5f, 0.5f, 0.5f);
        }
    }

    @Override
    public ResourceLocation getTextureLocation(Lobishome entity) {
        return TEXTURE;
    }
}
