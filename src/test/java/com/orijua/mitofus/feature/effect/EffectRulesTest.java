package com.orijua.mitofus.feature.effect;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EffectRulesTest {
    @Test
    void aFullCircleIncludesWhatIsBehind() {
        double minDot = EffectRules.coneMinDot(360);
        assertTrue(EffectRules.inCone(3, -1.0, 5, minDot), "behind the caster is still inside 360 degrees");
    }

    @Test
    void theEdgeOfAThirtyDegreeCone() {
        double minDot = EffectRules.coneMinDot(30);
        assertTrue(EffectRules.inCone(3, Math.cos(Math.toRadians(14.9)), 5, minDot));
        assertFalse(EffectRules.inCone(3, Math.cos(Math.toRadians(15.1)), 5, minDot));
    }

    @Test
    void closerThanOneBlockCountsFromAnyAngle() {
        assertTrue(EffectRules.inCone(0.5, -1.0, 5, EffectRules.coneMinDot(30)));
    }

    @Test
    void theRangeIsInclusive() {
        double minDot = EffectRules.coneMinDot(140);
        assertTrue(EffectRules.inCone(5.0, 1.0, 5.0, minDot));
        assertFalse(EffectRules.inCone(5.01, 1.0, 5.0, minDot));
    }

    @Test
    void areaDamageScalesWithStats() {
        assertEquals(8.4f, EffectRules.areaDamage(6, 1.0, 0.03, 0.02, 10, 5), 1e-4);
        assertEquals(12f, EffectRules.areaDamage(6, 2.0, 0, 0, 40, 40), 1e-4, "no scaling: attack times multiplier");
        assertEquals(0f, EffectRules.areaDamage(6, 0, 0.03, 0.02, 10, 5), 1e-4);
        assertEquals(0f, EffectRules.areaDamage(0, 1.0, 0.03, 0.02, 10, 5), 1e-4, "a caster without attack does no damage");
    }

    @Test
    void projectilesSpreadSymmetrically() {
        assertEquals(0.0, EffectRules.projectileSpread(0, 1), 1e-9);
        assertEquals(-0.08, EffectRules.projectileSpread(0, 3), 1e-9);
        assertEquals(0.0, EffectRules.projectileSpread(1, 3), 1e-9);
        assertEquals(0.08, EffectRules.projectileSpread(2, 3), 1e-9);
    }

    private static double angleDegrees(double[] a, double[] b) {
        return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, a[0] * b[0] + a[1] * b[1] + a[2] * b[2]))));
    }

    @Test
    void theArcEndsAreAtTheEdgesOfTheCone() {
        double[] look = {0, 0, 1};
        double[][] normal = EffectRules.arcDirections(0, 0, 1, 140, 10);
        assertEquals(15, normal.length, "140 degrees every 10: 14 segments, 15 sparks");
        assertEquals(70, angleDegrees(normal[0], look), 1e-9);
        assertEquals(70, angleDegrees(normal[normal.length - 1], look), 1e-9);
        assertEquals(140, angleDegrees(normal[0], normal[normal.length - 1]), 1e-9, "the two ends are a whole cone apart");
        double[][] greatsword = EffectRules.arcDirections(0, 0, 1, 180, 10);
        assertEquals(19, greatsword.length);
        assertEquals(90, angleDegrees(greatsword[0], look), 1e-9, "the widened sweep reaches straight to the sides");
    }

    @Test
    void theArcIsMadeOfUnitDirectionsThatFollowYawAndPitch() {
        double pitch = Math.toRadians(-30);
        double yaw = Math.toRadians(50);
        double[] look = {-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch)};
        double[][] arc = EffectRules.arcDirections(look[0], look[1], look[2], 140, 10);
        for (double[] direction : arc) {
            assertEquals(1.0, Math.sqrt(direction[0] * direction[0] + direction[1] * direction[1] + direction[2] * direction[2]), 1e-9);
            assertTrue(angleDegrees(direction, look) <= 70 + 1e-9, "every spark is inside the cone");
        }
        double[] middle = arc[arc.length / 2];
        assertEquals(0, angleDegrees(middle, look), 1e-9, "the middle of the arc is the look direction");
        assertTrue(arc[0][1] > 0, "looking up, the whole arc is raised");
    }

    @Test
    void lookingStraightUpStillDrawsTheWholeArc() {
        double[][] arc = EffectRules.arcDirections(0, 1, 0, 140, 10);
        assertEquals(15, arc.length);
        assertEquals(140, angleDegrees(arc[0], arc[arc.length - 1]), 1e-9);
    }
}
