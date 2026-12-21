package com.orijua.mitofus.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexMultiConsumer;
import com.orijua.mitofus.feature.equipment.client.RatingGlints;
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

/** Items in windows and hands, custom renderers (shields) included: the rating glint instead of the enchantment glint. */
@Mixin(ItemRenderer.class)
abstract class ItemRendererMixin {
    @WrapMethod(method = "render")
    private void mitofus$rememberRatingGlint(ItemStack stack, ItemDisplayContext context, boolean leftHand, PoseStack poseStack,
                                             MultiBufferSource buffers, int light, int overlay, BakedModel model, Operation<Void> original) {
        RenderType previous = RatingGlints.begin(stack, context);
        try {
            original.call(stack, context, leftHand, poseStack, buffers, light, overlay, model);
        } finally {
            RatingGlints.end(previous);
        }
    }

    @Inject(method = {"getFoilBuffer", "getFoilBufferDirect"}, at = @At("HEAD"), cancellable = true)
    private static void mitofus$useRatingGlint(MultiBufferSource buffers, RenderType type, boolean isItem, boolean foil,
                                               CallbackInfoReturnable<VertexConsumer> callback) {
        RenderType glint = RatingGlints.current();
        if (glint != null) {
            callback.setReturnValue(VertexMultiConsumer.create(buffers.getBuffer(glint), buffers.getBuffer(type)));
        }
    }
}
