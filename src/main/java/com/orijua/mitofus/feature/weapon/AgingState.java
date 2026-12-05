package com.orijua.mitofus.feature.weapon;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * How far an aging piece (Riverbank Falcata, Riverbank Harness) has gone: blows given or taken, and whether it was
 * waxed with a honeycomb, which freezes its stage. The stage thresholds are in the item's signature JSON.
 */
public record AgingState(int hits, boolean waxed) {
    public static final AgingState NEW = new AgingState(0, false);
    /** Counting stops here; far above any threshold. */
    public static final int MAX_HITS = 1_000_000;

    public static final Codec<AgingState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(0, MAX_HITS).optionalFieldOf("hits", 0).forGetter(AgingState::hits),
            Codec.BOOL.optionalFieldOf("waxed", false).forGetter(AgingState::waxed)
    ).apply(instance, AgingState::new));

    public static final StreamCodec<ByteBuf, AgingState> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, AgingState::hits,
            ByteBufCodecs.BOOL, AgingState::waxed,
            AgingState::new);

    /** One more blow, unless waxed. */
    public AgingState hit() {
        return waxed ? this : new AgingState(Math.min(MAX_HITS, hits + 1), false);
    }

    public AgingState wax() {
        return new AgingState(hits, true);
    }
}
