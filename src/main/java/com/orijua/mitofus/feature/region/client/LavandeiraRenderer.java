package com.orijua.mitofus.feature.region.client;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.region.Lavandeira;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/** The lavandeira: a bent old woman in a kerchief with a wrung sheet that never comes clean. */
public final class LavandeiraRenderer extends MobRenderer<Lavandeira, LavandeiraModel> {
    private static final ResourceLocation TEXTURE = Mitofus.id("textures/entity/lavandeira.png");
    /** How far the sheet reaches out of the hitbox, in blocks. */
    private static final double REACH = 3.5;

    public LavandeiraRenderer(EntityRendererProvider.Context context) {
        super(context, new LavandeiraModel(context.bakeLayer(LavandeiraModel.LAYER)), 0.45f);
    }

    /** Also drawn while only the sheet, outside the hitbox, is on screen. */
    @Override
    public boolean shouldRender(Lavandeira entity, Frustum frustum, double cameraX, double cameraY, double cameraZ) {
        return super.shouldRender(entity, frustum, cameraX, cameraY, cameraZ)
                || entity.shouldRender(cameraX, cameraY, cameraZ) && frustum.isVisible(entity.getBoundingBox().inflate(REACH));
    }

    @Override
    public ResourceLocation getTextureLocation(Lavandeira entity) {
        return TEXTURE;
    }
}
