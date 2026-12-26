package com.orijua.mitofus.feature.woodcutting;

import com.orijua.mitofus.Mitofus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Client → server: the player struck now, for strike {@code strike} (from 0) of the cut {@code round} the server started. It carries no
 * time and no score: the server scores it by when it arrives.
 */
public record CutStrikePayload(int round, int strike) implements CustomPacketPayload {
    public static final Type<CutStrikePayload> TYPE = new Type<>(Mitofus.id("cut_strike"));
    public static final StreamCodec<ByteBuf, CutStrikePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, CutStrikePayload::round,
            ByteBufCodecs.VAR_INT, CutStrikePayload::strike,
            CutStrikePayload::new);

    @Override
    public Type<CutStrikePayload> type() {
        return TYPE;
    }
}
