package com.orijua.mitofus.feature.vrhelmet;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.portal.CovadongaArch;
import com.orijua.mitofus.feature.world.MitofusWorld;
import com.orijua.mitofus.feature.world.WorldSites;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerRespawnPositionEvent;

import java.util.Optional;

/**
 * Death in Mitofus is vanilla: items and experience drop, nothing is kept aside and nothing extra is lost. The only thing
 * the mod decides is where the player appears afterwards: in Mitofus, on the plaza of Covadonga, the default village
 * (the body stays in the vrhelmet; the way back to the real world is the portal). If there is no Mitofus or no landing
 * the vanilla respawn applies.
 */
public final class MitofusRespawn {
    private MitofusRespawn() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(MitofusRespawn::onRespawnPosition);
    }

    private static void onRespawnPosition(PlayerRespawnPositionEvent event) {
        if (event.isFromEndFight() || !(event.getEntity() instanceof ServerPlayer dead)) {
            return;
        }
        transition(dead).ifPresent(event::setDimensionTransition);
    }

    /** Where a player who just died appears: Mitofus' landing if they died in Mitofus; empty (vanilla respawn) otherwise. */
    public static Optional<DimensionTransition> transition(ServerPlayer dead) {
        if (!MitofusWorld.is(dead.level())) {
            return Optional.empty();
        }
        Optional<ServerLevel> mitofus = MitofusWorld.of(dead.server);
        if (mitofus.isEmpty()) {
            Mitofus.LOGGER.warn("{} died in Mitofus but there is no Mitofus level: vanilla respawn", dead.getGameProfile().getName());
            return Optional.empty();
        }
        Optional<BlockPos> landing = WorldSites.landingFor(mitofus.get().getSeed());
        if (landing.isEmpty()) {
            Mitofus.LOGGER.warn("{} died in Mitofus and there is nowhere to reappear: vanilla respawn", dead.getGameProfile().getName());
            return Optional.empty();
        }
        // Whoever reappears in the village finds the way home standing.
        CovadongaArch.ensure(mitofus.get());
        BlockPos free = VrHelmetService.freeSpot(mitofus.get(), landing.get(), "respawn", dead);
        Vec3 center = new Vec3(free.getX() + 0.5, free.getY(), free.getZ() + 0.5);
        return Optional.of(new DimensionTransition(mitofus.get(), center, Vec3.ZERO, dead.getYRot(), 0.0f, DimensionTransition.DO_NOTHING));
    }
}
