package com.orijua.mitofus.feature.region.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.region.GuestiaWanderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;

/** The Güestia Wanderer: a soul in its shroud that floats behind a burning bone, whose light shows on its body in the dark. */
public final class GuestiaWandererRenderer extends MobRenderer<GuestiaWanderer, GuestiaWandererModel> {
    private static final ResourceLocation TEXTURE = Mitofus.id("textures/entity/guestia_wanderer.png");
    private static final RenderType GLOW = RenderType.eyes(Mitofus.id("textures/entity/guestia_wanderer_glow.png"));
    /** How far its light, knot and hands reach out of the hitbox, in blocks. */
    private static final double REACH = 0.8;

    public GuestiaWandererRenderer(EntityRendererProvider.Context context) {
        super(context, new GuestiaWandererModel(context.bakeLayer(GuestiaWandererModel.LAYER)), 0.45f);
        addLayer(new EyesLayer<>(this) {
            @Override
            public RenderType renderType() {
                return GLOW;
            }
        });
        // Its candle is the burning bone of the model; anything else it picked up shows in its free hand.
        addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()) {
            @Override
            public void render(PoseStack pose, MultiBufferSource buffers, int light, GuestiaWanderer entity, float swing, float amount,
                               float partialTick, float age, float headYaw, float headPitch) {
                if (!entity.getMainHandItem().is(Items.CANDLE)) {
                    super.render(pose, buffers, light, entity, swing, amount, partialTick, age, headYaw, headPitch);
                }
            }
        });
    }

    /** Also drawn while only its light or its knot, outside the hitbox, is on screen. */
    @Override
    public boolean shouldRender(GuestiaWanderer entity, Frustum frustum, double cameraX, double cameraY, double cameraZ) {
        return super.shouldRender(entity, frustum, cameraX, cameraY, cameraZ)
                || entity.shouldRender(cameraX, cameraY, cameraZ) && frustum.isVisible(entity.getBoundingBox().inflate(REACH));
    }

    @Override
    public ResourceLocation getTextureLocation(GuestiaWanderer entity) {
        return TEXTURE;
    }
}
