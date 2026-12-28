package com.orijua.mitofus.feature.vrhelmet;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.portal.CovadongaArch;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import com.orijua.mitofus.feature.world.MitofusWorld;
import com.orijua.mitofus.feature.world.WorldSites;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * Entering and leaving Mitofus. The player keeps their inventory and everything else: a trip is a teleport to a free
 * spot near the wanted one ({@link SafeSpot}). Into Mitofus they appear where they last left it or, the first time, on
 * Covadonga's plaza; out of it they appear where they came from (the overworld, or the Nether or the End for the attuned
 * helmet). A portal ({@code feature.portal}) always leads to Covadonga's arch. The portals, the helmet ({@link HelmetItem})
 * and the debug goto are the only ways across ({@link WorldSeparation}). Dying in Mitofus is vanilla, see {@link MitofusRespawn}.
 */
public final class VrHelmetService {
    /** What only the traveller hears once a crossing has really happened, into Mitofus or out of it. */
    public static final ResourceLocation ENTERED_CUE = Mitofus.id("helmet/entered");
    public static final ResourceLocation LEFT_CUE = Mitofus.id("helmet/left");

    /** Why a player was taken out of Mitofus. */
    public enum Reason { MANUAL, PORTAL, DEBUG }

    /** What using the helmet did. */
    public enum Result { ENTERED, LEFT, NOT_OVERWORLD, NO_MITOFUS, NOWHERE }

    private VrHelmetService() {
    }

    public static VrHelmetState state(ServerPlayer player) {
        return player.getData(ModAttachments.VR_HELMET.get());
    }

    /**
     * Using the helmet: out of Mitofus if the player is in it, otherwise into it. The basic helmet connects from the
     * overworld only; an {@code attuned} one from any dimension of the real world ({@link VrHelmetRules#connectsFrom}).
     */
    public static Result use(ServerPlayer player, boolean attuned) {
        Result result;
        if (MitofusWorld.is(player.level())) {
            result = disconnect(player, Reason.MANUAL) ? Result.LEFT : Result.NOWHERE;
        } else if (!VrHelmetRules.connectsFrom(player.level().dimension() == Level.OVERWORLD, attuned)) {
            // The Nether and the End are the real world too, but the basic helmet's way in starts from the overworld.
            result = Result.NOT_OVERWORLD;
        } else if (MitofusWorld.of(player.server).isEmpty()) {
            result = Result.NO_MITOFUS;
        } else {
            result = connect(player) ? Result.ENTERED : Result.NOWHERE;
        }
        report(player, result);
        return result;
    }

    /** The message of what using the helmet did (the trips themselves report success). */
    public static void report(ServerPlayer player, Result result) {
        switch (result) {
            case NOT_OVERWORLD -> player.displayClientMessage(Component.translatable("message.mitofus.vrhelmet.only_overworld"), true);
            case NO_MITOFUS -> player.displayClientMessage(Component.translatable("message.mitofus.vrhelmet.no_mitofus"), true);
            case NOWHERE -> player.displayClientMessage(Component.translatable("message.mitofus.vrhelmet.nowhere"), true);
            case ENTERED, LEFT -> {
            }
        }
    }

    /** Where the player would appear in Mitofus now. */
    public static Optional<VrHelmetRules.Spawn> spawnFor(ServerPlayer player, ServerLevel mitofus) {
        return VrHelmetRules.spawn(state(player).lastSave(), WorldSites.landingFor(mitofus.getSeed()));
    }

    /** The player appears in Mitofus. Returns false if there is nowhere to appear or the trip did not happen (nothing changes then). */
    public static boolean connect(ServerPlayer player) {
        Optional<ServerLevel> mitofus = MitofusWorld.of(player.server);
        if (mitofus.isEmpty()) {
            return false;
        }
        Optional<VrHelmetRules.Spawn> spawn = spawnFor(player, mitofus.get());
        if (spawn.isEmpty()) {
            return false;
        }
        boolean first = spawn.get().source() == VrHelmetRules.Source.COVADONGA;
        if (first) {
            CovadongaArch.ensure(mitofus.get());
        }
        return enter(player, mitofus.get(), spawn.get().pos(), player.getYRot(), first);
    }

    /**
     * Through a portal: always to Covadonga's arch, looking at the square (or to the square itself if the arch has no room).
     * Returns false if there is nowhere to appear or the trip did not happen.
     */
    public static boolean connectByPortal(ServerPlayer player) {
        ServerLevel mitofus = MitofusWorld.of(player.server).orElse(null);
        if (mitofus == null) {
            return false;
        }
        boolean first = state(player).lastSave().isEmpty();
        Optional<CovadongaArch.Place> arch = CovadongaArch.ensure(mitofus);
        if (arch.isPresent()) {
            return enter(player, mitofus, arch.get().arrival(), arch.get().front().toYRot(), first);
        }
        return WorldSites.landingFor(mitofus.getSeed()).filter(landing -> enter(player, mitofus, landing, player.getYRot(), first)).isPresent();
    }

