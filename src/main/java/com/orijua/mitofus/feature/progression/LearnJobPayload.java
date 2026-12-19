package com.orijua.mitofus.feature.progression;

import com.orijua.mitofus.Mitofus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Client → server, from an artisan's window: accept their invitation to learn a job (the server checks it, see {@link JobInvitations#learn}). */
public record LearnJobPayload(int npc, ResourceLocation job) implements CustomPacketPayload {
    public static final Type<LearnJobPayload> TYPE = new Type<>(Mitofus.id("learn_job"));
    public static final StreamCodec<ByteBuf, LearnJobPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, LearnJobPayload::npc,
            ResourceLocation.STREAM_CODEC, LearnJobPayload::job,
            LearnJobPayload::new);

    @Override
    public Type<LearnJobPayload> type() {
        return TYPE;
    }
}
