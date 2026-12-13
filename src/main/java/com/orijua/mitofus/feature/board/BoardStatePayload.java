package com.orijua.mitofus.feature.board;

import com.orijua.mitofus.Mitofus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server → client: the world's commission board state, so the client lists board commissions in the right place. */
public record BoardStatePayload(BoardState state) implements CustomPacketPayload {
    public static final Type<BoardStatePayload> TYPE = new Type<>(Mitofus.id("board_state"));
    public static final StreamCodec<ByteBuf, BoardStatePayload> STREAM_CODEC = ByteBufCodecs.idMapper(id -> BoardState.values()[id],
            BoardState::ordinal).map(BoardStatePayload::new, BoardStatePayload::state);

    @Override
    public Type<BoardStatePayload> type() {
        return TYPE;
    }
}
