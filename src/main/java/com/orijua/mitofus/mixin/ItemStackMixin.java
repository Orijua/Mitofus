package com.orijua.mitofus.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.orijua.mitofus.feature.progression.BlacksmithPerks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Consumer;

/**
 * The one place every item loses durability (hits, blocks, shots, armor, skills). NeoForge has an event for armor only, so the
 * blacksmith's slower wear is applied here, once, to what Unbreaking has left; breaking and everything else stay vanilla.
 */
@Mixin(ItemStack.class)
abstract class ItemStackMixin {
    @ModifyExpressionValue(
            method = "hurtAndBreak(ILnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/enchantment/EnchantmentHelper;processDurabilityChange(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;I)I"))
    private int mitofus$slowerWear(int wear, int amount, ServerLevel level, @Nullable LivingEntity user, Consumer<Item> onBreak) {
        return BlacksmithPerks.wear((ItemStack) (Object) this, user, wear);
    }
}
