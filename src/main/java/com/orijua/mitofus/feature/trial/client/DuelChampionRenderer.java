package com.orijua.mitofus.feature.trial.client;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.trial.DuelChampion;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;

/** The duel champion: the player's model with its own skin and the iron it wears. */
public final class DuelChampionRenderer extends HumanoidMobRenderer<DuelChampion, HumanoidModel<DuelChampion>> {
    private static final ResourceLocation TEXTURE = Mitofus.id("textures/entity/duel_champion.png");

    public DuelChampionRenderer(EntityRendererProvider.Context context) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5f);
        addLayer(new HumanoidArmorLayer<>(this, new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), context.getModelManager()));
    }

    @Override
    public ResourceLocation getTextureLocation(DuelChampion entity) {
        return TEXTURE;
    }
}
