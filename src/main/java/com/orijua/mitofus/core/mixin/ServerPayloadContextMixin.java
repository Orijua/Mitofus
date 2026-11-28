package com.orijua.mitofus.core.mixin;

import com.orijua.mitofus.feature.character.Characters;
import net.minecraft.network.protocol.common.ServerCommonPacketListener;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.neoforged.neoforge.network.handling.ServerPayloadContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;

/** A play payload may already be queued when recovery forces the connection to close. */
@Mixin(value = ServerPayloadContext.class, remap = false)
abstract class ServerPayloadContextMixin {
    @Shadow public abstract ServerCommonPacketListener listener();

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
        return () -> {
            if (!mitofus$canRun()) {
                throw new CancellationException("Character recovery is pending");
            }
            return task.get();
        };
    }

    @Inject(method = "enqueueWork(Ljava/util/function/Supplier;)Ljava/util/concurrent/CompletableFuture;",
            at = @At("HEAD"), cancellable = true)
    private <T> void mitofus$cancelBlockedResultOnServerThread(Supplier<T> task,
                                                              CallbackInfoReturnable<CompletableFuture<T>> callback) {
        if (listener().getMainThreadEventLoop().isSameThread() && !mitofus$canRun()) {
            callback.setReturnValue(CompletableFuture.failedFuture(new CancellationException("Character recovery is pending")));
        }
    }

    private boolean mitofus$canRun() {
        return !(listener() instanceof ServerGamePacketListenerImpl play) || !Characters.unsettled(play.player);
    }
}
