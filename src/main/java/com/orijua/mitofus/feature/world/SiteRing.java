package com.orijua.mitofus.feature.world;

import net.minecraft.world.level.ChunkPos;

import java.util.Collection;

/** Where {@link NearSitePlacement} may put a structure: the pure rule, kept apart so it can be tested without the game. */
final class SiteRing {
    private SiteRing() {
    }

    /** Inside the ring around {@code center} (distances in chunks) and more than {@code clearance} chunks from every other site. */
    static boolean allowed(ChunkPos chunk, ChunkPos center, Collection<ChunkPos> sites, int minDistance, int maxDistance, int clearance) {
        double distance = Math.hypot(chunk.x - center.x, chunk.z - center.z);
        if (distance < minDistance || distance > maxDistance) {
            return false;
        }
        for (ChunkPos other : sites) {
            if (!other.equals(center) && other.getChessboardDistance(chunk) <= clearance) {
                return false;
            }
        }
        return true;
    }
}
