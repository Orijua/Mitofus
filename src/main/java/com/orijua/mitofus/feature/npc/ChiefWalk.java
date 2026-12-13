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
 * than {@link CovadongaBalance#walkMaxSeconds}. If he has not reached a stop after {@link CovadongaBalance#walkStuckSeconds}
 * (something blocks his way), he is moved to it so the walk goes on.
 * <p>
 * One walk at a time: while he is showing someone around, anyone else who asks hears that he is busy and nothing starts.
 * Anyone can ask again later, as often as they like; nothing is recorded per player. A walk is not saved: a chief whose
 * chunk unloads mid-walk is back home when it loads again ({@link VillageChiefNpc}).
 */
public final class ChiefWalk {
    /** How close to a stop counts as there. */
    private static final double REACHED = 2.0;

    /** What became of a request: a walk started, the chief is busy with someone else, or there is no village to show. */
    public enum Answer { STARTED, BUSY, NOTHING }

    /** The player who asked; a player who logs out is a removed entity, which ends the walk. */
    private final ServerPlayer asker;
    private final List<Stop> stops;
    private final long startedAt;
    private int index;
    private int pauseLeft = -1;
    private int pathCooldown;
    /** Ticks spent heading for the current stop: past {@link CovadongaBalance#walkStuckTicks} he is stuck and moved there. */
    private int legTicks;

    private ChiefWalk(ServerPlayer asker, List<Stop> stops, long startedAt) {
        this.asker = asker;
        this.stops = List.copyOf(stops);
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
        return stops;
    }

    /** "Show me around" from {@code player}: starts the walk if the chief is free and has a village to show. */
    public static Answer request(VillageChiefNpc chief, ServerPlayer player) {
        if (chief.walk() != null) {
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
        if (pauseLeft >= 0) {
            chief.getLookControl().setLookAt(player);
            if (pauseLeft-- == 0) {
                next(chief, player);
            }
            return;
        }
        if (++legTicks > balance.walkStuckTicks()) {
            // Stuck on the way (a closed gate, a block in the path): put him at the stop, so the walk goes on.
            chief.getNavigation().stop();
            chief.moveTo(stop.pos().getX() + 0.5, stop.pos().getY(), stop.pos().getZ() + 0.5, chief.getYRot(), chief.getXRot());
        }
        if (chief.blockPosition().closerToCenterThan(stop.pos().getCenter(), REACHED)) {
            chief.getNavigation().stop();
            say(chief, player, stop.key());
            pauseLeft = balance.walkPauseTicks();
            return;
        }
        if (pathCooldown > 0) {
            pathCooldown--;
            return;
        }
        if (chief.getNavigation().isDone()) {
            pathCooldown = 20;
            // With no path the stuck limit above takes him there.
            chief.getNavigation().moveTo(stop.pos().getX() + 0.5, stop.pos().getY(), stop.pos().getZ() + 0.5, balance.walkSpeed());
        }
    }

    private void next(VillageChiefNpc chief, ServerPlayer player) {
        index++;
        pauseLeft = -1;
        legTicks = 0;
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

    /** The chief's line {@code message.mitofus.chief_walk.<key>}, to that player only. */
    static void say(VillageChiefNpc chief, ServerPlayer player, String key) {
        player.sendSystemMessage(Component.translatable("message.mitofus.chief_walk.line", chief.getDisplayName(),
                Component.translatable("message.mitofus.chief_walk." + key)));
    }
}
