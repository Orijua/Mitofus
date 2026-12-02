package com.orijua.mitofus.core.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** The one place that states the factory numbers of {@link Balance}: the other tests read them from the balance they use. */
class BalanceTest {
    private static final Balance D = Balance.DEFAULT;

    @Test
    void theDefaultIsTheDesignedOne() {
        assertAll(
                () -> assertEquals(10, D.statPointsPerLevel()),
                () -> assertEquals(1.0, D.killXpMultiplier()),
                () -> assertEquals(2.0, D.killXpPerAttackDamage()),
                () -> assertEquals(1.0, D.killXpPerArmor()),
                () -> assertEquals(0.25, D.spawnerXpMultiplier()),
                () -> assertEquals(50, D.xpBase()),
                () -> assertEquals(25, D.xpPerLevel()),
                () -> assertEquals(20.0f, D.baseMana()),
                () -> assertEquals(2.5f, D.manaPerIntelligence()),
                () -> assertEquals(1.0f, D.baseManaRegen()),
                () -> assertEquals(0.1f, D.manaRegenPerIntelligence()));
    }
}
