package com.orijua.mitofus.core.config;

import com.orijua.mitofus.feature.npc.NpcGrade;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The factory numbers of the world groups (mobs, apprentice grades), and the checks the data cannot get past. */
class MobBalanceTest {
    private static ApprenticeBalance grades(double named, double semi) {
        ApprenticeBalance d = ApprenticeBalance.DEFAULT;
        return new ApprenticeBalance(d.firstLevel(), d.levelsPerApprentice(), d.maxApprentices(), d.dailyWage(), d.maxPaidDays(),
                d.contractPrice(), d.slowestSecondsPerPiece(), d.fastestSecondsPerPiece(), named, semi);
    }

    @Test
    void defaultsAreTheDesignedNumbers() {
        MobBalance d = MobBalance.DEFAULT;
        assertAll(
                () -> assertEquals(2, d.levelSpread()),
                () -> assertEquals(0.08, d.healthPerLevel()),
                () -> assertEquals(0.05, d.damagePerLevel()),
                () -> assertEquals(0.05, d.eliteChance()),
                () -> assertEquals(0.5, d.eliteStatBonus()),
                () -> assertEquals(3.0, d.eliteXpMultiplier()),
                () -> assertEquals(0.25, d.eliteEquipmentChance()),
                () -> assertEquals(0.00005, d.eliteDropMinChance()),
                () -> assertEquals(0.92, d.eliteDropDecay()),
                () -> assertEquals(15, d.smithLevel()),
                () -> assertEquals(30, d.chiefLevel()),
                () -> assertEquals(25, d.velascoLevel()),
                () -> assertEquals(50, d.menciaLevel()),
                () -> assertEquals(2, d.boneLordMinions()),
                () -> assertEquals(2.0, d.boneLordRegenPercent()),
                () -> assertEquals(200, d.boneLordOutOfCombatTicks()),
                () -> assertEquals(0.01, ApprenticeBalance.DEFAULT.namedChance()),
                () -> assertEquals(0.09, ApprenticeBalance.DEFAULT.semiNamedChance()),
                () -> assertEquals(ContestBalance.ContestLoss.AUTO, ContestBalance.DEFAULT.contestLoss()));
    }

    @Test
    void gradeChancesThatPassOneAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> grades(0.6, 0.5));
        assertThrows(IllegalArgumentException.class, () -> grades(Double.NaN, 0.1));
        grades(0.5, 0.5);
    }

    @Test
    void theGradesFollowTheOverride() {
        ApprenticeBalance.withOverride(grades(0.5, 0.5), () -> {
            assertEquals(NpcGrade.NAMED, NpcGrade.roll(0.4));
            assertEquals(NpcGrade.SEMI_NAMED, NpcGrade.roll(0.6));
        });
        assertEquals(NpcGrade.NORMAL, NpcGrade.roll(0.4));
    }
}