    /** The trip into Mitofus, to the free spot nearest {@code at}; {@code first} names the place. */
    private static boolean enter(ServerPlayer player, ServerLevel mitofus, BlockPos at, float yaw, boolean first) {
        GlobalPos exit = GlobalPos.of(player.level().dimension(), player.blockPosition());
        Mitofus.LOGGER.info("{} enters Mitofus at {}", player.getGameProfile().getName(), at);
        BlockPos free = freeSpot(mitofus, at, "connection", player);
        VrHelmetState before = state(player);
        // Saved before the trip (the arrival events may need it) and put back if another mod cancels the trip.
        player.setData(ModAttachments.VR_HELMET.get(), before.entered(exit));
        WorldSeparation.travel(player, mitofus, Vec3.atBottomCenterOf(free), yaw, 0.0f);
        if (player.level() != mitofus) {
            player.setData(ModAttachments.VR_HELMET.get(), before);
            return false;
        }
        player.resetFallDistance();
        player.displayClientMessage(Component.translatable("message.mitofus.vrhelmet.connected"), true);
        if (first) {
            showArrivalTitle(player);
        }
        VfxEvents.toSelf(player, ENTERED_CUE);
        return true;
    }

    /** The first arrival names the place: "Covadonga", with Iberia as the subtitle; long enough to outlast the loading screen. */
    private static void showArrivalTitle(ServerPlayer player) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 120, 20));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.translatable("message.mitofus.vrhelmet.arrival_subtitle")));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.translatable("site.mitofus.covadonga")));
    }

    /**
     * Takes the player out of Mitofus and back to where they came in (or, without a known spot, to their respawn point).
     * Where they were becomes where the next trip in starts. Returns false if they were not in Mitofus.
     */
    public static boolean disconnect(ServerPlayer player, Reason reason) {
        if (!MitofusWorld.is(player.level())) {
            return false;
        }
        VrHelmetState before = state(player);
        player.setData(ModAttachments.VR_HELMET.get(), before.left(player.blockPosition()));
        Mitofus.LOGGER.info("{} disconnects from Mitofus ({})", player.getGameProfile().getName(), reason);

        Destination destination = destination(player.server, before.exit(), player.getRespawnDimension(), player.getRespawnPosition());
        ServerLevel target = destination.level();
        BlockPos free = freeSpot(target, destination.pos(), "disconnection", player);
        WorldSeparation.travel(player, target, Vec3.atBottomCenterOf(free), player.getYRot(), 0.0f);
        if (player.level() != target) {
            player.setData(ModAttachments.VR_HELMET.get(), before);
            return false;
        }
        player.resetFallDistance();
        player.displayClientMessage(Component.translatable("message.mitofus.vrhelmet.disconnected"), true);
        VfxEvents.toSelf(player, LEFT_CUE);
        return true;
    }

    /** Where a disconnection leads: a level and the spot wanted in it (before looking for a free one nearby). */
    public record Destination(ServerLevel level, BlockPos pos) {
    }

    /**
     * Where a player leaving Mitofus goes. Back to where they came in if that spot is known and its dimension exists;
     * otherwise to their respawn point, or the world's spawn. A respawn point in Mitofus (a bed slept in there) is
     * never used: that would be a trip from Mitofus to Mitofus, so the overworld's spawn is used instead.
     */
    public static Destination destination(MinecraftServer server, Optional<GlobalPos> exit,
                                          ResourceKey<Level> respawnDimension, @Nullable BlockPos respawnPosition) {
        ServerLevel exitLevel = exit.map(GlobalPos::dimension).map(server::getLevel).orElse(null);
        if (exit.isPresent() && exitLevel != null) {
            return new Destination(exitLevel, exit.get().pos());
        }
        ServerLevel level = Optional.ofNullable(server.getLevel(respawnDimension)).orElse(server.overworld());
        if (MitofusWorld.is(level)) {
            level = server.overworld();
        }
        BlockPos pos = respawnPosition != null && level.dimension() == respawnDimension ? respawnPosition : level.getSharedSpawnPos();
        return new Destination(level, pos);
    }

    /** The nearest free spot to {@code wanted} (see {@link SafeSpot}); if there is none, {@code wanted} itself. */
    public static BlockPos freeSpot(ServerLevel level, BlockPos wanted, String what, ServerPlayer player) {
        Optional<BlockPos> found = SafeSpot.find(new LevelProbe(level), wanted);
        if (found.isEmpty()) {
            Mitofus.LOGGER.warn("No free spot near {} in {} for the {} of {}: using it as it is", wanted,
                    level.dimension().location(), what, player.getGameProfile().getName());
            return wanted;
        }
        return found.get();
    }
}
