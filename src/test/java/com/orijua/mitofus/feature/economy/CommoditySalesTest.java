package com.orijua.mitofus.feature.economy;

import com.orijua.mitofus.core.config.CommodityBalance;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.TagParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommoditySalesTest {
    @Test
    void theCountIsOfOneDayAndANewDayStartsFromNothing() {
        CommoditySales sales = CommoditySales.EMPTY.add(5L, 3).add(5L, 4);
        assertEquals(7, sales.soldOn(5L));
        assertEquals(0, sales.soldOn(6L));
        assertEquals(new CommoditySales(6L, 2), sales.add(6L, 2));
    }

    @Test
    void aSavedValueOutOfRangeIsRefusedInsteadOfCounted() throws Exception {
        for (String bad : new String[]{"{day: -1L, units: 1}", "{day: 1L, units: -1}", "{day: 1L}", "{units: 1}",
                "{day: 1L, units: " + (CommodityBalance.MAX_DAILY_UNITS + 1) + "}"}) {
            assertTrue(CommoditySales.CODEC.parse(NbtOps.INSTANCE, TagParser.parseTag(bad)).isError(), bad);
        }
    }

    @Test
    void theHighestPriceAndLimitDoNotOverflow() {
        CommodityQuote quote = new CommodityQuote(null, CommodityBalance.MAX_UNIT_COPPER, CommodityBalance.MAX_DAILY_UNITS, 0, 0L);
        assertEquals(10_000_000L, quote.payout(CommodityBalance.MAX_DAILY_UNITS));
    }

    @Test
    void aLoweredLimitLeavesNothingToSell() {
        assertEquals(0, new CommodityQuote(null, 12, 4, 7, 0L).remaining());
        assertEquals(3, new CommodityQuote(null, 12, 10, 7, 0L).remaining());
    }
}
