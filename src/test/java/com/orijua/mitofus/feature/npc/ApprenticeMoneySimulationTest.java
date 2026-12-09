package com.orijua.mitofus.feature.npc;

import com.orijua.mitofus.core.config.ApprenticeBalance;
import com.orijua.mitofus.core.config.TradeBalance;
import com.orijua.mitofus.feature.economy.Money;
import com.orijua.mitofus.feature.economy.TradeCategory;
import com.orijua.mitofus.feature.economy.TradeKey;
import com.orijua.mitofus.feature.economy.TradeRules;
import com.orijua.mitofus.feature.economy.TradeSaturation;
import com.orijua.mitofus.feature.equipment.ItemRating;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The money simulation of #113: gold per real hour that a master earns by selling everything his apprentices forge, with free
 * materials (the worst case: farms) and every piece sold at the end of each game day, rotating the ten kinds of equipment to
 * dodge saturation. "Before" is the old rule (trade share, fixed wage of 1, no limit); "after" is the apprentice share, the wage
 * by level and the daily limit. Run with {@code --info} to print the table that design/economy.md records.
 */
class ApprenticeMoneySimulationTest {
    private static final TradeBalance TRADE = TradeBalance.DEFAULT;
    private static final ApprenticeBalance AFTER = ApprenticeBalance.DEFAULT;
    private static final int DAYS_PER_HOUR = 3; // a game day is 20 real minutes
    private static final int SIMULATED_DAYS = 30;
    private static final List<TradeCategory> KINDS = Arrays.stream(TradeCategory.values()).filter(c -> c != TradeCategory.OTHER).toList();

    record Scenario(String name, int apprentices, int level, ItemRating rating, long reference) {
    }

    static final List<Scenario> SCENARIOS = List.of(
            new Scenario("1 apprentice, lv 20, common iron", 1, 20, ItemRating.COMMON, 1),
            new Scenario("5 apprentices, lv 40, common iron", 5, 40, ItemRating.COMMON, 1),
            new Scenario("5 apprentices, lv 40, common diamond", 5, 40, ItemRating.COMMON, 2),
            new Scenario("5 apprentices, lv 100, rare diamond", 5, 100, ItemRating.RARE, 6),
            new Scenario("5 apprentices, lv 100, epic netherite", 5, 100, ItemRating.EPIC, 21));

    /** Net gold per real hour, averaged over the simulated days. */
    static double goldPerHour(Scenario s, boolean after) {
        double share = after ? AFTER.sellShare() : TRADE.sellShare();
        int wage = after ? AFTER.wage(s.level()) : AFTER.dailyWage();
        long capIron = after ? AFTER.saleCapGold(s.apprentices()) * Money.IRON_PER_GOLD : Long.MAX_VALUE;
        double piecesPerDay = s.apprentices() * (ApprenticeRules.DAY_TICKS / 20.0) / ApprenticeRules.secondsPerPiece(s.level())
                * (1 - ApprenticeRules.failChance(s.level()));
        int pieces = (int) Math.floor(piecesPerDay);
        TradeSaturation saturation = TradeSaturation.EMPTY;
        long iron = 0;
        for (int day = 1; day <= SIMULATED_DAYS; day++) {
            long today = 0;
            for (int i = 0; i < pieces; i++) {
                TradeKey key = new TradeKey(KINDS.get(i % KINDS.size()), s.rating());
                long price = TradeRules.sellPriceIron(s.reference(), share, saturation.pressure(key, day, TRADE), TRADE);
                if (today + price > capIron) {
                    break; // the limit: the rest waits (and is not sold in this simulation)
                }
                today += price;
                saturation = saturation.recordSale(key, day, TRADE);
            }
            iron += today - (long) wage * s.apprentices() * Money.IRON_PER_GOLD;
        }
        return (double) iron / Money.IRON_PER_GOLD / SIMULATED_DAYS * DAYS_PER_HOUR;
    }

    @Test
    void theLimitBoundsWhatApprenticesEarn() {
        StringBuilder table = new StringBuilder("| Scenario | Before (gold/h) | After (gold/h) |\n|---|---|---|\n");
        for (Scenario s : SCENARIOS) {
            double before = goldPerHour(s, false);
            double after = goldPerHour(s, true);
            table.append(String.format("| %s | %.0f | %.0f |%n", s.name(), before, after));
            double bound = (AFTER.saleCapGold(s.apprentices()) - (double) AFTER.wage(s.level()) * s.apprentices()) * DAYS_PER_HOUR;
            assertTrue(after <= bound + 1e-9, s.name() + ": " + after + " above the bound " + bound);
            assertTrue(after <= Math.max(0, before), s.name() + ": the new rules never pay more than the old ones");
        }
        System.out.println(table);
    }

    @Test
    void aBusyApprenticeStillPaysForHimself() {
        // The mod is generous: a working apprentice on common iron is not a loss for his master.
        assertTrue(goldPerHour(SCENARIOS.get(0), true) > 0);
    }
}
