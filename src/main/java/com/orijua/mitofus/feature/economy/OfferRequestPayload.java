package com.orijua.mitofus.feature.economy;

import com.orijua.mitofus.Mitofus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: the shop tab was opened (or the day changed); send the current state of the offer. */
public record OfferRequestPayload() implements CustomPacketPayload {
    public static final Type<OfferRequestPayload> TYPE = new Type<>(Mitofus.id("offer_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OfferRequestPayload> STREAM_CODEC = StreamCodec.unit(new OfferRequestPayload());

    @Override
    public Type<OfferRequestPayload> type() {
        return TYPE;
    }
}
