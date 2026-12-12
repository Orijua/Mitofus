package com.orijua.mitofus.feature.eibar;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * One player's contest against Mencia: when it began (game time; {@link #NOT_STARTED} while not competing), the
 * score she rolled for it (kept hidden until the end), and the game time from which the player can try again after
 * losing ({@link #ANY_TIME} if they never lost). Old saves keep a "lost_day", which is no longer read.
 */
public record ContestState(long startedAt, int rivalScore, long rematchAt) {
    public static final long NOT_STARTED = Long.MIN_VALUE;
    public static final long ANY_TIME = Long.MIN_VALUE;
    public static final ContestState NONE = new ContestState(NOT_STARTED, 0, ANY_TIME);

    public static final Codec<ContestState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.fieldOf("started_at").forGetter(ContestState::startedAt),
            Codec.INT.fieldOf("rival_score").forGetter(ContestState::rivalScore),
            Codec.LONG.optionalFieldOf("rematch_at", ANY_TIME).forGetter(ContestState::rematchAt)
    ).apply(instance, ContestState::new));
    public static final StreamCodec<ByteBuf, ContestState> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, ContestState::startedAt,
            ByteBufCodecs.VAR_INT, ContestState::rivalScore,
            ByteBufCodecs.VAR_LONG, ContestState::rematchAt,
            ContestState::new);

    public boolean running() {
        return startedAt != NOT_STARTED;
    }

    public ContestState start(long now, int rival) {
        return new ContestState(now, rival, rematchAt);
    }

    /** The contest is over and lost; the rematch can start from {@code rematchAt} (game time). */
    public ContestState lost(long rematchAt) {
        return new ContestState(NOT_STARTED, 0, rematchAt);
    }
}
