package com.orijua.mitofus.feature.weapon.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.equipment.SignatureDefinition;
import com.orijua.mitofus.feature.equipment.client.RatingGlints;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ShieldModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * Draws the named shields with the vanilla shield model and their own 64x64 texture (textures/entity/shield/<id>.png,
 * vanilla shield layout), or textures/entity/shield/<id>_worn.png once the item is worn ({@link SignatureDefinition#isWorn}).
 * Cutout, so the round and heart-shaped plates are see-through outside their outline.
 */
public class ShieldItemRenderer extends BlockEntityWithoutLevelRenderer {
    private ShieldModel model;

    public ShieldItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poseStack, MultiBufferSource buffer,
                             int packedLight, int packedOverlay) {
        if (model == null) {
            model = new ShieldModel(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.SHIELD));
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        String worn = SignatureDefinition.isWorn(stack) ? "_worn" : "";
        ResourceLocation texture = Mitofus.id("textures/entity/shield/" + id.getPath() + worn + ".png");
        poseStack.pushPose();
        poseStack.scale(1.0f, -1.0f, -1.0f);
        RatingGlints.plate(texture);
        VertexConsumer consumer = ItemRenderer.getFoilBufferDirect(buffer, RenderType.entityCutoutNoCull(texture), true, stack.hasFoil());
        model.handle().render(poseStack, consumer, packedLight, packedOverlay);
        model.plate().render(poseStack, consumer, packedLight, packedOverlay);
        poseStack.popPose();
    }
}
