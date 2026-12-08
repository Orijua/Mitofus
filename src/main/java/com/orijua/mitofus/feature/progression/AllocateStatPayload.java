package com.orijua.mitofus.feature.progression;

import com.orijua.mitofus.Mitofus;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

import java.util.List;

/** Client → server: apply one confirmed distribution, in StatType order. */
public record AllocateStatPayload(List<Integer> amounts) implements CustomPacketPayload {
    public static final Type<AllocateStatPayload> TYPE = new Type<>(Mitofus.id("allocate_stat"));
    public static final StreamCodec<ByteBuf, AllocateStatPayload> STREAM_CODEC =
            ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list(StatType.values().length))
                    .map(AllocateStatPayload::new, AllocateStatPayload::amounts);

    public AllocateStatPayload {
        amounts = List.copyOf(amounts);
    }

    @Override
    public Type<AllocateStatPayload> type() {
        return TYPE;
    }
}
