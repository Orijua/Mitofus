package com.orijua.mitofus.feature.progression;

import com.orijua.mitofus.Mitofus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → server: respec the attribute points with a Respec Scroll from the inventory (K, Profile). The server checks the scroll. */
public record PaidRespecPayload() implements CustomPacketPayload {
    public static final PaidRespecPayload INSTANCE = new PaidRespecPayload();
    public static final Type<PaidRespecPayload> TYPE = new Type<>(Mitofus.id("paid_respec"));
    public static final StreamCodec<ByteBuf, PaidRespecPayload> STREAM_CODEC = StreamCodec.unit(INSTANCE);

    @Override
    public Type<PaidRespecPayload> type() {
        return TYPE;
    }
}
