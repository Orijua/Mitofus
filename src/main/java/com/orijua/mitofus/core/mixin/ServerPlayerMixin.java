package com.orijua.mitofus.core.mixin;

import com.orijua.mitofus.feature.character.Characters;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class ServerPlayerMixin {
    @Inject(method = {"initInventoryMenu", "tick", "doTick"}, at = @At("HEAD"), cancellable = true)
    private void mitofus$withholdUnsettledCharacter(CallbackInfo callback) {
        if (Characters.unsettled((ServerPlayer) (Object) this)) {
            callback.cancel();
        }
    }
}
