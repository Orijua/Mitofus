package com.orijua.mitofus.feature.economy;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;

/**
 * What the general merchant pays a player for plain goods right now, as the server says it. The window shows it and an order
 * sends it back: the sale only goes through if the server's quote is still exactly this one.
 *
 * @param item       the only item accepted
 * @param unitCopper copper for each one
 * @param dailyUnits the most a player can sell in a game day
 * @param soldToday  what this player already sold today
 * @param day        the server game day of the quote
 */
public record CommodityQuote(Item item, int unitCopper, int dailyUnits, int soldToday, long day) {
    public static final StreamCodec<RegistryFriendlyByteBuf, CommodityQuote> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.registry(Registries.ITEM), CommodityQuote::item,
            ByteBufCodecs.VAR_INT, CommodityQuote::unitCopper,
            ByteBufCodecs.VAR_INT, CommodityQuote::dailyUnits,
            ByteBufCodecs.VAR_INT, CommodityQuote::soldToday,
            ByteBufCodecs.VAR_LONG, CommodityQuote::day,
            CommodityQuote::new);

    /** How many more can be sold today (0 also when a reload lowered the limit under what was sold). */
    public int remaining() {
        return Math.max(0, dailyUnits - soldToday);
    }

    /** What {@code units} pay, in copper. */
    public long payout(int units) {
        return Math.multiplyExact((long) units, unitCopper);
    }
}
