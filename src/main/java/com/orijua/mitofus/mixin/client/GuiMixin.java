package com.orijua.mitofus.mixin.client;

import com.orijua.mitofus.feature.equipment.client.RatingFrames;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** The hotbar and the offhand slot: the rating frame between the bar and the item. */
@Mixin(Gui.class)
abstract class GuiMixin {
    @Inject(method = "renderSlot", at = @At("HEAD"))
    private void mitofus$drawRatingFrame(GuiGraphics graphics, int x, int y, DeltaTracker delta, Player player, ItemStack stack,
                                         int seed, CallbackInfo callback) {
        RatingFrames.draw(graphics, x, y, stack);
    }
}
