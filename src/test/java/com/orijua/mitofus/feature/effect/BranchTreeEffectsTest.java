package com.orijua.mitofus.feature.effect;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class BranchTreeEffectsTest {
    private static final double EPSILON = 1.0E-9;

    @Test
    void aBackwardLeapPushesFlatAwayFromTheLookAndLifts() {
        Vec3 push = new LeapEffect(1.2, 0.35, true).push(new Vec3(0, -0.6, 0.8));
        assertEquals(0, push.x, EPSILON);
        assertEquals(0.35, push.y, EPSILON);
        assertEquals(-1.2, push.z, EPSILON);
    }

    @Test
    void aForwardLeapGoesAlongTheLook() {
        Vec3 push = new LeapEffect(2.0, 0.2, false).push(new Vec3(1, 0, 0));
        assertEquals(2.0, push.x, EPSILON);
        assertEquals(0.2, push.y, EPSILON);
    }

    @Test
    void lookingStraightUpOnlyLifts() {
        Vec3 push = new LeapEffect(1.2, 0.35, true).push(new Vec3(0, 1, 0));
        assertEquals(0, push.x, EPSILON);
        assertEquals(0.35, push.y, EPSILON);
        assertEquals(0, push.z, EPSILON);
    }

    @Test
    void arrowDamageGrowsWithMasteryAndDexterity() {
        assertEquals(3.0, EffectRules.arrowDamage(1.5, 0.1, 0.02, 0, 1), EPSILON);
        assertEquals(2.0 * 1.7, EffectRules.arrowDamage(1.5, 0.1, 0.02, 0, 3), EPSILON);
        assertEquals(3.0 * 1.2, EffectRules.arrowDamage(1.5, 0.1, 0.02, 10, 1), EPSILON);
    }
}
