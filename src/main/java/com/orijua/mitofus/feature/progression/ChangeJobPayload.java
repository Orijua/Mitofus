package com.orijua.mitofus.feature.progression;

import com.orijua.mitofus.Mitofus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client → server: change the job from the Profile (the server checks it and takes the price). */
public record ChangeJobPayload(ResourceLocation job) implements CustomPacketPayload {
    public static final Type<ChangeJobPayload> TYPE = new Type<>(Mitofus.id("change_job"));
    public static final StreamCodec<ByteBuf, ChangeJobPayload> STREAM_CODEC =
            ResourceLocation.STREAM_CODEC.map(ChangeJobPayload::new, ChangeJobPayload::job);

    @Override
    public Type<ChangeJobPayload> type() {
        return TYPE;
    }
}
