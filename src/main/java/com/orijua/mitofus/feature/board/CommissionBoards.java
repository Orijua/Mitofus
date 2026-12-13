package com.orijua.mitofus.feature.board;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.CovadongaBalance;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.world.CovadongaFixtures;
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
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.Optional;

/**
 * The world's commission board: where it stands, saved with the overworld, and its {@link BoardState}. Board commissions (a
 * quest's {@code board} field) are dealt with at the board while it stands. A board that is destroyed keeps its place on
 * record ({@link BoardState#GONE}): active commissions keep their progress and are turned in to the chief, but nobody offers
 * new ones until a board stands again. A world that never had a board (no room on an old square) leaves them all with the
 * chief ({@link BoardState#NONE}). Placing a board inside Covadonga where none stands makes it the world's board, so a missing
 * one can be put back; a board placed anywhere else is only a block. A board put back stays empty ({@link BoardState#WAITING})
 * while the chief brings the commissions he holds and posts them (feature.npc.ChiefPosting), or until
 * {@link CovadongaBalance.Posting#fallbackSeconds} pass, whichever comes first. Clients get the state on login and on every
 * change.
 * <p>
 * Also remembers whether Covadonga's board and signs were already put up (see world.CovadongaFixtures), so that runs once.
 */
public final class CommissionBoards extends SavedData {
    private static final String NAME = Mitofus.MODID + "_commission_board";
    private static final String BOARD = "board";
    private static final String SETTLED = "settled";
    private static final String WAITING_SINCE = "waiting_since";
    /** No commissions to wait for: the board shows them. */
    private static final long POSTED = -1;

    private GlobalPos board;
    private boolean settled;
    /** The game time the board was put back while the chief still has to post its commissions, or {@link #POSTED}. */
    private long waitingSince = POSTED;

    public static void register(IEventBus gameBus) {
        gameBus.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                PacketDistributor.sendToPlayer(player, new BoardStatePayload(state(player.server)));
            }
        });
        gameBus.addListener((ServerTickEvent.Post event) -> {
            if (event.getServer().getTickCount() % 20 == 0) {
                postIfOverdue(event.getServer());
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
        data.waitingSince = tag.contains(WAITING_SINCE) ? tag.getLong(WAITING_SINCE) : POSTED;
        if (tag.contains(BOARD)) {
            data.board = GlobalPos.CODEC.parse(NbtOps.INSTANCE, tag.get(BOARD)).result().orElse(null);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean(SETTLED, settled);
        if (waitingSince != POSTED) {
            tag.putLong(WAITING_SINCE, waitingSince);
        }
        if (board != null) {
            GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, board).result().ifPresent(saved -> tag.put(BOARD, saved));
        }
        return tag;
    }

    /** The world's board state: on the client, what the server last said. */
    public static BoardState state(Level level) {
        if (level.isClientSide) {
            return ClientBoardState.state();
        }
        MinecraftServer server = level.getServer();
        return server == null ? BoardState.NONE : state(server);
    }

    /**
     * {@link BoardState#STANDING} for a recorded board whose block is still there (a board in an unloaded chunk is taken as
     * standing), {@link BoardState#WAITING} for one that stands but still waits for the chief's commissions,
     * {@link BoardState#GONE} for a recorded board that was destroyed, {@link BoardState#NONE} with none recorded.
     */
    public static BoardState state(MinecraftServer server) {
        CommissionBoards data = get(server);
        if (data.board == null) {
            return BoardState.NONE;
        }
        if (board(server).isEmpty()) {
            return BoardState.GONE;
        }
        return data.waitingSince == POSTED ? BoardState.STANDING : BoardState.WAITING;
    }

    /** Whether the world's board stands. */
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

    /** Makes the board at {@code pos} the world's board, its commissions already posted, and tells every player. */
    public static void record(ServerLevel level, BlockPos pos) {
        CommissionBoards data = get(level.getServer());
        data.board = GlobalPos.of(level.dimension(), pos.immutable());
        data.waitingSince = POSTED;
        data.setDirty();
        broadcast(level.getServer());
    }

    /**
     * Makes the board at {@code pos} the world's board put back by hand: empty until the chief posts the commissions he holds
     * (there are board commissions in the data), or showing them at once if he holds none.
     */
    public static void adopt(ServerLevel level, BlockPos pos) {
        CommissionBoards data = get(level.getServer());
        data.board = GlobalPos.of(level.dimension(), pos.immutable());
        data.waitingSince = holdsCommissions(level) ? level.getServer().overworld().getGameTime() : POSTED;
        data.setDirty();
        broadcast(level.getServer());
    }

    /** The chief has posted the commissions on the waiting board (or the fallback did): the board offers them now. */
    public static void post(MinecraftServer server) {
        CommissionBoards data = get(server);
        if (data.waitingSince != POSTED) {
            data.waitingSince = POSTED;
            data.setDirty();
            broadcast(server);
        }
    }

    /** The fallback: a board still waiting after {@link CovadongaBalance.Posting#fallbackSeconds} gets its commissions anyway. */
    static void postIfOverdue(MinecraftServer server) {
        CommissionBoards data = get(server);
        if (data.waitingSince != POSTED && state(server) == BoardState.WAITING && server.overworld().getGameTime() - data.waitingSince
                >= CovadongaBalance.current().posting().fallbackTicks()) {
            post(server);
        }
    }

    /** Whether there are board commissions for the chief to hold while no board stands. */
    private static boolean holdsCommissions(Level level) {
        return Definitions.all(level, ModDatapackRegistries.QUEST).stream().anyMatch(entry -> entry.value().board());
    }

    /** Only a board inside Covadonga can be its board. */
    private static boolean inCovadonga(ServerLevel level, BlockPos pos) {
        return CovadongaFixtures.village(level, pos).isPresent();
    }

    /** Forgets the world's board, as if it never had one (for tests). */
    public static void forget(MinecraftServer server) {
        CommissionBoards data = get(server);
        if (data.board != null || data.waitingSince != POSTED) {
            data.board = null;
            data.waitingSince = POSTED;
            data.setDirty();
        }
        broadcast(server);
    }

    /** A board block was placed: inside Covadonga, it becomes the world's board when the world has none standing. */
    static void placed(ServerLevel level, BlockPos pos) {
        if (!standing(level.getServer()) && inCovadonga(level, pos)) {
            adopt(level, pos);
        }
    }

    /**
     * A board block was removed: if it was the world's board, its place stays on record and the board is {@link BoardState#GONE}
     * (the block is already gone or about to be, so players are told on the next tick).
     */
    static void removed(ServerLevel level, BlockPos pos) {
        GlobalPos at = get(level.getServer()).board;
        if (at != null && at.dimension() == level.dimension() && at.pos().equals(pos)) {
            MinecraftServer server = level.getServer();
            server.execute(() -> broadcast(server));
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
        PacketDistributor.sendToAllPlayers(new BoardStatePayload(state(server)));
    }
}
