package com.orijua.mitofus.feature.world;

import com.orijua.mitofus.core.registry.ModEffects;
import com.orijua.mitofus.feature.progression.ProgressionService;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Refreshes the passive bonuses (and lifts a stun, which belongs to Mitofus) when the player changes dimension. Also tells
 * the game-test server which level plays Mitofus by default. The mod's items, blocks and NPCs work in every world
 * (Mitofus-docs#231).
 */
public final class MitofusOnlyEvents {
    private MitofusOnlyEvents() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(MitofusOnlyEvents::onServerStarting);
        gameBus.addListener(MitofusOnlyEvents::onServerStopped);
        gameBus.addListener(MitofusOnlyEvents::onChangedDimension);
    }

    /** The game-test server drops the datapack's dimensions: there the overworld plays Mitofus unless a test says otherwise. */
    private static void onServerStarting(ServerStartingEvent event) {
        if (event.getServer() instanceof GameTestServer server) {
            MitofusWorld.testDefault(server.overworld());
            MitofusWorld.restoreStandIn();
        }
    }

    private static void onServerStopped(ServerStoppedEvent event) {
        MitofusWorld.testDefault(null);
        MitofusWorld.standIn(null);
    }

    /** Leaving Mitofus lifts a stun; the bonuses are refreshed either way. */
    private static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            if (MitofusOnly.active(player)) {
                player.removeEffect(ModEffects.STUNNED);
            }
            ProgressionService.refreshEffects(player);
        }
    }
}
