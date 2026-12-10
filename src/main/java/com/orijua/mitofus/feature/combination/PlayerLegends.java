package com.orijua.mitofus.feature.combination;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What a player has earned of each final class: its talents (by combination id, the talent ids) and whether they are legendary
 * in it. Never lost: a branch change only puts them to sleep (see {@link LegendService}).
 */
public record PlayerLegends(Map<ResourceLocation, List<String>> talents, List<ResourceLocation> legendary) {
    public static final PlayerLegends EMPTY = new PlayerLegends(Map.of(), List.of());

    public static final Codec<PlayerLegends> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(ResourceLocation.CODEC, Codec.STRING.listOf()).optionalFieldOf("talents", Map.of()).forGetter(PlayerLegends::talents),
            ResourceLocation.CODEC.listOf().optionalFieldOf("legendary", List.of()).forGetter(PlayerLegends::legendary)
    ).apply(instance, PlayerLegends::new));

    public static final StreamCodec<ByteBuf, PlayerLegends> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public List<String> talentsOf(ResourceLocation combination) {
        return talents.getOrDefault(combination, List.of());
    }

    public boolean owns(ResourceLocation combination, String talent) {
        return talentsOf(combination).contains(talent);
    }

    public boolean isLegendary(ResourceLocation combination) {
        return legendary.contains(combination);
    }

    /** With {@code talent} of {@code combination} added; the same instance if it was already owned. */
    public PlayerLegends withTalent(ResourceLocation combination, String talent) {
        if (owns(combination, talent)) {
            return this;
        }
        Map<ResourceLocation, List<String>> map = new HashMap<>(talents);
        List<String> owned = new ArrayList<>(talentsOf(combination));
        owned.add(talent);
        map.put(combination, List.copyOf(owned));
        return new PlayerLegends(Map.copyOf(map), legendary);
    }

    public PlayerLegends withLegendary(ResourceLocation combination) {
        if (isLegendary(combination)) {
            return this;
        }
        List<ResourceLocation> list = new ArrayList<>(legendary);
        list.add(combination);
        return new PlayerLegends(talents, List.copyOf(list));
    }
}
