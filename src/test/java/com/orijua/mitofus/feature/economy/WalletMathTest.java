package com.orijua.mitofus.feature.economy;

import com.mojang.serialization.JsonOps;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WalletMathTest {
    @Test
    void aPurseAndItsCopperRoundTrip() {
        Purse purse = new Purse(12L, 34);
        assertEquals(1234L, WalletMath.copperOf(purse));
        assertEquals(purse, WalletMath.purseOf(1234L));
        assertEquals(0L, WalletMath.copperOf(Purse.EMPTY));
    }

    @Test
    void theCopperCarryIsCountedOnceEverywhere() {
        // 99 copper in the purse and 1 carried copper coin: exactly one iron, in the quote and in the payment.
        long total = WalletMath.copperOf(new Purse(0L, 99)) + WalletMath.coinsCopper(new long[]{0, 0, 0, 1});
        assertEquals(100L, total);
        assertEquals(1L, WalletMath.ironOf(total));
    }

    @Test
    void coinsAreValuedAndSplitConsistently() {
        long[] coins = {2, 3, 4, 5};
        long value = WalletMath.coinsCopper(coins);
        assertEquals(2 * 1_000_000L + 3 * 10_000L + 4 * 100L + 5, value);
        assertArrayEquals(coins, WalletMath.coinsOf(value));
        assertArrayEquals(new long[]{0, 0, 0, 0}, WalletMath.coinsOf(0L));
        assertArrayEquals(new long[]{0, 0, 0, 0}, WalletMath.coinsOf(-5L));
    }

    @Test
    void theRoomIsTheLimitMinusTheBalanceAndNeverNegative() {
        assertEquals(10_000L, WalletMath.capacityCopper(100L));
        assertEquals(10_000L, WalletMath.roomCopper(Purse.EMPTY, 100L));
        assertEquals(50L, WalletMath.roomCopper(new Purse(99L, 50), 100L));
        assertEquals(0L, WalletMath.roomCopper(new Purse(100L), 100L));
        // A limit lowered below the balance: nothing is cut, but no room is left.
        assertEquals(0L, WalletMath.roomCopper(new Purse(5_000L), 100L));
    }

    @Test
    void aPurseTooBigForCopperHasNoRoomAndDoesNotWrap() {
        Purse huge = new Purse(Long.MAX_VALUE);
        assertThrows(ArithmeticException.class, () -> WalletMath.copperOf(huge));
        assertEquals(0L, WalletMath.roomCopper(huge, WalletLimit.DEFAULT.iron()));
        assertThrows(ArithmeticException.class, () -> huge.plus(1L));
        assertThrows(ArithmeticException.class, () -> huge.plusCopper(100L));
    }

    @Test
    void saturatedSumNeverWraps() {
        assertEquals(Long.MAX_VALUE, WalletMath.saturatedSum(Long.MAX_VALUE, 1L));
        assertEquals(7L, WalletMath.saturatedSum(3L, 4L));
    }

    @Test
    void theLargestLimitAndAFullInventoryOfCoinsStayFarBelowTheLongRange() {
        long limitCopper = WalletMath.capacityCopper(new WalletLimit(WalletLimit.MAX_GOLD).iron());
        long carried = WalletMath.coinsCopper(new long[]{64L * 41, 64L * 41, 64L * 41, 64L * 41});
        assertTrue(limitCopper > 0 && carried > 0);
        assertTrue(limitCopper < Long.MAX_VALUE / 100, "room to spare for any intermediate sum: " + limitCopper);
        WalletMath.saturatedSum(limitCopper, carried);
        assertEquals(limitCopper + carried, Math.addExact(limitCopper, carried));
    }

    @Test
    void theLimitIsValidatedInItsFile() {
        assertEquals(1_000_000_000L, WalletLimit.DEFAULT.gold());
        assertEquals(1L, parse("{\"gold\": 1}").gold());
        assertEquals(WalletLimit.MAX_GOLD, parse("{\"gold\": " + WalletLimit.MAX_GOLD + "}").gold());
        for (String bad : new String[]{"{\"gold\": 0}", "{\"gold\": -4}", "{\"gold\": " + (WalletLimit.MAX_GOLD + 1) + "}", "{}"}) {
            assertTrue(WalletLimit.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(bad)).error().isPresent(), bad);
        }
        assertEquals(100_000L, new WalletLimit(1000L).iron());
    }

    private static WalletLimit parse(String json) {
        return WalletLimit.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).getOrThrow();
    }
}
