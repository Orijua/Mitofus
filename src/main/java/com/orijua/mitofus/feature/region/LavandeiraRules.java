package com.orijua.mitofus.feature.region;

import net.minecraft.world.phys.Vec3;

/** The two questions of the lavandeira that are only geometry: which way a player stepped, and what is in front of her. */
final class LavandeiraRules {
    private LavandeiraRules() {
    }

    /**
     * The side a player answered with: 1 for her left, -1 for her right, 0 for none. Only a step that is more to the side
     * than towards her or away from her counts, so walking away is never an answer.
     *
     * @param moved how far the player is from where they stood
     * @param left  her left, a flat unit vector
     * @param step  how far to the side counts, in blocks
     */
    static int answer(Vec3 moved, Vec3 left, double step) {
        double side = moved.x * left.x + moved.z * left.z;
        double along = Math.abs(moved.x * left.z - moved.z * left.x);
        return Math.abs(side) < step || along > Math.abs(side) ? 0 : side > 0 ? 1 : -1;
    }

    /** Whether something {@code away} from her is within {@code reach} and {@code halfAngle} degrees of {@code ahead} (flat, unit). */
    static boolean inFront(Vec3 away, Vec3 ahead, double reach, double halfAngle) {
        double distance = away.horizontalDistance();
        if (distance > reach || Math.abs(away.y) > 2.0) {
            return false;
        }
        return distance < 0.3 || (away.x * ahead.x + away.z * ahead.z) / distance >= Math.cos(Math.toRadians(halfAngle));
    }
}
