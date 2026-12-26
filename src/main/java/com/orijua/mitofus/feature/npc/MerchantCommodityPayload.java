package com.orijua.mitofus.feature.npc;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.economy.CommodityQuote;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client → server, from the general merchant's open window {@code containerId}: sell {@code units} at the quote the player
 * {@code seen}. {@code saleId} comes from the same counter as every other sale (economy.SaleRequests).
 */
public record MerchantCommodityPayload(int containerId, long saleId, int units, CommodityQuote seen) implements CustomPacketPayload {
    public static final Type<MerchantCommodityPayload> TYPE = new Type<>(Mitofus.id("merchant_commodity"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MerchantCommodityPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MerchantCommodityPayload::containerId,
            ByteBufCodecs.VAR_LONG, MerchantCommodityPayload::saleId,
            ByteBufCodecs.VAR_INT, MerchantCommodityPayload::units,
            CommodityQuote.STREAM_CODEC, MerchantCommodityPayload::seen,
            MerchantCommodityPayload::new);

    @Override
    public Type<MerchantCommodityPayload> type() {
        return TYPE;
    }
}
