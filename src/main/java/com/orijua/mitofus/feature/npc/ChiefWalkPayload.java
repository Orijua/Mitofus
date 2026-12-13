package com.orijua.mitofus.feature.npc;

import com.orijua.mitofus.Mitofus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Client → server, from the chief's window: "Show me around" (see {@link ChiefWalk}). */
public record ChiefWalkPayload(int npc) implements CustomPacketPayload {
    public static final Type<ChiefWalkPayload> TYPE = new Type<>(Mitofus.id("chief_walk"));
    public static final StreamCodec<ByteBuf, ChiefWalkPayload> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(ChiefWalkPayload::new, ChiefWalkPayload::npc);

    @Override
    public Type<ChiefWalkPayload> type() {
        return TYPE;
    }
}
