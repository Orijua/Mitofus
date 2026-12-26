package com.orijua.mitofus.feature.talent;

import com.orijua.mitofus.Mitofus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

/**
 * Server → client: a Talent Scroll was used; open the chooser with the equipped branches and the points each refund gives back.
 * {@code token} names this one use of the scroll: the answer must carry it, and it works once.
 */
public record TalentScrollChoicesPayload(int token, List<ResourceLocation> branches, List<Integer> points) implements CustomPacketPayload {
    public static final Type<TalentScrollChoicesPayload> TYPE = new Type<>(Mitofus.id("talent_scroll_choices"));
    public static final StreamCodec<ByteBuf, TalentScrollChoicesPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TalentScrollChoicesPayload::token,
            ResourceLocation.STREAM_CODEC.apply(ByteBufCodecs.list(8)), TalentScrollChoicesPayload::branches,
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(8)), TalentScrollChoicesPayload::points,
            TalentScrollChoicesPayload::new);

    public TalentScrollChoicesPayload {
        branches = List.copyOf(branches);
        points = List.copyOf(points);
    }

    @Override
    public Type<TalentScrollChoicesPayload> type() {
        return TYPE;
    }
}
