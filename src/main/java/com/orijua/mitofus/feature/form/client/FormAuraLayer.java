package com.orijua.mitofus.feature.form.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.vfx.VfxCue;
import com.orijua.mitofus.feature.vfx.VfxRules;
import com.orijua.mitofus.feature.vfx.client.VfxSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * The body layer of a form aura: the player model, a little larger than armor so it shows over it, drawn again with the
 * element's scrolling texture, glowing in the dark. Additive layers brighten (like the charged creeper); translucent
 * ones can also darken. The player's own skin and armor are never replaced. It is not drawn in first person, where the
 * body is not drawn either.
 */
public final class FormAuraLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public static final ModelLayerLocation WIDE = new ModelLayerLocation(Mitofus.id("form_aura"), "main");
    public static final ModelLayerLocation SLIM = new ModelLayerLocation(Mitofus.id("form_aura"), "slim");
    /** Larger than the outer armor (1.0), so the layer sits over it. */
    private static final CubeDeformation INFLATE = new CubeDeformation(1.15F);

    private final PlayerModel<AbstractClientPlayer> model;

    public FormAuraLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent,
                         PlayerModel<AbstractClientPlayer> model) {
        super(parent);
        this.model = model;
    }

    public static void registerDefinitions(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(WIDE, () -> LayerDefinition.create(PlayerModel.createMesh(INFLATE, false), 64, 64));
        event.registerLayerDefinition(SLIM, () -> LayerDefinition.create(PlayerModel.createMesh(INFLATE, true), 64, 64));
    }

    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins()) {
            boolean slim = skin == PlayerSkin.Model.SLIM;
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                renderer.addLayer(new FormAuraLayer(renderer,
                        new PlayerModel<>(event.getEntityModels().bakeLayer(slim ? SLIM : WIDE), slim)));
            }
        }
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, AbstractClientPlayer player, float limbSwing,
                       float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (!FormAuras.shown(player)) {
            return;
        }
        FormAuras.cue(player).flatMap(cue -> cue.aura().get().overlay()).ifPresent(overlay -> {
            boolean own = player == Minecraft.getInstance().player;
            float alpha = VfxRules.overlayAlpha(overlay.alpha(), VfxSettings.intensity(), own ? VfxSettings.own() : VfxSettings.others());
            if (alpha <= 0) {
                return;
            }
            getParentModel().copyPropertiesTo(model);
            model.setAllVisible(true);
            // The inflated base parts already cover the skin's outer layer.
            model.hat.visible = false;
            model.jacket.visible = false;
            model.leftSleeve.visible = false;
            model.rightSleeve.visible = false;
            model.leftPants.visible = false;
            model.rightPants.visible = false;
            model.prepareMobModel(player, limbSwing, limbSwingAmount, partialTick);
            model.setupAnim(player, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch);

            float time = player.tickCount + partialTick;
            float u = (time * overlay.scroll().get(0)) % 1.0F;
            float v = (time * overlay.scroll().get(1)) % 1.0F;
            VertexConsumer consumer;
            int color;
            if (overlay.blend() == VfxCue.Blend.ADDITIVE) {
                // Additive blending ignores alpha: the strength dims the colour instead, as the charged creeper does.
                consumer = buffer.getBuffer(RenderType.energySwirl(overlay.texture(), u, v));
                int level = Math.round(alpha * 255);
                color = 0xFF000000 | level << 16 | level << 8 | level;
            } else {
                consumer = new OffsetUv(buffer.getBuffer(RenderType.entityTranslucentEmissive(overlay.texture())), u, v);
                color = Math.round(alpha * 255) << 24 | 0xFFFFFF;
            }
            model.renderToBuffer(poseStack, consumer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, color);
        });
    }

    /** Shifts the texture coordinates, so a translucent layer scrolls like the additive one (the texture repeats). */
    private record OffsetUv(VertexConsumer delegate, float du, float dv) implements VertexConsumer {
        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            delegate.addVertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            delegate.setColor(red, green, blue, alpha);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            delegate.setUv(u + du, v + dv);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            delegate.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            delegate.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            delegate.setNormal(x, y, z);
            return this;
        }
    }
}
