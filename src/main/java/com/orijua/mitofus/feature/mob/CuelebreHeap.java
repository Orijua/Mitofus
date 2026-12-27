package com.orijua.mitofus.feature.mob;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.Comparator;
import java.util.Optional;

/** Using any block of the {@link Cuelebre}'s heap robs it, whatever is in the hand; nothing is placed or used there. */
public final class CuelebreHeap {
    /** The head may be this far from the heap that was clicked, at the longest neck the data allows. */
    private static final double SEARCH = 40.0;

    private CuelebreHeap() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(CuelebreHeap::onUseBlock);
    }

    /** The Cuélebre whose heap is at {@code at}, the nearest if two were put together. */
    public static Optional<Cuelebre> at(Player player, Vec3 at) {
        return player.level().getEntitiesOfClass(Cuelebre.class, new AABB(at, at).inflate(SEARCH), boss -> boss.isAlive() && boss.isOnHeap(at))
                .stream().min(Comparator.comparingDouble(boss -> boss.heap().distanceToSqr(at)));
    }

    /** In Creative the heap is only blocks, so the arena can be changed by hand. */
    private static void onUseBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (player.isCreative() || player.isSpectator()) {
            return;
        }
        at(player, event.getHitVec().getLocation()).ifPresent(boss -> {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            if (event.getHand() == InteractionHand.MAIN_HAND && !event.getLevel().isClientSide()) {
                boss.robAndTell(player);
            }
        });
    }
}
