package com.orijua.mitofus.feature.npc.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.npc.ApprenticeSmith;
import net.minecraft.ChatFormatting;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;

/** The mod's NPCs, drawn with one model and one texture each. */
public final class NpcRenderer<T extends Mob> extends MobRenderer<T, NpcModel<T>> {
    public static final ResourceLocation BLACKSMITH = Mitofus.id("textures/entity/blacksmith.png");
    public static final ResourceLocation APPRENTICE_SMITH = Mitofus.id("textures/entity/apprentice_smith.png");
    public static final ResourceLocation VILLAGE_CHIEF = Mitofus.id("textures/entity/village_chief.png");
    public static final ResourceLocation COACHMAN = Mitofus.id("textures/entity/coachman.png");
    public static final ResourceLocation STOREKEEPER = Mitofus.id("textures/entity/storekeeper.png");
    public static final ResourceLocation VELASCO = Mitofus.id("textures/entity/velasco.png");
    public static final ResourceLocation EXPLORER = Mitofus.id("textures/entity/explorer.png");

    private static final Component ALERT = Component.literal("!").withStyle(ChatFormatting.RED, ChatFormatting.BOLD);
    /** How far above the name tag the "!" floats. */
    private static final double ALERT_RAISE = 0.3;

    private final ResourceLocation texture;

    public NpcRenderer(EntityRendererProvider.Context context, ResourceLocation texture) {
        this(context, texture, NpcModel.Manner.PLAIN);
    }

    public NpcRenderer(EntityRendererProvider.Context context, ResourceLocation texture, NpcModel.Manner manner) {
        super(context, new NpcModel<>(context.bakeLayer(NpcModel.LAYER), manner), 0.5f);
        this.texture = texture;
        addLayer(new ItemInHandLayer<>(this, context.getItemInHandRenderer()));
    }

    @Override
    public ResourceLocation getTextureLocation(T entity) {
        return texture;
    }

    /** An apprentice that stopped on his own (no materials, no room, unpaid...) shows a red "!" over his name. */
    @Override
    public void render(T entity, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource buffer, int packedLight) {
        super.render(entity, entityYaw, partialTick, poseStack, buffer, packedLight);
        if (entity instanceof ApprenticeSmith apprentice && apprentice.status().stopped()) {
            poseStack.pushPose();
            poseStack.translate(0.0, ALERT_RAISE, 0.0);
            renderNameTag(entity, ALERT, poseStack, buffer, packedLight, partialTick);
            poseStack.popPose();
        }
    }

    /** Same size as vanilla villagers. */
    @Override
    protected void scale(T entity, PoseStack poseStack, float partialTick) {
        poseStack.scale(0.9375f, 0.9375f, 0.9375f);
    }
}
