package com.orijua.mitofus.feature.mob;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/**
 * A hostile mob's level, whether it is an elite, and the element it took where it spawned (#403; none = neutral). Level 0
 * ({@link #NONE}) means the mob was never leveled.
 */
public record MobLevel(int level, boolean elite, Optional<ResourceLocation> element) {
    public static final MobLevel NONE = new MobLevel(0, false);

    public MobLevel(int level, boolean elite) {
        this(level, elite, Optional.empty());
    }

    public static final Codec<MobLevel> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("level").forGetter(MobLevel::level),
            Codec.BOOL.optionalFieldOf("elite", false).forGetter(MobLevel::elite),
            ResourceLocation.CODEC.optionalFieldOf("element").forGetter(MobLevel::element)
    ).apply(instance, MobLevel::new));

    public static final StreamCodec<ByteBuf, MobLevel> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MobLevel::level,
            ByteBufCodecs.BOOL, MobLevel::elite,
            ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), MobLevel::element,
            MobLevel::new);

    public boolean isLeveled() {
        return level > 0;
    }

    public MobLevel withElement(Optional<ResourceLocation> element) {
        return new MobLevel(level, elite, element);
    }
}
