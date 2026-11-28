package com.orijua.mitofus.core.mixin;

import com.orijua.mitofus.feature.character.Characters;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerMixin {
    @Shadow public ServerPlayer player;

    @Inject(method = "shouldHandleMessage", at = @At("HEAD"), cancellable = true)
    private void mitofus$blockGameplayUntilRecovery(Packet<?> packet, CallbackInfoReturnable<Boolean> callback) {
        if (player.server.isSameThread() && Characters.unsettled(player)) {
            callback.setReturnValue(false);
        }
    }
}
