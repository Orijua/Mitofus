package com.orijua.mitofus.feature.equipment;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.progression.StatType;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Minimum level and stats needed to fight with an item, e.g. {"level": 3, "stats": {"strength": 5}}. */
public record EquipRequirements(int level, Map<StatType, Integer> stats) {
    public static final Codec<EquipRequirements> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(1, 1000).optionalFieldOf("level", 1).forGetter(EquipRequirements::level),
            Codec.unboundedMap(StatType.CODEC, Codec.INT).optionalFieldOf("stats", Map.of()).forGetter(EquipRequirements::stats)
    ).apply(instance, EquipRequirements::new));

    public static final StreamCodec<ByteBuf, EquipRequirements> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public boolean metBy(PlayerStats player) {
        return player.level() >= level
                && stats.entrySet().stream().allMatch(e -> player.get(e.getKey()) >= e.getValue());
    }

    /** One thing the piece asks for next to what the player has of it. {@code stat} is empty for the level. */
    public record Row(Optional<StatType> stat, int current, int needed) {
        public boolean met() {
            return current >= needed;
        }

        /** How much the player lacks, 0 if nothing. */
        public int missing() {
            return Math.max(0, needed - current);
        }
    }

    /** Everything asked for against {@code player}, in the order players read it: the level, then each stat in the order of {@link StatType}. */
    public List<Row> rows(PlayerStats player) {
        List<Row> rows = new ArrayList<>();
        rows.add(new Row(Optional.empty(), player.level(), level));
        for (StatType stat : StatType.values()) {
            Integer needed = stats.get(stat);
            if (needed != null) {
                rows.add(new Row(Optional.of(stat), player.get(stat), needed));
            }
        }
        return rows;
    }

    /** The first row {@code player} does not meet, if any: empty exactly when {@link #metBy}. */
    public Optional<Row> firstUnmet(PlayerStats player) {
        return rows(player).stream().filter(row -> !row.met()).findFirst();
    }
}
