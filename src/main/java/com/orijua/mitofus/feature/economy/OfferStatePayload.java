package com.orijua.mitofus.feature.economy;

import com.orijua.mitofus.Mitofus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server to client: the state of the shop tab (today's offer and what the player bought of it). */
public record OfferStatePayload(OfferState state) implements CustomPacketPayload {
    public static final Type<OfferStatePayload> TYPE = new Type<>(Mitofus.id("offer_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OfferStatePayload> STREAM_CODEC = StreamCodec.composite(
            OfferState.STREAM_CODEC, OfferStatePayload::state,
            OfferStatePayload::new);

    @Override
    public Type<OfferStatePayload> type() {
        return TYPE;
    }
}
