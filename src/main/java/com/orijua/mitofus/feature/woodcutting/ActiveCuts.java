package com.orijua.mitofus.feature.woodcutting;

import com.orijua.mitofus.Mitofus;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The cuts in progress on the server, one per player at most. A strike finds its block here and never by a position the client gives, so
 * it cannot reach another player's block or load a chunk. Only the server thread touches it.
 */
public final class ActiveCuts {
    public static final ResourceLocation WOODCUTTER = Mitofus.id("woodcutter");

    private static final Map<UUID, CuttingBlockEntity> CUTS = new HashMap<>();
    private static int lastRound;

    private ActiveCuts() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener((ServerStoppedEvent event) -> CUTS.clear());
        gameBus.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            CuttingBlockEntity block = CUTS.get(event.getEntity().getUUID());
            if (block != null) {
                block.leave();
            }
        });
    }

    static int nextRound() {
        return ++lastRound;
    }

    /** Notes that {@code player} starts cutting at {@code block}, unless they are at another one or the server has {@code most} already. */
    static boolean begin(ServerPlayer player, CuttingBlockEntity block, int most) {
        CuttingBlockEntity before = CUTS.get(player.getUUID());
        if (before != null) {
            before.checkCutter(); // left behind in a chunk that no longer ticks
        }
        return CUTS.size() < most && CUTS.putIfAbsent(player.getUUID(), block) == null;
    }

    static void end(ServerPlayer player, CuttingBlockEntity block) {
        CUTS.remove(player.getUUID(), block);
    }

    /** A strike arrived from {@code player}. */
    public static boolean strike(ServerPlayer player, CutStrikePayload payload) {
        CuttingBlockEntity block = CUTS.get(player.getUUID());
        return block != null && block.strike(player, payload.round(), payload.strike());
    }
}
