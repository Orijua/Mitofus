package com.orijua.mitofus.feature.npc;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.economy.CommodityQuote;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.Optional;

/** Server → client: the quote for the plain good in the general merchant's window {@code containerId}, and what to tell the player. */
public record MerchantStatePayload(int containerId, CommodityQuote quote, Optional<Component> message) implements CustomPacketPayload {
    public static final Type<MerchantStatePayload> TYPE = new Type<>(Mitofus.id("merchant_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MerchantStatePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MerchantStatePayload::containerId,
            CommodityQuote.STREAM_CODEC, MerchantStatePayload::quote,
            ByteBufCodecs.optional(ComponentSerialization.STREAM_CODEC), MerchantStatePayload::message,
            MerchantStatePayload::new);

    @Override
    public Type<MerchantStatePayload> type() {
        return TYPE;
    }
}
