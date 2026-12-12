package com.orijua.mitofus.feature.mob;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.Optional;

/**
 * What players see of a boss's element: its element type and its phase (from 1), all the client needs to draw the
 * boss's elemental aura (see {@code ElementVfx#bossAura}). A boss with no element keeps {@link #NONE}.
 */
public record BossLook(Optional<ResourceLocation> element, int phase) {
    public static final BossLook NONE = new BossLook(Optional.empty(), 0);

    public static final Codec<BossLook> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.optionalFieldOf("element").forGetter(BossLook::element),
            Codec.intRange(0, 255).optionalFieldOf("phase", 0).forGetter(BossLook::phase)
    ).apply(instance, BossLook::new));

    public static final StreamCodec<ByteBuf, BossLook> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(ResourceLocation.STREAM_CODEC), BossLook::element,
            ByteBufCodecs.VAR_INT, BossLook::phase,
            BossLook::new);

    /** What a boss should show now: its element and phase, or nothing for a boss with no element. */
    public static BossLook of(BossMob boss) {
        return boss.element().map(element -> new BossLook(Optional.of(element), Math.max(1, boss.phase()))).orElse(NONE);
    }
}
