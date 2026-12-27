package com.orijua.mitofus.feature.cooking;

import com.orijua.mitofus.core.config.CookingBalance;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The heat, the moment and the score of a dish, on the server's own clock. */
class CookingTest {
    private static final CookingBalance BALANCE = CookingBalance.DEFAULT;
    private static final CookingBalance.ByHand RULES = BALANCE.byHand();

    private static Cooking byHand(int delay) {
        return new Cooking(BALANCE, true, delay);
    }

    private static void until(Cooking cooking, int tick) {
        while (cooking.ticks() < tick) {
            cooking.tick();
        }
    }

    /** Cooks up to {@code tick} as a careful player: full fire to warm it up, then steady, and touched again when it dies down. */
    private static void carefully(Cooking cooking, int tick) {
        while (cooking.ticks() < tick) {
            int wanted = cooking.heat() < 65 ? Cooking.MAX_FIRE : Cooking.STEADY_FIRE;
            while (cooking.fire() != wanted) {
                assertTrue(cooking.turnFire(Integer.signum(wanted - cooking.fire())));
            }
            cooking.tick();
        }
    }

    @Test
    void thePotOnItsOwnTakesItsTimeAndHasNoPrecision() {
        Cooking cooking = new Cooking(BALANCE, false, 0);
        until(cooking, BALANCE.automaticTicks() - 1);
        assertFalse(cooking.done() || cooking.turnFire(1) || cooking.takeOff(), "nothing to press");
        cooking.tick();
        assertTrue(cooking.done());
        assertEquals(0, cooking.precision());
    }

    @Test
    void aCarefulCookIsPerfect() {
        Cooking cooking = byHand(0);
        carefully(cooking, RULES.readyFrom());
        assertTrue(cooking.takeOff());
        assertTrue(cooking.done());
        assertEquals(1, cooking.precision(), 1e-9);
        assertFalse(cooking.takeOff() || cooking.turnFire(1), "it is taken off once");
        int ticks = cooking.ticks();
        cooking.tick();
        assertEquals(ticks, cooking.ticks(), "and nothing goes on");
    }

    @Test
    void theHeatAndTheMomentAreHalfEach() {
        Cooking cold = byHand(0);
        until(cold, RULES.readyTo());
        assertTrue(cold.takeOff());
        assertEquals(0.5, cold.precision(), 1e-9, "never warm, taken off in time");
        Cooking late = byHand(0);
        carefully(late, RULES.endsAt());
        assertTrue(late.done(), "nobody took it off, and it is done all the same");
        assertEquals(0.5, late.precision(), 1e-9);
        Cooking alone = byHand(0);
        until(alone, RULES.endsAt());
        assertTrue(alone.done());
        assertEquals(0, alone.precision(), 1e-9);
    }

    @Test
    void itCannotBeTakenOffTooEarly() {
        Cooking cooking = byHand(20);
        until(cooking, RULES.opensAt() - 1);
        assertFalse(cooking.takeOff() || cooking.done());
        cooking.tick();
        assertTrue(cooking.takeOff());
        assertEquals(0, cooking.precision(), 1e-9, "the moment is worth nothing yet, and the delay does not bring it before the start");
    }

    @Test
    void theMomentFallsOnBothSides() {
        assertEquals(0, RULES.timing(RULES.opensAt()), 1e-9);
        assertEquals(0.5, RULES.timing(215), 1e-9);
        assertEquals(1, RULES.timing(RULES.readyFrom()), 1e-9);
        assertEquals(1, RULES.timing(RULES.readyTo()), 1e-9);
        assertEquals(0.5, RULES.timing(280), 1e-9);
        assertEquals(0, RULES.timing(RULES.endsAt()), 1e-9);
    }

    @Test
    void theFireDiesDownAndStaysInItsLevels() {
        Cooking cooking = byHand(0);
        assertTrue(cooking.turnFire(1) && cooking.turnFire(1));
        assertFalse(cooking.turnFire(1), "no more than the most");
        until(cooking, RULES.fireLastsFor() - 1);
        assertEquals(Cooking.MAX_FIRE, cooking.fire());
        cooking.tick();
        assertEquals(Cooking.MAX_FIRE - 1, cooking.fire(), "left alone it goes down");
        until(cooking, 199);
        assertTrue(cooking.heat() >= 0 && cooking.heat() <= 100);
        while (cooking.turnFire(-1)) {
            assertTrue(cooking.fire() >= 0);
        }
        until(cooking, 299);
        assertEquals(0, cooking.fire());
    }

    @Test
    void aSlowConnectionIsMadeUpForOnlySoMuch() {
        Cooking slow = byHand(500);
        until(slow, RULES.readyTo() + RULES.maxDelayTicks());
        assertTrue(slow.takeOff());
        assertEquals(0.5, slow.precision(), 1e-9, "in time for what the player saw");
        Cooking tooLate = byHand(500);
        until(tooLate, RULES.readyTo() + RULES.maxDelayTicks() + 4);
        assertTrue(tooLate.takeOff());
        assertEquals(0.45, tooLate.precision(), 1e-9);
    }
}
