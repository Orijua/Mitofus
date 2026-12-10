package com.orijua.mitofus.feature.sancho.client;

import com.orijua.mitofus.Mitofus;
import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;

/**
 * Conde Nuno and his knights, and the duel champion: the player's model with what they wear (Nuno's crown and robe, the knights' iron).
 */
public final class NunoRenderer<T extends net.minecraft.world.entity.Mob> extends HumanoidMobRenderer<T, HumanoidModel<T>> {
    public static final ResourceLocation NUNO = Mitofus.id("textures/entity/conde_nuno.png");
    public static final ResourceLocation KNIGHT = Mitofus.id("textures/entity/mesnadero.png");
    /** The duel champion wears the knights' look (feature.trial.DuelChampion). */
    public static final ResourceLocation CHAMPION = KNIGHT;

    private final ResourceLocation texture;

    public NunoRenderer(EntityRendererProvider.Context context, ResourceLocation texture) {
        super(context, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER)), 0.5f);
        this.texture = texture;
        addLayer(new HumanoidArmorLayer<>(this, new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidArmorModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), context.getModelManager()));
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return texture;
    }
}
