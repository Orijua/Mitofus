package com.orijua.mitofus.feature.economy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.config.CommodityBalance;

/**
 * How many plain goods the player sold to the general merchant on {@code day} (a server game day, {@link TradeRules#day}). One
 * record for the character: the same for every merchant and dimension. A new day starts again from nothing. A saved value out
 * of range does not decode, so it is kept aside (save.PreservedAttachments) and the sale stops instead of starting again.
 */
public record CommoditySales(long day, int units) {
    public static final CommoditySales EMPTY = new CommoditySales(0L, 0);

    public static final Codec<CommoditySales> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.validate(day -> day >= 0L ? DataResult.success(day) : DataResult.error(() -> "a negative day: " + day))
                    .fieldOf("day").forGetter(CommoditySales::day),
            Codec.intRange(0, CommodityBalance.MAX_DAILY_UNITS).fieldOf("units").forGetter(CommoditySales::units)
    ).apply(instance, CommoditySales::new));

    /** Units sold today; none if the last sale was another day. */
    public int soldOn(long today) {
        return day == today ? units : 0;
    }

    /** After selling {@code more} units today. */
    public CommoditySales add(long today, int more) {
        return new CommoditySales(today, Math.addExact(soldOn(today), more));
    }
}
