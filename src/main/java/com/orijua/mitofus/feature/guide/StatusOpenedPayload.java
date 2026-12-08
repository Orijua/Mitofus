package com.orijua.mitofus.feature.guide;

import com.orijua.mitofus.Mitofus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → server: the player opened the character window with its key, so the "press K" hint can stop. */
public record StatusOpenedPayload() implements CustomPacketPayload {
    public static final StatusOpenedPayload INSTANCE = new StatusOpenedPayload();
    public static final Type<StatusOpenedPayload> TYPE = new Type<>(Mitofus.id("status_opened"));
    public static final StreamCodec<ByteBuf, StatusOpenedPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<StatusOpenedPayload> type() {
        return TYPE;
    }
}
