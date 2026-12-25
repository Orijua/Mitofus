package com.orijua.mitofus.feature.progression;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.HashMap;
import java.util.Map;

/**
 * The jobs a player has learned for good and the XP earned in each, by job id: a job is learned when it has an entry, even at 0 XP.
 * It is apart from the current job ({@link PlayerClasses#job}), so changing jobs loses nothing. Only {@link ProfessionService} writes
 * it. Ids the data no longer has are kept. The blacksmith is not here: its XP stays in {@link PlayerStats#smithingXp}.
 */
public record PlayerProfessions(Map<ResourceLocation, Integer> xp) {
    public static final PlayerProfessions EMPTY = new PlayerProfessions(Map.of());

    public static final Codec<PlayerProfessions> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(ResourceLocation.CODEC, Codec.intRange(0, Integer.MAX_VALUE)).optionalFieldOf("xp", Map.of())
                    .forGetter(PlayerProfessions::xp)
    ).apply(instance, PlayerProfessions::new));

    public static final StreamCodec<ByteBuf, PlayerProfessions> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public PlayerProfessions {
        xp = Map.copyOf(xp);
    }

    public boolean learned(ResourceLocation job) {
        return xp.containsKey(job);
    }

    /** Learned with no XP yet; the same instance if it was learned already. */
    public PlayerProfessions learn(ResourceLocation job) {
        return learned(job) ? this : with(job, 0);
    }

    /** {@code amount} more XP in a learned job, never past {@link Integer#MAX_VALUE}; the same instance if not learned or nothing to add. */
    public PlayerProfessions addXp(ResourceLocation job, int amount) {
        if (!learned(job) || amount <= 0) {
            return this;
        }
        return with(job, (int) Math.min(Integer.MAX_VALUE, (long) xp.get(job) + amount));
    }

    private PlayerProfessions with(ResourceLocation job, int value) {
        Map<ResourceLocation, Integer> copy = new HashMap<>(xp);
        copy.put(job, value);
        return new PlayerProfessions(copy);
    }
}
