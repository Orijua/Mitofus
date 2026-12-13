package com.orijua.mitofus.feature.region.client;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.region.GuestiaWanderer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.ResourceLocation;

/** The Güestia Wanderer: the player's model with its own hooded pilgrim skin, holding its candle. */
public final class GuestiaWandererRenderer extends HumanoidMobRenderer<GuestiaWanderer, HumanoidModel<GuestiaWanderer>> {
    private static final ResourceLocation TEXTURE = Mitofus.id("textures/entity/guestia_wanderer.png");

    public GuestiaWandererRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5f);
    }

    @Override
    public ResourceLocation getTextureLocation(GuestiaWanderer entity) {
        return TEXTURE;
    }
}
