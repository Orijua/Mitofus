package com.orijua.mitofus.feature.mob.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.orijua.mitofus.feature.mob.Cuelebre;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;

import java.util.HashSet;
import java.util.Set;

/**
 * The piece of the {@link Cuelebre}'s gold in the thief's free hand, for everyone who sees them and in first person. It is only
 * drawn: the hand keeps whatever it holds, and the piece sits over it.
 */
public final class CuelebrePiece extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    /** The thieves in sight, read from the bosses once a tick. */
    private static final Set<Integer> THIEVES = new HashSet<>();

    private CuelebrePiece(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    public static void addLayers(EntityRenderersEvent.AddLayers event) {
        for (PlayerSkin.Model skin : event.getSkins()) {
            if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                renderer.addLayer(new CuelebrePiece(renderer));
            }
        }
    }

    public static void tick(ClientTickEvent.Post event) {
        THIEVES.clear();
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        for (Entity entity : minecraft.level.entitiesForRendering()) {
            if (entity instanceof Cuelebre boss && boss.isPieceOut()) {
                minecraft.level.players().stream().filter(boss::isRobbedBy).forEach(player -> THIEVES.add(player.getId()));
            }
        }
    }

    private static ItemStack piece() {
        ItemStack piece = new ItemStack(Items.GOLD_INGOT);
        piece.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return piece;
    }

    /** In first person: drawn with the main hand, which shows even while a bow is drawn, on the other side of the screen. */
    public static void onRenderHand(RenderHandEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (event.getHand() != InteractionHand.MAIN_HAND || minecraft.player == null || !THIEVES.contains(minecraft.player.getId())) {
            return;
        }
        boolean left = minecraft.player.getMainArm() == HumanoidArm.RIGHT;
        double over = minecraft.player.getOffhandItem().isEmpty() ? 0.0 : 0.35;
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        pose.translate((left ? -1 : 1) * 0.56, -0.48 + over, -0.72);
        pose.scale(0.75f, 0.75f, 0.75f);
        minecraft.gameRenderer.itemInHandRenderer.renderItem(minecraft.player, piece(),
                left ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND, left, pose,
                event.getMultiBufferSource(), LightTexture.FULL_BRIGHT);
        pose.popPose();
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer player, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (!THIEVES.contains(player.getId())) {
            return;
        }
        HumanoidArm arm = player.getMainArm().getOpposite();
        boolean left = arm == HumanoidArm.LEFT;
        pose.pushPose();
        getParentModel().translateToHand(arm, pose);
        pose.mulPose(Axis.XP.rotationDegrees(-90.0f));
        pose.mulPose(Axis.YP.rotationDegrees(180.0f));
        pose.translate((left ? -1 : 1) / 16.0f, 0.125f, player.getOffhandItem().isEmpty() ? -0.625f : -0.85f);
        Minecraft.getInstance().gameRenderer.itemInHandRenderer.renderItem(player, piece(),
                left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, left, pose, buffer, LightTexture.FULL_BRIGHT);
        pose.popPose();
    }
}
