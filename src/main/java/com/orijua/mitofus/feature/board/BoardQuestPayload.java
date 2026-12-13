package com.orijua.mitofus.feature.board;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.quest.NpcQuestPayload;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.ByIdMap;

/** Client → server, from the commission board's window: accept, deliver to or claim one of its commissions. */
public record BoardQuestPayload(BlockPos board, ResourceLocation quest, NpcQuestPayload.Action action) implements CustomPacketPayload {
    private static final StreamCodec<ByteBuf, NpcQuestPayload.Action> ACTION_CODEC = ByteBufCodecs.idMapper(
            ByIdMap.continuous(NpcQuestPayload.Action::ordinal, NpcQuestPayload.Action.values(), ByIdMap.OutOfBoundsStrategy.CLAMP),
            NpcQuestPayload.Action::ordinal);

    public static final Type<BoardQuestPayload> TYPE = new Type<>(Mitofus.id("board_quest"));
    public static final StreamCodec<ByteBuf, BoardQuestPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, BoardQuestPayload::board,
            ResourceLocation.STREAM_CODEC, BoardQuestPayload::quest,
            ACTION_CODEC, BoardQuestPayload::action,
            BoardQuestPayload::new);

    @Override
    public Type<BoardQuestPayload> type() {
        return TYPE;
    }
}
