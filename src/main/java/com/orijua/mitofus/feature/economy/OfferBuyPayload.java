package com.orijua.mitofus.feature.economy;

import com.orijua.mitofus.Mitofus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.item.ItemStack;

/**
 * Client to server, from the shop tab: buy the piece at {@code position} of today's offer, having seen {@code seen} for
 * {@code seenPrice} iron. The server regenerates the offer and checks all three; an empty piece is just stale.
 */
public record OfferBuyPayload(int position, ItemStack seen, long seenPrice) implements CustomPacketPayload {
    public static final Type<OfferBuyPayload> TYPE = new Type<>(Mitofus.id("offer_buy"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OfferBuyPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, OfferBuyPayload::position,
            ItemStack.OPTIONAL_STREAM_CODEC, OfferBuyPayload::seen,
            ByteBufCodecs.VAR_LONG, OfferBuyPayload::seenPrice,
            OfferBuyPayload::new);

    @Override
    public Type<OfferBuyPayload> type() {
        return TYPE;
    }
}
