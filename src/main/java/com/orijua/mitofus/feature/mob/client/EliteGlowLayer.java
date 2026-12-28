package com.orijua.mitofus.feature.mob.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.form.ElementTypeDefinition;
import com.orijua.mitofus.feature.mob.MobLevel;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.MagmaCube;
import net.minecraft.world.entity.monster.Slime;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * The glow of an elite: a bright rim around its body in the color of its element, white when it has none. Unlike the
 * vanilla glowing outline it is drawn in the world with the depth test on, so walls hide it like the mob itself.
 */
public final class EliteGlowLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static final int NO_ELEMENT = 0xFFFFFF;
    /** One pixel of a model, in blocks. */
    private static final float PIXEL = 1 / 16f;
    private static final float RIM = 0.5f * PIXEL;
    private static final float HALO = 1.25f * PIXEL;
    private static final int RIM_ALPHA = 0xE6000000;
    private static final int HALO_ALPHA = 0x50000000;

    private EliteGlowLayer(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    /** Every living creature's renderer gets the layer: elites are rolled for any hostile mob, other mods' included. */
    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (EntityType<?> type : event.getEntityTypes()) {
            if (event.getRenderer(type) instanceof LivingEntityRenderer<?, ?> renderer) {
                add(renderer);
            }
        }
    }

    private static <T extends LivingEntity, M extends EntityModel<T>> void add(LivingEntityRenderer<T, M> renderer) {
        renderer.addLayer(new EliteGlowLayer<>(renderer));
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, T entity, float limbSwing,
                       float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (entity.isInvisible() || !entity.getExistingData(ModAttachments.MOB_LEVEL).map(MobLevel::elite).orElse(false)) {
            return;
        }
        int color = color(entity);
        float covered = covered(entity);
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucentEmissive(WHITE));
        draw(poseStack, consumer, covered + HALO, HALO_ALPHA | color);
        draw(poseStack, consumer, covered + RIM, RIM_ALPHA | color);
    }

    private void draw(PoseStack poseStack, VertexConsumer consumer, float width, int color) {
        getParentModel().renderToBuffer(poseStack, new RimVertices(consumer, width), LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, color);
    }

    /** The RGB of the elite's element, from its {@code element_type} file. */
    private static int color(LivingEntity elite) {
        return elite.getData(ModAttachments.MOB_LEVEL).element()
                .flatMap(id -> Definitions.get(elite.level(), ModDatapackRegistries.ELEMENT_TYPE, id))
                .map(ElementTypeDefinition::color).orElse(NO_ELEMENT);
    }

    /** How far armor or a slime's jelly sticks out of the body, so the rim shows around it too. */
    private static float covered(LivingEntity elite) {
        if (elite instanceof Slime slime && !(elite instanceof MagmaCube)) {
            return slime.getSize() * PIXEL;
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR && !elite.getItemBySlot(slot).isEmpty()) {
                return PIXEL;
            }
        }
        return 0;
    }
}
