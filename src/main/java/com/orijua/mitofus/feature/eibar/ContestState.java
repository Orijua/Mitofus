package com.orijua.mitofus.feature.eibar;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * One player's contest against Mencia: when it began (game time; {@link #NOT_STARTED} while not competing) and the
 * score she rolled for it (kept hidden until the end). A lost contest can be tried again at once. Old saves keep a
 * "lost_day", which is no longer read.
 */
public record ContestState(long startedAt, int rivalScore) {
    public static final long NOT_STARTED = Long.MIN_VALUE;
    public static final ContestState NONE = new ContestState(NOT_STARTED, 0);

    public static final Codec<ContestState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.fieldOf("started_at").forGetter(ContestState::startedAt),
            Codec.INT.fieldOf("rival_score").forGetter(ContestState::rivalScore)
    ).apply(instance, ContestState::new));
    public static final StreamCodec<ByteBuf, ContestState> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, ContestState::startedAt,
            ByteBufCodecs.VAR_INT, ContestState::rivalScore,
            ContestState::new);

    public boolean running() {
        return startedAt != NOT_STARTED;
    }

    public ContestState start(long now, int rival) {
        return new ContestState(now, rival);
    }
}
