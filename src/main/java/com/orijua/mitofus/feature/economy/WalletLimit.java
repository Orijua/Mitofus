package com.orijua.mitofus.feature.economy;

import com.mojang.serialization.Codec;

/**
 * The most the purse can hold, as written in data/&lt;namespace&gt;/mitofus/wallet_limit/purse.json. The range keeps every
 * sum of the wallet far below {@link Long#MAX_VALUE}: the limit in copper and a full inventory of coins fit with room to spare.
 * A balance above a limit lowered later is never cut; only new money is turned away (or handed over as coins).
 */
public record WalletLimit(long gold) {
    /** The largest limit a file may ask for: 10^12 gold is 10^16 copper. */
    public static final long MAX_GOLD = 1_000_000_000_000L;
    /** A very generous default: 10^9 gold. Used while no datapack file is loaded. */
    public static final WalletLimit DEFAULT = new WalletLimit(1_000_000_000L);

    public static final Codec<WalletLimit> CODEC = Codec.LONG.validate(gold -> gold >= 1L && gold <= MAX_GOLD
                    ? com.mojang.serialization.DataResult.success(gold)
                    : com.mojang.serialization.DataResult.error(() -> "gold must be between 1 and " + MAX_GOLD + ": " + gold))
            .fieldOf("gold")
            .xmap(WalletLimit::new, WalletLimit::gold).codec();

    /** The most iron the purse accepts. */
    public long iron() {
        return gold * Money.IRON_PER_GOLD;
    }
}
