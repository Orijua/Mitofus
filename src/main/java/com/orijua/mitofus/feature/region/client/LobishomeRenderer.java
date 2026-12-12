package com.orijua.mitofus.feature.region.client;

import com.orijua.mitofus.Mitofus;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.WolfRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.animal.Wolf;

/** The Lobishome: the wolf's model with its own texture; the scale attribute makes it bigger. */
public final class LobishomeRenderer extends WolfRenderer {
    private static final ResourceLocation TEXTURE = Mitofus.id("textures/entity/lobishome.png");

    public LobishomeRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(Wolf entity) {
        return TEXTURE;
    }
}
