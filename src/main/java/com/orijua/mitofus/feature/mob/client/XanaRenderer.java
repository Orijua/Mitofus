package com.orijua.mitofus.feature.mob.client;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.mob.Xana;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/** The xana: copper hair, a crown of flowers and what is left of her golden chains. */
public final class XanaRenderer extends MobRenderer<Xana, XanaModel> {
    private static final ResourceLocation TEXTURE = Mitofus.id("textures/entity/xana.png");

    public XanaRenderer(EntityRendererProvider.Context context) {
        super(context, new XanaModel(context.bakeLayer(XanaModel.LAYER)), 0.4f);
    }

    @Override
    public ResourceLocation getTextureLocation(Xana xana) {
        return TEXTURE;
    }
}
