package com.orijua.mitofus.core.config;

import com.orijua.mitofus.feature.npc.NpcGrade;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class RuleBalanceTest {
    private static RuleBalance with(double named, double semi) {
        RuleBalance d = RuleBalance.DEFAULT;
        return new RuleBalance(named, semi,
                d.boneLordMinions(), d.boneLordRegenPercent(), d.boneLordOutOfCombatSeconds(),
                d.eliteDropMinChance(), d.eliteDropDecay(),
                d.smithLevel(), d.chiefLevel(), d.velascoLevel(), d.menciaLevel());
    }

    @Test
    void defaultsAreTheDesignedNumbers() {
        RuleBalance d = RuleBalance.DEFAULT;
        assertEquals(0.01, d.namedChance());
        assertEquals(0.09, d.semiNamedChance());
        assertEquals(2, d.boneLordMinions());
        assertEquals(200, d.boneLordOutOfCombatTicks());
        assertEquals(0.00005, d.eliteDropMinChance());
        assertEquals(0.92, d.eliteDropDecay());
        assertEquals(15, d.smithLevel());
        assertEquals(30, d.chiefLevel());
        assertEquals(25, d.velascoLevel());
        assertEquals(50, d.menciaLevel());
    }

    @Test
    void chancesThatPassOneAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> with(0.6, 0.5));
        assertThrows(IllegalArgumentException.class, () -> with(Double.NaN, 0.1));
        with(0.5, 0.5);
    }

    @Test
    void theRulesFollowTheOverride() {
        RuleBalance custom = with(0.5, 0.5);
        RuleBalance.withOverride(custom, () -> {
            assertEquals(NpcGrade.NAMED, NpcGrade.roll(0.4));
            assertEquals(NpcGrade.SEMI_NAMED, NpcGrade.roll(0.6));
        });
        assertEquals(NpcGrade.NORMAL, NpcGrade.roll(0.4));
    }
}
