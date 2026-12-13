package com.orijua.mitofus.feature.board;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Optional;

/**
 * The world's commission board: where it stands, saved with the overworld. Board commissions (a quest's {@code board} field)
 * are dealt with at the board while it {@link #standing stands}; with no board, because none fitted on an old square or it
 * was broken, they go back to their giver, the village chief, active ones included. Placing a board where the world has
 * none makes it the world's board, so a missing one can be put back. Clients get the state on login and on every change.
 * <p>
 * Also remembers whether Covadonga's board and signs were already put up (see world.CovadongaFixtures), so that runs once.
 */
public final class CommissionBoards extends SavedData {
    private static final String NAME = Mitofus.MODID + "_commission_board";
    private static final String BOARD = "board";
    private static final String SETTLED = "settled";

    private GlobalPos board;
    private boolean settled;

    public static void register(IEventBus gameBus) {
        gameBus.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                PacketDistributor.sendToPlayer(player, new BoardStatePayload(standing(player.server)));
            }
        });
    }

    static CommissionBoards get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(CommissionBoards::new, CommissionBoards::load), NAME);
    }

    static CommissionBoards load(CompoundTag tag, HolderLookup.Provider registries) {
        CommissionBoards data = new CommissionBoards();
        data.settled = tag.getBoolean(SETTLED);
        if (tag.contains(BOARD)) {
            data.board = GlobalPos.CODEC.parse(NbtOps.INSTANCE, tag.get(BOARD)).result().orElse(null);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean(SETTLED, settled);
        if (board != null) {
            GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, board).result().ifPresent(saved -> tag.put(BOARD, saved));
        }
        return tag;
    }

    /** Whether the world's board stands: on the client, what the server last said. */
    public static boolean standing(Level level) {
        if (level.isClientSide) {
            return ClientBoardState.standing();
        }
        MinecraftServer server = level.getServer();
        return server != null && standing(server);
    }

    /** A recorded board whose block is still there (a board in an unloaded chunk is taken as standing). */
    public static boolean standing(MinecraftServer server) {
        return board(server).isPresent();
    }

    /** Where the world's board stands, if it does. */
    public static Optional<GlobalPos> board(MinecraftServer server) {
        GlobalPos at = get(server).board;
        if (at == null) {
            return Optional.empty();
        }
        ServerLevel level = server.getLevel(at.dimension());
        if (level == null) {
            return Optional.empty();
        }
        return !level.isLoaded(at.pos()) || level.getBlockState(at.pos()).is(ModBlocks.COMMISSION_BOARD.get())
                ? Optional.of(at) : Optional.empty();
    }

    /** Makes the board at {@code pos} the world's board and tells every player. */
    public static void record(ServerLevel level, BlockPos pos) {
        CommissionBoards data = get(level.getServer());
        data.board = GlobalPos.of(level.dimension(), pos.immutable());
        data.setDirty();
        broadcast(level.getServer());
    }

    /** Forgets the world's board (for tests, and when it is broken). */
    public static void forget(MinecraftServer server) {
        CommissionBoards data = get(server);
        if (data.board != null) {
            data.board = null;
            data.setDirty();
        }
        broadcast(server);
    }

    /** A board block was placed: it becomes the world's board when the world has none standing. */
    static void placed(ServerLevel level, BlockPos pos) {
        if (!standing(level.getServer())) {
            record(level, pos);
        }
    }

    /** A board block was removed: if it was the world's board, the commissions go back to the chief. */
    static void removed(ServerLevel level, BlockPos pos) {
        GlobalPos at = get(level.getServer()).board;
        if (at != null && at.dimension() == level.dimension() && at.pos().equals(pos)) {
            forget(level.getServer());
        }
    }

    public static boolean settled(MinecraftServer server) {
        return get(server).settled;
    }

    public static void markSettled(MinecraftServer server) {
        CommissionBoards data = get(server);
        data.settled = true;
        data.setDirty();
    }

    /** For tests: as if the board and signs had never been put up. */
    public static void unsettle(MinecraftServer server) {
        CommissionBoards data = get(server);
        data.settled = false;
        data.setDirty();
    }

    private static void broadcast(MinecraftServer server) {
        PacketDistributor.sendToAllPlayers(new BoardStatePayload(standing(server)));
    }
}
