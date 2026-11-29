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
 * connection (the player's network handler, which a respawn after death hands to the new player object), so it lasts for the
 * whole connection, death and respawn included, and starts from zero only when a new connection is made; the client counter,
 * which never goes back, is above it. Server thread only; not saved: a connection that ends cannot resend its old packets.
 */
public final class SaleRequests {
    private static final Map<Object, Long> HIGHEST = new WeakHashMap<>();
    private static final AtomicLong CLIENT_COUNTER = new AtomicLong();

    private SaleRequests() {
    }

    /** The next sequence number of this client: positive and greater than every number it used before. */
    public static long nextClientId() {
        return CLIENT_COUNTER.incrementAndGet();
    }

    /** What identifies the connection: the network handler, which survives a respawn; the player itself if it has none. */
    private static Object key(ServerPlayer player) {
        return player.connection != null ? player.connection : player;
    }

    /** True and remembered if the number is positive and greater than any this player sent; false otherwise. */
    public static boolean accept(ServerPlayer player, long id) {
        if (id <= 0L) {
            return false;
        }
        long highest = HIGHEST.getOrDefault(key(player), 0L);
        if (id <= highest) {
            return false;
        }
        HIGHEST.put(key(player), id);
        return true;
    }
}
