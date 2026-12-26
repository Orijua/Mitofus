package com.orijua.mitofus.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.orijua.mitofus.feature.equipment.client.RatingGlints;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Worn armor: the rating glint instead of the enchantment glint, piece by piece. */
@Mixin(HumanoidArmorLayer.class)
abstract class HumanoidArmorLayerMixin {
    /** The rating glint of the piece being drawn; set for every piece right before vanilla asks for its glint. */
    @Unique
    @Nullable
    private RenderType mitofus$ratingGlint;

    @WrapOperation(method = "renderArmorPiece*", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/ItemStack;hasFoil()Z"))
    private boolean mitofus$hasGlint(ItemStack stack, Operation<Boolean> original) {
        mitofus$ratingGlint = RatingGlints.armor(stack);
        return mitofus$ratingGlint != null || original.call(stack);
    }

    @ModifyExpressionValue(method = "renderGlint*", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/RenderType;armorEntityGlint()Lnet/minecraft/client/renderer/RenderType;"))
    private RenderType mitofus$useRatingGlint(RenderType vanilla) {
        return mitofus$ratingGlint != null ? mitofus$ratingGlint : vanilla;
    }
}
