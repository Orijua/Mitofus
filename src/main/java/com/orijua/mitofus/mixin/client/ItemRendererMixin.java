package com.orijua.mitofus.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.orijua.mitofus.feature.equipment.client.RatingGlints;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Items in windows and hands, custom renderers (shields) included: the rating effect instead of the enchantment glint. */
@Mixin(ItemRenderer.class)
abstract class ItemRendererMixin {
    @WrapMethod(method = "render")
    private void mitofus$rememberRatedItem(ItemStack stack, ItemDisplayContext context, boolean leftHand, PoseStack poseStack,
                                           MultiBufferSource buffers, int light, int overlay, BakedModel model, Operation<Void> original) {
        RatingGlints.Drawing previous = RatingGlints.begin(stack, context, buffers);
        try {
            original.call(stack, context, leftHand, poseStack, buffers, light, overlay, model);
        } finally {
            RatingGlints.end(previous);
        }
    }

    @Inject(method = {"getFoilBuffer", "getFoilBufferDirect"}, at = @At("HEAD"), cancellable = true)
    private static void mitofus$replaceEnchantmentGlint(MultiBufferSource buffers, RenderType type, boolean isItem, boolean foil,
                                                        CallbackInfoReturnable<VertexConsumer> callback) {
        VertexConsumer rated = RatingGlints.foilBuffer(buffers, type);
        if (rated != null) {
            callback.setReturnValue(rated);
        }
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/ItemRenderer;renderModelLists(Lnet/minecraft/client/resources/model/BakedModel;Lnet/minecraft/world/item/ItemStack;IILcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;)V"))
    private void mitofus$drawRatedModel(ItemRenderer renderer, BakedModel model, ItemStack stack, int light, int overlay, PoseStack poseStack,
                                        VertexConsumer piece, Operation<Void> original) {
        original.call(renderer, model, stack, light, overlay, poseStack, RatingGlints.baked(model, poseStack, piece));
    }

    @WrapOperation(method = "render", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/BlockEntityWithoutLevelRenderer;renderByItem(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemDisplayContext;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;II)V"))
    private void mitofus$drawRatedCustomModel(BlockEntityWithoutLevelRenderer renderer, ItemStack stack, ItemDisplayContext context, PoseStack poseStack,
                                              MultiBufferSource buffers, int light, int overlay, Operation<Void> original) {
        RatingGlints.custom(poseStack, () -> original.call(renderer, stack, context, poseStack, buffers, light, overlay));
    }
}
