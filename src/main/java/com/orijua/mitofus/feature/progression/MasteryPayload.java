package com.orijua.mitofus.feature.progression;

import com.orijua.mitofus.Mitofus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/** Client → server, from the Profile: make {@code profession} a mastery, in a free place or in that of {@code leaving} ({@link ProfessionService#master}). */
public record MasteryPayload(ResourceLocation profession, Optional<ResourceLocation> leaving) implements CustomPacketPayload {
    public static final Type<MasteryPayload> TYPE = new Type<>(Mitofus.id("mastery"));
    public static final StreamCodec<ByteBuf, MasteryPayload> STREAM_CODEC = StreamCodec.composite(
            ResourceLocation.STREAM_CODEC, MasteryPayload::profession,
            ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), MasteryPayload::leaving,
            MasteryPayload::new);

    @Override
    public Type<MasteryPayload> type() {
        return TYPE;
    }
}
