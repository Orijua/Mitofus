package com.orijua.mitofus.feature.vrhelmet;

import com.orijua.mitofus.feature.character.Characters;
import com.orijua.mitofus.feature.character.WorldSide;
import com.orijua.mitofus.feature.economy.TerminalService;
import com.orijua.mitofus.feature.world.MitofusWorld;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerSetSpawnEvent;

/**
 * The real world (overworld, Nether, End, any other dimension) and Mitofus are separate worlds: whatever tries to go
 * from one to the other is cancelled, except while the VR helmet connects/disconnects or the debug goto teleports.
 * Inside the same category nothing changes.
 */
public final class WorldSeparation {
    private static final ThreadLocal<Boolean> ALLOWED = ThreadLocal.withInitial(() -> false);

    private WorldSeparation() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(WorldSeparation::onTravel);
        gameBus.addListener(WorldSeparation::onSetSpawn);
    }

    /** Only the validated crossing and its return trip can bypass the world boundary. */
    public static Characters.Result cross(ServerPlayer player, ServerLevel target, Vec3 landing, float yaw, float pitch) {
        ServerLevel origin = player.serverLevel();
        Vec3 position = player.position();
        float originYaw = player.getYRot();
        float originPitch = player.getXRot();
        if (origin != target && !Characters.unsettled(player) && Characters.canCross(player, WorldSide.of(target))) {
            // Return any helmet from an unrelated pending connection before staging the outgoing character.
            VrHelmetService.cancel(player, true);
        }
        Characters.Result result = Characters.cross(player, target,
                () -> travel(player, target, landing, yaw, pitch),
                () -> travel(player, origin, position, originYaw, originPitch));
        if (!Characters.unsettled(player)) {
            if (result != Characters.Result.FAILED && origin != target && !(player instanceof FakePlayer)) {
                TerminalService.giveIfMissing(player);
            }
            Characters.syncInventory(player);
        }
        return result;
    }

    public static void travel(ServerPlayer player, ServerLevel target, Vec3 position, float yaw, float pitch) {
        crossing(() -> player.teleportTo(target, position.x, position.y, position.z, yaw, pitch));
    }

    /** Runs {@code teleport} with crossing between the two worlds allowed; always restored afterwards. */
    public static void crossing(Runnable teleport) {
        boolean before = ALLOWED.get();
        ALLOWED.set(true);
        try {
            teleport.run();
        } finally {
            ALLOWED.set(before);
        }
    }

    public static boolean crossingAllowed() {
        return ALLOWED.get();
    }

    private static void onTravel(EntityTravelToDimensionEvent event) {
        Entity entity = event.getEntity();
        if (entity.level().isClientSide()) {
            return;
        }
        if (VrHelmetRules.crossingBlocked(MitofusWorld.is(entity.level()), MitofusWorld.is(event.getDimension()), crossingAllowed())) {
            event.setCanceled(true);
            ServerPlayer toTell = entity instanceof ServerPlayer player ? player
                    : entity instanceof Projectile projectile && projectile.getOwner() instanceof ServerPlayer owner ? owner : null;
            if (toTell != null) {
                toTell.displayClientMessage(Component.translatable("message.mitofus.vrhelmet.crossing_blocked"), true);
            }
        }
    }

    /**
     * A bed (or anchor) in Mitofus must not set the respawn point of the real world: dying in Mitofus no longer sends you
     * to the real world (you reappear in Mitofus, see {@link MitofusDeathService}), but the real respawn must stay the
     * real one (it is also the reserve case when there is nowhere to reappear). Resets (no new position) carry the
     * overworld, so they pass.
     */
    private static void onSetSpawn(PlayerSetSpawnEvent event) {
        if (event.getNewSpawn() != null && MitofusWorld.is(event.getSpawnLevel())) {
            event.setCanceled(true);
            if (event.getEntity() instanceof ServerPlayer player) {
                player.displayClientMessage(Component.translatable("message.mitofus.vrhelmet.bed_ignored"), true);
            }
        }
    }
}
