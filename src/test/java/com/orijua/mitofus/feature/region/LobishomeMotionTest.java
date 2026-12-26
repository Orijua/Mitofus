package com.orijua.mitofus.feature.region;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LobishomeMotionTest {
    private final LobishomeMotion motion = new LobishomeMotion();

    @Test
    void aNewOneDoesNothing() {
        stand(1);
        assertEquals(0, motion.leap(1));
        assertEquals(0, motion.hunt(1));
        assertFalse(motion.justLanded());
        assertFalse(motion.justClawed());
        assertTrue(motion.claw(0) >= 1 && motion.landing(0) >= 1 && motion.roar(0) >= 1 && motion.howl(0) >= 1, "no gesture is playing");
    }

    @Test
    void itLandsAfterALeapButNotAfterAStepDown() {
        fly(2);
        stand(1);
        assertFalse(motion.justLanded(), "a step down has no weight");
        fly(3);
        assertEquals(1, motion.leap(1), 0.03);
        stand(1);
        assertTrue(motion.justLanded());
        stand(1);
        assertFalse(motion.justLanded(), "only once");
    }

    @Test
    void eachBlowUsesTheOtherHandAndEnds() {
        motion.claw();
        int first = motion.clawSide();
        stand(1);
        assertTrue(motion.justClawed());
        stand(LobishomeMotion.CLAW);
        assertFalse(motion.justClawed());
        assertTrue(motion.claw(0) >= 1);
        motion.claw();
        assertNotEquals(first, motion.clawSide());
    }

    @Test
    void aPreyEndsTheHowl() {
        motion.howl();
        stand(5);
        assertTrue(motion.howl(0) < 1);
        motion.roar();
        assertTrue(motion.howl(0) >= 1);
        assertEquals(0, motion.roar(0));
    }

    @Test
    void itOnlyReachesForAPreyWhileItHunts() {
        motion.tick(true, 0, false, true);
        assertEquals(0, motion.reach(1));
        for (int i = 0; i < 5; i++) {
            motion.tick(true, 0, true, true);
        }
        assertEquals(1, motion.reach(1), 1e-4);
        assertEquals(1, motion.hunt(1), 1e-4);
    }

    private void stand(int ticks) {
        for (int i = 0; i < ticks; i++) {
            motion.tick(true, 0, false, false);
        }
    }

    private void fly(int ticks) {
        for (int i = 0; i < ticks; i++) {
            motion.tick(false, 0.3f, false, false);
        }
    }
}
