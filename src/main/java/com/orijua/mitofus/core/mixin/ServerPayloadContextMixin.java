package com.orijua.mitofus.core.mixin;

import com.orijua.mitofus.feature.character.Characters;
import net.minecraft.network.protocol.common.ServerCommonPacketListener;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.neoforged.neoforge.network.handling.ServerPayloadContext;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import java.util.function.Supplier;

/** A play payload may already be queued when recovery forces the connection to close. */
@Mixin(value = ServerPayloadContext.class, remap = false)
abstract class ServerPayloadContextMixin {
    @Shadow @Final private ServerCommonPacketListener listener;

    @ModifyVariable(method = "enqueueWork(Ljava/lang/Runnable;)Ljava/util/concurrent/CompletableFuture;",
            at = @At("HEAD"), argsOnly = true)
    private Runnable mitofus$guardQueuedAction(Runnable task) {
        return () -> {
            if (mitofus$canRun()) {
                task.run();
            }
        };
    }

    @ModifyVariable(method = "enqueueWork(Ljava/util/function/Supplier;)Ljava/util/concurrent/CompletableFuture;",
            at = @At("HEAD"), argsOnly = true)
    private <T> Supplier<T> mitofus$guardQueuedResult(Supplier<T> task) {
        return () -> mitofus$canRun() ? task.get() : null;
    }

    private boolean mitofus$canRun() {
        return !(listener instanceof ServerGamePacketListenerImpl play)
                || (play.isAcceptingMessages() && !Characters.unsettled(play.player));
    }
}
