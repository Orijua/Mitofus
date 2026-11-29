package com.orijua.mitofus.feature.economy;

import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Replay protection for sale orders. Each order carries a sequence number the client takes from a counter that only goes up
 * for as long as the game runs. The server keeps ONE number per player connection, the highest it has accepted, and accepts
 * an order only if its number is greater: any older or repeated order is refused however many orders came since, so there is
 * no history to evict. A gap is fine (an order the client never sent through changes nothing). The mark lives with the
 * connected player object, so a new connection or a respawn starts from zero and the client counter, which never goes back,
 * is above it. Server thread only; not saved: a connection that ends cannot resend its old packets.
 */
public final class SaleRequests {
    private static final Map<ServerPlayer, Long> HIGHEST = new WeakHashMap<>();
    private static final AtomicLong CLIENT_COUNTER = new AtomicLong();

    private SaleRequests() {
    }

    /** The next sequence number of this client: positive and greater than every number it used before. */
    public static long nextClientId() {
        return CLIENT_COUNTER.incrementAndGet();
    }

    /** True and remembered if the number is positive and greater than any this player sent; false otherwise. */
    public static boolean accept(ServerPlayer player, long id) {
        if (id <= 0L) {
            return false;
        }
        long highest = HIGHEST.getOrDefault(player, 0L);
        if (id <= highest) {
            return false;
        }
        HIGHEST.put(player, id);
        return true;
    }
}
