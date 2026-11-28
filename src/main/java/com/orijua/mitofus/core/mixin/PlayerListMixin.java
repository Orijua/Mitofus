package com.orijua.mitofus.core.mixin;

import com.orijua.mitofus.feature.character.Characters;
import net.minecraft.network.Connection;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.players.PlayerList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerList.class)
abstract class PlayerListMixin {
    // The player is registered and can travel, but the inventory menu has not been sent to the client.
    @Inject(method = "placeNewPlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/server/level/ServerPlayer;initInventoryMenu()V"), cancellable = true)
    private void mitofus$recoverBeforeInventory(Connection connection, ServerPlayer player, CommonListenerCookie cookie,
                                                 CallbackInfo callback) {
        if (!Characters.recoverOnLogin(player)) {
            Characters.disconnectForRecovery(player);
            callback.cancel();
        }
    }

    @Inject(method = {"sendAllPlayerInfo", "sendActivePlayerEffects"}, at = @At("HEAD"), cancellable = true)
    private void mitofus$withholdUnsettledCharacter(ServerPlayer player, CallbackInfo callback) {
        if (Characters.crossing(player) || Characters.unsettled(player)) {
            callback.cancel();
        }
    }
}
