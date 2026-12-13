package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.core.config.RegionMobBalance;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Lobishome's moon (#403). */
class RegionMobBalanceTest {
    @Test
    void theMoonBonusNeedsNightAndABrightMoon() {
        RegionMobBalance balance = RegionMobBalance.DEFAULT;
        assertTrue(balance.moonBonusActive(true, 1.0f), "full moon at night");
        assertTrue(balance.moonBonusActive(true, 0.5f), "half moon counts");
        assertFalse(balance.moonBonusActive(true, 0.25f), "a thin moon does not");
        assertFalse(balance.moonBonusActive(false, 1.0f), "never by day");
        assertFalse(new RegionMobBalance(2, 0.0, 0.5).moonBonusActive(true, 1.0f), "no bonus set: none");
    }

    @Test
    void badNumbersAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> new RegionMobBalance(-1, 0.2, 0.5));
        assertThrows(IllegalArgumentException.class, () -> new RegionMobBalance(2, 0.2, 1.5));
    }
}
