package com.orijua.mitofus.feature.economy;

/**
 * The wallet's arithmetic in copper, the smallest coin, so a quote, a payment and what the screen shows can never disagree
 * by a carried copper. Every operation is exact (it throws instead of wrapping) and works on a purse kept under
 * {@link WalletLimit#MAX_GOLD}. Pure, no Minecraft.
 */
public final class WalletMath {
    public static final long COPPER_PER_IRON = Money.COPPER_PER_IRON;
    public static final long COPPER_PER_GOLD = COPPER_PER_IRON * Money.IRON_PER_GOLD;
    public static final long COPPER_PER_DIAMOND = COPPER_PER_GOLD * Money.GOLD_PER_DIAMOND;

    private WalletMath() {
    }

    /** What a purse holds, in copper. */
    public static long copperOf(Purse purse) {
        return Math.addExact(Math.multiplyExact(purse.iron(), COPPER_PER_IRON), purse.copper());
    }

    /** A purse of {@code copper}: the whole irons and the copper left over. */
    public static Purse purseOf(long copper) {
        long safe = Math.max(0L, copper);
        return new Purse(safe / COPPER_PER_IRON, (int) (safe % COPPER_PER_IRON));
    }

    /** The most copper a purse can hold under a limit in iron: exactly the limit, so a full purse has no copper left over. */
    public static long capacityCopper(long limitIron) {
        return Math.multiplyExact(limitIron, COPPER_PER_IRON);
    }

    /** How much more copper the purse accepts; 0 when it is full or already above a limit lowered later. */
    public static long roomCopper(Purse purse, long limitIron) {
        try {
            return Math.max(0L, capacityCopper(limitIron) - copperOf(purse));
        } catch (ArithmeticException e) {
            // A purse too big to count in copper (an imported save) is far above any limit: no room.
            return 0L;
        }
    }

    /** The value of the coins carried, in copper: [diamond, gold, iron, copper] counts. */
    /**
     * Everything in copper without any range limit: used to decide whether a credit really landed, where a saturated
     * figure could not tell a balance from the same balance plus the credit.
     */
    public static java.math.BigInteger exactCopper(Purse purse, long[] coins) {
        java.math.BigInteger total = java.math.BigInteger.valueOf(purse.iron()).multiply(java.math.BigInteger.valueOf(COPPER_PER_IRON))
                .add(java.math.BigInteger.valueOf(purse.copper()));
        long[] values = {COPPER_PER_DIAMOND, COPPER_PER_GOLD, COPPER_PER_IRON, 1L};
        for (int i = 0; i < 4; i++) {
            total = total.add(java.math.BigInteger.valueOf(coins[i]).multiply(java.math.BigInteger.valueOf(values[i])));
        }
        return total;
    }

    public static long coinsCopper(long[] coins) {
        return Math.addExact(Math.addExact(Math.multiplyExact(coins[0], COPPER_PER_DIAMOND), Math.multiplyExact(coins[1], COPPER_PER_GOLD)),
                Math.addExact(Math.multiplyExact(coins[2], COPPER_PER_IRON), coins[3]));
    }

    /** The fewest coins worth {@code copper}: [diamond, gold, iron, copper]. */
    public static long[] coinsOf(long copper) {
        long left = Math.max(0L, copper);
        long diamond = left / COPPER_PER_DIAMOND;
        left %= COPPER_PER_DIAMOND;
        long gold = left / COPPER_PER_GOLD;
        left %= COPPER_PER_GOLD;
        return new long[]{diamond, gold, left / COPPER_PER_IRON, left % COPPER_PER_IRON};
    }

    /** {@code a + b}, or {@link Long#MAX_VALUE} if it would not fit: for what the screen shows, never for a payment. */
    public static long saturatedSum(long a, long b) {
        long sum = a + b;
        return ((a ^ sum) & (b ^ sum)) < 0 ? Long.MAX_VALUE : sum;
    }

    /** The whole iron in {@code copper}. */
    public static long ironOf(long copper) {
        return Math.max(0L, copper) / COPPER_PER_IRON;
    }
}
