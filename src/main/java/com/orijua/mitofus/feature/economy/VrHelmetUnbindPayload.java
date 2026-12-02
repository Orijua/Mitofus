package com.orijua.mitofus.feature.economy;

import com.orijua.mitofus.Mitofus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client to server: the player confirmed unbinding the bound VR helmet in {@code offHand ? off : main} hand. The server checks everything again. */
public record VrHelmetUnbindPayload(boolean offHand) implements CustomPacketPayload {
    public static final Type<VrHelmetUnbindPayload> TYPE = new Type<>(Mitofus.id("vrhelmet_unbind"));
    public static final StreamCodec<RegistryFriendlyByteBuf, VrHelmetUnbindPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, VrHelmetUnbindPayload::offHand,
            VrHelmetUnbindPayload::new);

    @Override
    public Type<VrHelmetUnbindPayload> type() {
        return TYPE;
    }
}
