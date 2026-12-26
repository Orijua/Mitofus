package com.orijua.mitofus.feature.talent;

import com.orijua.mitofus.Mitofus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client → server: the branch confirmed in the Talent Scroll chooser opened with {@code token}. Cancelling sends nothing. */
public record TalentScrollRefundPayload(int token, ResourceLocation branch) implements CustomPacketPayload {
    public static final Type<TalentScrollRefundPayload> TYPE = new Type<>(Mitofus.id("talent_scroll_refund"));
    public static final StreamCodec<ByteBuf, TalentScrollRefundPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TalentScrollRefundPayload::token,
            ResourceLocation.STREAM_CODEC, TalentScrollRefundPayload::branch,
            TalentScrollRefundPayload::new);

    @Override
    public Type<TalentScrollRefundPayload> type() {
        return TYPE;
    }
}
