package com.orijua.mitofus.feature.mob;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MobArmorRulesTest {
    @Test
    void armorIsShownInEveryWorld() {
        assertTrue(MobArmorRules.showArmor(8));
    }

    @Test
    void noArmorShowsNothing() {
        assertFalse(MobArmorRules.showArmor(0));
    }
}
