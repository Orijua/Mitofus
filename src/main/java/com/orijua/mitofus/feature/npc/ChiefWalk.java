package com.orijua.mitofus.feature.npc;

import com.orijua.mitofus.core.config.CovadongaBalance;
import com.orijua.mitofus.feature.board.CommissionBoards;
import com.orijua.mitofus.feature.world.CovadongaFixtures;
import com.orijua.mitofus.feature.world.CovadongaFixtures.Stop;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The chief's optional welcome walk (#426). A player asks for it from his window ("Show me around"); being near him starts
 * nothing. He walks to the commission board and to a workplace of each of the five jobs, stops at each and tells the player
 * who asked one line, then goes home. He walks whether or not the player follows; he gives up and goes home if that player
 * logs out, dies, leaves the world or goes farther than {@link CovadongaBalance#walkLeashBlocks}, or the walk takes longer
 * than {@link CovadongaBalance#walkMaxSeconds}.
 * <p>
 * One walk at a time: while he is showing someone around, anyone else who asks hears that he is busy and nothing starts.
 * Anyone can ask again later, as often as they like; nothing is recorded per player. A walk is not saved: a chief whose
 * chunk unloads mid-walk is back home when it loads again ({@link VillageChiefNpc}).
 * <p>
 * He opens doors on his way. If he makes no progress toward a stop, he recovers step by step ({@link CovadongaBalance.Stuck}):
 * he recalculates his path, then heads for a reachable spot near the stop, then skips it, still saying that stop's line from
 * where he got to. Stuck so badly that skipping a stop leaves him where he was at the last skip, he gives the walk up and is
 * put back home. He never breaks or places a block to get through.
 */
public final class ChiefWalk {
    /** How close to a stop counts as there. */
    private static final double REACHED = 2.0;
    /** How far from a stop an alternative spot may be, and how many spots he tries. */
    private static final int ALTERNATIVE_RADIUS = 3;
    private static final int ALTERNATIVE_TRIES = 16;

    /** What became of a request: a walk started, the chief is busy with someone else, or there is no village to show. */
    public enum Answer { STARTED, BUSY, NOTHING }

    /** The player who asked; a player who logs out is a removed entity, which ends the walk. */
    private final ServerPlayer asker;
    private final List<Stop> stops;
    private final long startedAt;
    private int index;
    private int pauseLeft = -1;
    private int pathCooldown;
    private final Progress progress = new Progress();
    /** A reachable spot near the current stop, once he was stuck on the way to it. */
    private BlockPos alternative;
    /** Where he stood when he last skipped a stop. */
    private BlockPos lastSkip;
    /** The stops whose line he has said so far, reached or not. */
    private final List<String> named = new java.util.ArrayList<>();

    private ChiefWalk(ServerPlayer asker, List<Stop> stops, long startedAt) {
        this.asker = asker;
        this.stops = new java.util.ArrayList<>(stops);
        this.startedAt = startedAt;
    }

    public UUID asker() {
        return asker.getUUID();
    }

    /** The stop he is walking to or standing at. */
    public int index() {
        return index;
    }

    public List<Stop> stops() {
        return List.copyOf(stops);
    }

    /** The stops whose job line he has said so far, in order (a skipped stop is named from where he got to). */
    public List<String> named() {
        return List.copyOf(named);
    }

    /** "Show me around" from {@code player}: starts the walk if the chief is free and has a village to show. */
    public static Answer request(VillageChiefNpc chief, ServerPlayer player) {
        if (chief.walk() != null || chief.isPosting()) {
            say(chief, player, "busy");
            return Answer.BUSY;
        }
        List<Stop> route = route(chief);
        if (route.isEmpty()) {
            say(chief, player, "nothing");
            return Answer.NOTHING;
        }
        start(chief, player, route);
        return Answer.STARTED;
    }

    /** The walk through the chief's village: the board where it stands, then the five jobs (see CovadongaFixtures.route). */
    static List<Stop> route(VillageChiefNpc chief) {
        ServerLevel level = (ServerLevel) chief.level();
        Optional<BlockPos> board = CommissionBoards.board(level.getServer())
                .filter(at -> at.dimension() == level.dimension()).map(GlobalPos::pos);
        return CovadongaFixtures.village(level, chief.home()).map(start -> CovadongaFixtures.route(start, board)).orElse(List.of());
    }

    /** Starts a walk along {@code stops} for {@code player}; false if he is already walking (tests give their own stops). */
    public static boolean start(VillageChiefNpc chief, ServerPlayer player, List<Stop> stops) {
        if (chief.walk() != null || stops.isEmpty()) {
            return false;
        }
        chief.setWalk(new ChiefWalk(player, stops, chief.level().getGameTime()));
        say(chief, player, "start");
        return true;
    }

    /** One tick of the walk; ends it (and he heads home) when it is over or the player is gone. */
    void tick(VillageChiefNpc chief) {
        CovadongaBalance balance = CovadongaBalance.current();
        ServerLevel level = (ServerLevel) chief.level();
        ServerPlayer player = asker;
        if (player.isRemoved() || player.hasDisconnected() || !player.isAlive() || player.level() != level
                || player.distanceToSqr(chief) > balance.walkLeashBlocks() * balance.walkLeashBlocks()) {
            end(chief, null);
            return;
        }
        if (level.getGameTime() - startedAt > balance.walkMaxTicks()) {
            end(chief, player);
            return;
        }
        Stop stop = stops.get(index);
        if (stop.key().equals(CovadongaFixtures.BOARD) && pauseLeft < 0
                && CommissionBoards.state(level.getServer()) != com.orijua.mitofus.feature.board.BoardState.NONE) {
            // The board may have been destroyed or put back elsewhere since the walk began: follow it, or skip its stop.
            Optional<BlockPos> board = CommissionBoards.board(level.getServer())
                    .filter(at -> at.dimension() == level.dimension()).map(GlobalPos::pos);
            if (board.isEmpty()) {
                next(chief, player);
                return;
            }
            if (!board.get().equals(stop.pos())) {
                stop = new Stop(CovadongaFixtures.BOARD, board.get());
                stops.set(index, stop);
                alternative = null;
                progress.reset();
            }
        }
        if (pauseLeft >= 0) {
            chief.getLookControl().setLookAt(player);
            if (pauseLeft-- == 0) {
                next(chief, player);
            }
            return;
        }
        BlockPos target = alternative != null ? alternative : stop.pos();
        if (chief.blockPosition().closerToCenterThan(target.getCenter(), REACHED)) {
            chief.getNavigation().stop();
            say(chief, player, stop.key());
            named.add(stop.key());
            pauseLeft = balance.walkPauseTicks();
            return;
        }
        switch (balance.stuck().step(progress.tick(chief, stop.pos()))) {
            case RECALCULATE -> {
                chief.getNavigation().stop();
                moveTo(chief, target, balance);
            }
            case ALTERNATIVE -> {
                alternative = nearby(chief, stop.pos());
                if (alternative != null) {
                    moveTo(chief, alternative, balance);
                }
            }
            case SKIP -> {
                if (lastSkip != null && chief.blockPosition().closerThan(lastSkip, REACHED)) {
                    // Nothing moves him: the last resort.
                    end(chief, player);
                    chief.putBackHome();
                    return;
                }
                lastSkip = chief.blockPosition();
                // Out of reach: he still names the job, from as near as he got.
                chief.getLookControl().setLookAt(stop.pos().getX() + 0.5, stop.pos().getY() + 1.0, stop.pos().getZ() + 0.5);
                say(chief, player, stop.key());
                named.add(stop.key());
                next(chief, player);
                return;
            }
            case NONE -> {
            }
        }
        if (pathCooldown > 0) {
            pathCooldown--;
            return;
        }
        if (chief.getNavigation().isDone()) {
            pathCooldown = 20;
            moveTo(chief, target, balance);
        }
    }

    static void moveTo(VillageChiefNpc chief, BlockPos pos, CovadongaBalance balance) {
        chief.getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, balance.walkSpeed());
    }

    /** The nearest spot around {@code stop} he can stand on and has a full path to, or null. */
    static BlockPos nearby(VillageChiefNpc chief, BlockPos stop) {
        ServerLevel level = (ServerLevel) chief.level();
        List<BlockPos> spots = new java.util.ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(stop.offset(-ALTERNATIVE_RADIUS, -1, -ALTERNATIVE_RADIUS),
                stop.offset(ALTERNATIVE_RADIUS, 1, ALTERNATIVE_RADIUS))) {
            if (!pos.equals(stop) && standable(level, pos)) {
                spots.add(pos.immutable());
            }
        }
        spots.sort(java.util.Comparator.comparingDouble(pos -> pos.distSqr(stop)));
        for (BlockPos pos : spots.subList(0, Math.min(ALTERNATIVE_TRIES, spots.size()))) {
            net.minecraft.world.level.pathfinder.Path path = chief.getNavigation().createPath(pos, 0);
            if (path != null && path.canReach()) {
                return pos;
            }
        }
        return null;
    }

    /** Room for him (two free blocks) with something solid to stand on. */
    private static boolean standable(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()
                && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty()
                && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), net.minecraft.core.Direction.UP);
    }

    private void next(VillageChiefNpc chief, ServerPlayer player) {
        index++;
        pauseLeft = -1;
        alternative = null;
        progress.reset();
        if (index >= stops.size()) {
            end(chief, player);
        }
    }

    /** The walk is over: he says goodbye to the player if they are still there, and goes home. */
    private static void end(VillageChiefNpc chief, ServerPlayer player) {
        chief.setWalk(null);
        chief.getNavigation().stop();
        if (player != null) {
            say(chief, player, "end");
        }
    }

    /**
     * How long a walker has gone without getting closer to a target: the count starts again with a new target and whenever
     * he gets half a block closer than he has been.
     */
    static final class Progress {
        private static final double STEP = 0.5;
        private BlockPos target;
        private double best;
        private int ticks;

        /** One tick toward {@code target}; the ticks without progress so far. */
        int tick(net.minecraft.world.entity.Entity walker, BlockPos target) {
            double distance = Math.sqrt(walker.position().distanceToSqr(target.getBottomCenter()));
            if (!target.equals(this.target)) {
                this.target = target;
                best = distance;
                ticks = 0;
            } else if (distance < best - STEP) {
                best = distance;
                ticks = 0;
            } else {
                ticks++;
            }
            return ticks;
        }

        void reset() {
            target = null;
        }
    }

    /** The chief's line {@code message.mitofus.chief_walk.<key>}, to that player only. */
    static void say(VillageChiefNpc chief, ServerPlayer player, String key) {
        player.sendSystemMessage(Component.translatable("message.mitofus.chief_walk.line", chief.getDisplayName(),
                Component.translatable("message.mitofus.chief_walk." + key)));
    }
}
