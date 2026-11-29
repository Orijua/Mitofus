package com.orijua.mitofus.feature.economy;

import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayDeque;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ThreadLocalRandom;

/**
 * The ids of the sale orders each player already sent, so the same order cannot sell twice (a replayed or duplicated packet).
 * Only the last {@link #HISTORY} ids are kept per player, and the id 0 is never valid. Server thread only; not saved: a
 * replay across sessions needs a new connection, which cannot resend an old packet.
 */
public final class SaleRequests {
    public static final int HISTORY = 32;

    private static final Map<ServerPlayer, ArrayDeque<Long>> SEEN = new WeakHashMap<>();

    private SaleRequests() {
    }

    /** A random nonzero id for a new order. */
    public static long newId() {
        long id;
        do {
            id = ThreadLocalRandom.current().nextLong();
        } while (id == 0L);
        return id;
    }

    /** True and remembered if the id is valid and new for this player; false for 0 or one already in the history. */
    public static boolean accept(ServerPlayer player, long id) {
        if (id == 0L) {
            return false;
        }
        ArrayDeque<Long> seen = SEEN.computeIfAbsent(player, p -> new ArrayDeque<>());
        if (seen.contains(id)) {
            return false;
        }
        seen.addLast(id);
        while (seen.size() > HISTORY) {
            seen.removeFirst();
        }
        return true;
    }
}
