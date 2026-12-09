package com.orijua.mitofus.feature.economy;

import com.orijua.mitofus.core.config.ApprenticeBalance;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApprenticeSalesTest {
    private static final ApprenticeBalance D = ApprenticeBalance.DEFAULT;

    @Test
    void salesAddUpWithinADayAndANewDayStartsAgain() {
        ApprenticeSales sales = ApprenticeSales.EMPTY.add(3, 400).add(3, 500);
        assertEquals(900, sales.earnedOn(3));
        assertEquals(0, sales.earnedOn(4), "a new day");
        assertEquals(200, sales.add(4, 200).earnedOn(4), "the new day counts from nothing");
    }

    @Test
    void aSaleFitsOnlyUpToTheLimit() {
        ApprenticeSales sales = ApprenticeSales.EMPTY.add(0, 700);
        assertTrue(sales.fits(0, 300, 1000), "exactly the limit");
        assertFalse(sales.fits(0, 301, 1000));
        assertTrue(sales.fits(1, 1000, 1000), "the next day");
    }

    @Test
    void theLimitIsPerApprenticeHiredAndAtLeastOne() {
        assertEquals(D.dailySaleCap(), D.saleCapGold(0));
        assertEquals(D.dailySaleCap(), D.saleCapGold(1));
        assertEquals(5L * D.dailySaleCap(), D.saleCapGold(5));
    }

    @Test
    void theWageGrowsWithTheApprenticeLevel() {
        assertEquals(1, D.wage(5), "a new apprentice");
        assertEquals(1, D.wage(24));
        assertEquals(2, D.wage(25));
        assertEquals(2, D.wage(40));
        assertEquals(5, D.wage(100));
        assertEquals(1, D.wage(-3), "no level below 0");
    }

    @Test
    void theMoneyNumbersAreChecked() {
        ApprenticeBalance d = D;
        assertThrows(IllegalArgumentException.class, () -> new ApprenticeBalance(d.firstLevel(), d.levelsPerApprentice(), d.maxApprentices(),
                d.dailyWage(), d.maxPaidDays(), d.contractPrice(), d.slowestSecondsPerPiece(), d.fastestSecondsPerPiece(), d.namedChance(),
                d.semiNamedChance(), 0, 1, 0.3, 10), "a step of 0 levels");
        assertThrows(IllegalArgumentException.class, () -> new ApprenticeBalance(d.firstLevel(), d.levelsPerApprentice(), d.maxApprentices(),
                d.dailyWage(), d.maxPaidDays(), d.contractPrice(), d.slowestSecondsPerPiece(), d.fastestSecondsPerPiece(), d.namedChance(),
                d.semiNamedChance(), 25, 1, 1.5, 10), "a share above 1");
    }
}
