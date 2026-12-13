package com.orijua.mitofus.feature.board;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.CovadongaBalance;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The world's commission boards, one per village (only Covadonga for now, see {@link BoardVillages}), saved with the
 * overworld. Each village's record holds where its board is, its {@link BoardState} and a generation that grows every time a
 * board becomes the village's board. The record is the truth: destroying the board writes {@link BoardState#GONE} at once.
 * The block itself is only looked at to settle a record that disagrees with the world (a board removed by a world edit), and
 * only in a chunk that is already loaded, or once, on purpose, when a new board needs that answer; no chunk is kept loaded.
 * <p>
 * Board commissions (a quest's {@code board} field) are dealt with at the board while it stands. Once it is gone, active ones
 * keep their progress and are turned in to the chief, but nobody offers new ones until a board stands again. A world that never
 * had a board (no room on an old square) leaves them with the chief ({@link BoardState#NONE}). A player can put a board back
 * only inside the village and only while it has none standing; otherwise the placement is refused and the item stays in the
 * hand. Players are served one at a time on the server thread, so two boards placed in the same tick give one village board. A
 * board put back stays empty ({@link BoardState#WAITING}) while the chief brings the commissions he holds and posts them
 * (feature.npc.ChiefPosting), or until {@link CovadongaBalance.Posting#fallbackSeconds} pass. Clients get Covadonga's state on
 * login and on every change.
 * <p>
 * Also remembers whether Covadonga's board and signs were already put up (see world.CovadongaFixtures), so that runs once.
 */
public final class CommissionBoards extends SavedData {
    private static final String NAME = Mitofus.MODID + "_commission_board";
    private static final String VILLAGES = "villages";
    private static final String POS = "pos";
    private static final String STATE = "state";
    private static final String GENERATION = "generation";
    private static final String SETTLED = "settled";
    private static final String WAITING_SINCE = "waiting_since";
    /** The single board of the first saves of this feature, read as Covadonga's. */
    private static final String OLD_BOARD = "board";
    /** No commissions to wait for: the board shows them. */
    private static final long POSTED = -1;

    /** One village's board. Its state is {@link BoardState#STANDING}, {@link BoardState#WAITING} or {@link BoardState#GONE}. */
    private static final class Entry {
        private GlobalPos pos;
        private BoardState state;
        private long waitingSince = POSTED;
        private int generation;

        private boolean up() {
            return state == BoardState.STANDING || state == BoardState.WAITING;
        }
    }

    private final Map<String, Entry> villages = new HashMap<>();
    private boolean settled;

    public static void register(IEventBus gameBus) {
        gameBus.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                PacketDistributor.sendToPlayer(player, new BoardStatePayload(state(player.server)));
            }
        });
        gameBus.addListener((ServerTickEvent.Post event) -> {
            if (event.getServer().getTickCount() % 20 == 0) {
                postIfOverdue(event.getServer());
                showNotices(event.getServer());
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
        CompoundTag villages = tag.getCompound(VILLAGES);
        for (String village : villages.getAllKeys()) {
            CompoundTag saved = villages.getCompound(village);
            Optional<GlobalPos> pos = saved.contains(POS)
                    ? GlobalPos.CODEC.parse(NbtOps.INSTANCE, saved.get(POS)).result() : Optional.empty();
            BoardState state = stateNamed(saved.getString(STATE));
            if (pos.isEmpty() || state == null) {
                continue;
            }
            Entry entry = new Entry();
            entry.pos = pos.get();
            entry.state = state;
            entry.waitingSince = saved.contains(WAITING_SINCE) ? saved.getLong(WAITING_SINCE) : POSTED;
            entry.generation = saved.getInt(GENERATION);
            data.villages.put(village, entry);
        }
        if (tag.contains(OLD_BOARD) && !data.villages.containsKey(BoardVillages.COVADONGA)) {
            GlobalPos.CODEC.parse(NbtOps.INSTANCE, tag.get(OLD_BOARD)).result().ifPresent(pos -> {
                Entry entry = new Entry();
                entry.pos = pos;
                entry.waitingSince = tag.contains(WAITING_SINCE) ? tag.getLong(WAITING_SINCE) : POSTED;
                entry.state = entry.waitingSince == POSTED ? BoardState.STANDING : BoardState.WAITING;
                entry.generation = 1;
                data.villages.put(BoardVillages.COVADONGA, entry);
            });
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putBoolean(SETTLED, settled);
        CompoundTag villages = new CompoundTag();
        this.villages.forEach((village, entry) -> {
            CompoundTag saved = new CompoundTag();
            GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, entry.pos).result().ifPresent(pos -> saved.put(POS, pos));
            saved.putString(STATE, entry.state.name().toLowerCase(Locale.ROOT));
            saved.putInt(GENERATION, entry.generation);
            if (entry.waitingSince != POSTED) {
                saved.putLong(WAITING_SINCE, entry.waitingSince);
            }
            villages.put(village, saved);
        });
        tag.put(VILLAGES, villages);
        return tag;
    }

    private static BoardState stateNamed(String name) {
        for (BoardState state : BoardState.values()) {
            if (state != BoardState.NONE && state.name().toLowerCase(Locale.ROOT).equals(name)) {
                return state;
            }
        }
        return null;
    }

    /** Covadonga's board state: on the client, what the server last said. */
    public static BoardState state(Level level) {
        if (level.isClientSide) {
            return ClientBoardState.state();
        }
        MinecraftServer server = level.getServer();
        return server == null ? BoardState.NONE : state(server);
    }

    /** Covadonga's board state on the server. */
    public static BoardState state(MinecraftServer server) {
        return state(server, BoardVillages.COVADONGA);
    }

    /**
     * {@code village}'s board state: {@link BoardState#NONE} with no board on record, else the record's state. A record that
     * says the board is up while its loaded chunk has no board is settled as {@link BoardState#GONE} first.
     */
    public static BoardState state(MinecraftServer server, String village) {
        Entry entry = get(server).villages.get(village);
        if (entry == null) {
            return BoardState.NONE;
        }
        if (entry.up()) {
            ServerLevel level = server.getLevel(entry.pos.dimension());
            if (level == null || level.isLoaded(entry.pos.pos()) && !isBoard(level, entry.pos.pos())) {
                gone(server, entry);
                server.execute(() -> broadcast(server));
            }
        }
        return entry.state;
    }

    /** Whether Covadonga's board stands (waiting for its commissions or showing them). */
    public static boolean standing(MinecraftServer server) {
        return board(server).isPresent();
    }

    /** Where Covadonga's board stands, if it does. */
    public static Optional<GlobalPos> board(MinecraftServer server) {
        BoardState state = state(server);
        return state == BoardState.STANDING || state == BoardState.WAITING
                ? Optional.of(get(server).villages.get(BoardVillages.COVADONGA).pos) : Optional.empty();
    }

    /** Covadonga's board generation: it grows every time a board becomes its board (0 before the first). */
    public static int generation(MinecraftServer server) {
        Entry entry = get(server).villages.get(BoardVillages.COVADONGA);
        return entry == null ? 0 : entry.generation;
    }

    /** Makes the board at {@code pos} Covadonga's board, its commissions already posted (the board put up with the village). */
    public static void record(ServerLevel level, BlockPos pos) {
        take(level, BoardVillages.COVADONGA, pos, BoardState.STANDING);
    }

    /**
     * Makes the board at {@code pos} Covadonga's board put back by hand: empty until the chief posts the commissions he holds
     * (there are board commissions in the data), or showing them at once if he holds none.
     */
    public static void adopt(ServerLevel level, BlockPos pos) {
        adopt(level, BoardVillages.COVADONGA, pos);
    }

    private static void adopt(ServerLevel level, String village, BlockPos pos) {
        take(level, village, pos, holdsCommissions(level) ? BoardState.WAITING : BoardState.STANDING);
    }

    private static void take(ServerLevel level, String village, BlockPos pos, BoardState state) {
        CommissionBoards data = get(level.getServer());
        Entry entry = data.villages.computeIfAbsent(village, key -> new Entry());
        entry.pos = GlobalPos.of(level.dimension(), pos.immutable());
        entry.state = state;
        entry.waitingSince = state == BoardState.WAITING ? level.getServer().overworld().getGameTime() : POSTED;
        entry.generation++;
        data.setDirty();
        broadcast(level.getServer());
    }

    /** The chief has posted the commissions on Covadonga's waiting board (or the fallback did): the board offers them now. */
    public static void post(MinecraftServer server) {
        CommissionBoards data = get(server);
        Entry entry = data.villages.get(BoardVillages.COVADONGA);
        if (entry != null && entry.state == BoardState.WAITING) {
            entry.state = BoardState.STANDING;
            entry.waitingSince = POSTED;
            data.setDirty();
            broadcast(server);
            showNotices(server);
        }
    }

    /** The fallback: a board still waiting after {@link CovadongaBalance.Posting#fallbackSeconds} gets its commissions anyway. */
    static void postIfOverdue(MinecraftServer server) {
        Entry entry = get(server).villages.get(BoardVillages.COVADONGA);
        if (entry != null && entry.state == BoardState.WAITING && state(server) == BoardState.WAITING
                && server.overworld().getGameTime() - entry.waitingSince >= CovadongaBalance.current().posting().fallbackTicks()) {
            post(server);
        }
    }

    /** Whether there are board commissions for the chief to hold while no board stands. */
    private static boolean holdsCommissions(Level level) {
        return commissions(level) > 0;
    }

    /** How many board commissions there are in the data. */
    private static long commissions(Level level) {
        return Definitions.all(level, ModDatapackRegistries.QUEST).stream().filter(entry -> entry.value().board()).count();
    }

    /**
     * Covadonga's board shows the commissions posted on it: none while it waits for the chief, else one notice per commission,
     * three at most. Checked once a second while its chunk is loaded, so a data reload or a board put up block by block shows
     * the right notices too; the same for every player.
     */
    static void showNotices(MinecraftServer server) {
        Entry entry = get(server).villages.get(BoardVillages.COVADONGA);
        if (entry == null || !entry.up()) {
            return;
        }
        ServerLevel level = server.getLevel(entry.pos.dimension());
        if (level == null || !level.isLoaded(entry.pos.pos())) {
            return;
        }
        int notices = entry.state == BoardState.STANDING ? (int) Math.min(CommissionBoardBlock.NOTICES.getPossibleValues().size() - 1,
                commissions(level)) : 0;
        CommissionBoardBlock.showNotices(level, entry.pos.pos(), notices);
    }

    /** Forgets every board, as if the world never had one (for tests). */
    public static void forget(MinecraftServer server) {
        CommissionBoards data = get(server);
        if (!data.villages.isEmpty()) {
            data.villages.clear();
            data.setDirty();
        }
        broadcast(server);
    }

    /**
     * Why a player may not put a board at {@code pos}, or empty if they may: outside every village, or the village's board
     * still stands elsewhere. A record that says the old board stands is checked against the world first, reading its chunk
     * once if it is not loaded, so a board lost without the record knowing does not block the new one.
     */
    public static Optional<Component> refusal(ServerLevel level, BlockPos pos) {
        Optional<String> village = BoardVillages.at(level, pos);
        if (village.isEmpty()) {
            return Optional.of(Component.translatable("message.mitofus.board.outside"));
        }
        Entry entry = get(level.getServer()).villages.get(village.get());
        if (entry == null || !entry.up() || entry.pos.dimension() == level.dimension() && entry.pos.pos().equals(pos)) {
            return Optional.empty();
        }
        ServerLevel old = level.getServer().getLevel(entry.pos.dimension());
        // Reading the block loads an unloaded chunk for this one answer; nothing keeps it loaded afterwards.
        if (old == null || !isBoard(old, entry.pos.pos())) {
            gone(level.getServer(), entry);
            broadcast(level.getServer());
            return Optional.empty();
        }
        BlockPos at = entry.pos.pos();
        return Optional.of(Component.translatable("message.mitofus.board.already", at.getX(), at.getY(), at.getZ()));
    }

    /**
     * A board block was set: inside a village with no board up, it becomes that village's board. Placement by a player was
     * already checked by {@link #refusal}; a board set by other means where it may not be stays a plain block.
     */
    static void placed(ServerLevel level, BlockPos pos) {
        Optional<String> village = BoardVillages.at(level, pos);
        if (village.isEmpty()) {
            return;
        }
        // Settles a record the loaded world disagrees with before asking whether a board is up.
        state(level.getServer(), village.get());
        Entry entry = get(level.getServer()).villages.get(village.get());
        if (entry != null && entry.up() && !(entry.pos.dimension() == level.dimension() && entry.pos.pos().equals(pos))) {
            return;
        }
        adopt(level, village.get(), pos);
    }

    /** What a player who just put the board at {@code pos} is told on the action bar, if it became the village's board. */
    static Optional<Component> placedMessage(ServerLevel level, BlockPos pos) {
        for (Entry entry : get(level.getServer()).villages.values()) {
            if (entry.up() && entry.pos.dimension() == level.dimension() && entry.pos.pos().equals(pos)) {
                return Optional.of(Component.translatable(entry.state == BoardState.WAITING
                        ? "message.mitofus.board.waiting" : "message.mitofus.board.ready"));
            }
        }
        return Optional.empty();
    }

    /** A board block was removed: if it was a village's board, the record says so now ({@link BoardState#GONE}). */
    static void removed(ServerLevel level, BlockPos pos) {
        MinecraftServer server = level.getServer();
        for (Entry entry : get(server).villages.values()) {
            if (entry.up() && entry.pos.dimension() == level.dimension() && entry.pos.pos().equals(pos)) {
                gone(server, entry);
                // The block is about to go: players are told on the next tick.
                server.execute(() -> broadcast(server));
            }
        }
    }

    private static void gone(MinecraftServer server, Entry entry) {
        entry.state = BoardState.GONE;
        entry.waitingSince = POSTED;
        get(server).setDirty();
    }

    private static boolean isBoard(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).is(ModBlocks.COMMISSION_BOARD.get());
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
