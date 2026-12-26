package com.orijua.mitofus.feature.npc;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.economy.TradeSellPayload;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → server, from the general merchant's open window {@code containerId}: the same sale order the Trade tab sends. */
public record MerchantGearPayload(int containerId, TradeSellPayload order) implements CustomPacketPayload {
    public static final Type<MerchantGearPayload> TYPE = new Type<>(Mitofus.id("merchant_gear"));
    public static final StreamCodec<RegistryFriendlyByteBuf, MerchantGearPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MerchantGearPayload::containerId,
            TradeSellPayload.STREAM_CODEC, MerchantGearPayload::order,
            MerchantGearPayload::new);

    @Override
    public Type<MerchantGearPayload> type() {
        return TYPE;
    }
}
