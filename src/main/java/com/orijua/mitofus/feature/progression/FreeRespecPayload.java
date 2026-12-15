package com.orijua.mitofus.feature.progression;

import com.orijua.mitofus.Mitofus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → server: use the one free attribute respec (K, Profile). The server checks that it is still available. */
public record FreeRespecPayload() implements CustomPacketPayload {
    public static final FreeRespecPayload INSTANCE = new FreeRespecPayload();
    public static final Type<FreeRespecPayload> TYPE = new Type<>(Mitofus.id("free_respec"));
    public static final StreamCodec<ByteBuf, FreeRespecPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<FreeRespecPayload> type() {
        return TYPE;
    }
}
