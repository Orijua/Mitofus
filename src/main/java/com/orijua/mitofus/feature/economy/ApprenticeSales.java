package com.orijua.mitofus.feature.economy;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The iron a player has earned on {@code day} from pieces their apprentices forged. A sale that would pass the daily limit is
 * refused (#113), so scaling apprentices never makes unlimited money. A new day starts again from nothing.
 */
public record ApprenticeSales(long day, long iron) {
    public static final ApprenticeSales EMPTY = new ApprenticeSales(0L, 0L);

    public static final Codec<ApprenticeSales> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.fieldOf("day").forGetter(ApprenticeSales::day),
            Codec.LONG.fieldOf("iron").forGetter(ApprenticeSales::iron)
    ).apply(instance, ApprenticeSales::new));

    public static final StreamCodec<ByteBuf, ApprenticeSales> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_LONG, ApprenticeSales::day,
            ByteBufCodecs.VAR_LONG, ApprenticeSales::iron,
            ApprenticeSales::new);

    /** Iron earned today; nothing if the last sale was another day. */
    public long earnedOn(long today) {
        return day == today ? Math.max(0L, iron) : 0L;
    }

    /** Whether a sale of {@code price} iron still fits today under {@code capIron}. */
    public boolean fits(long today, long price, long capIron) {
        return earnedOn(today) + price <= capIron;
    }

    /** After a sale of {@code price} iron today. */
    public ApprenticeSales add(long today, long price) {
        return new ApprenticeSales(today, earnedOn(today) + Math.max(0L, price));
    }
}
