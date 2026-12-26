package com.orijua.mitofus.feature.fishing;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * The fish a player has caught with a rod, by item id, and where. It holds no coordinates, no counts and nothing about fish not caught
 * yet. Ids the game no longer has are kept. Only {@link FishingService} writes it.
 */
public record PlayerCatchLog(Map<ResourceLocation, Entry> species) {
    public static final PlayerCatchLog EMPTY = new PlayerCatchLog(Map.of());
    /**
     * The most a log may hold, counted by {@link #size}: about 1,800 fish and area pairs with ordinary ids, far above any real game. It
     * keeps what is saved and sent to the owner well under the game's packet limits if another mod makes up fish or biomes without end.
     */
    static final int MAX_SIZE = 192 * 1024;
    /** What an entry or an area counts besides the letters of its ids. */
    private static final int ITEM_SIZE = 64;

    /** A fishing area: the dimension and the biome the bobber was in. */
    public record Area(ResourceLocation dimension, ResourceLocation biome) {
        static final Codec<Area> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ResourceLocation.CODEC.fieldOf("dimension").forGetter(Area::dimension),
                ResourceLocation.CODEC.fieldOf("biome").forGetter(Area::biome)
        ).apply(instance, Area::new));
    }

    /**
     * @param areas       where it was caught, in the order they were found
     * @param bonusEarned whether its one-time discovery XP was already paid; it can still be pending for a fish caught while the fisher could earn no XP
     */
    public record Entry(List<Area> areas, boolean bonusEarned) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Area.CODEC.listOf().optionalFieldOf("areas", List.of()).forGetter(Entry::areas),
                Codec.BOOL.optionalFieldOf("bonus_earned", false).forGetter(Entry::bonusEarned)
        ).apply(instance, Entry::new));

        public Entry {
            areas = List.copyOf(areas);
        }
    }

    /** A saved log over the limit is refused, so its original is kept aside whole ({@code PreservedAttachments}) and never sent. */
    public static final Codec<PlayerCatchLog> CODEC = RecordCodecBuilder.<PlayerCatchLog>create(instance -> instance.group(
            Codec.unboundedMap(ResourceLocation.CODEC, Entry.CODEC).optionalFieldOf("species", Map.of()).forGetter(PlayerCatchLog::species)
    ).apply(instance, PlayerCatchLog::new)).comapFlatMap(log -> log.size() <= MAX_SIZE ? DataResult.success(log)
            : DataResult.error(() -> "The catch log is too big: " + log.size()), Function.identity());

    public static final StreamCodec<ByteBuf, PlayerCatchLog> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public PlayerCatchLog {
        species = Map.copyOf(species);
    }

    /** With {@code fish} caught in {@code area}; the same instance if both were known or it no longer fits. */
    public PlayerCatchLog caught(ResourceLocation fish, Area area) {
        Entry entry = species.get(fish);
        if (entry == null) {
            return withIfItFits(fish, new Entry(List.of(area), false));
        }
        if (entry.areas().contains(area)) {
            return this;
        }
        List<Area> areas = new ArrayList<>(entry.areas());
        areas.add(area);
        return withIfItFits(fish, new Entry(areas, entry.bonusEarned()));
    }

    private PlayerCatchLog withIfItFits(ResourceLocation fish, Entry entry) {
        PlayerCatchLog next = with(fish, entry);
        return next.size() <= MAX_SIZE ? next : this;
    }

    /** How much the log holds: a fixed amount per species and area plus the letters of their ids. */
    long size() {
        long size = 0;
        for (Map.Entry<ResourceLocation, Entry> each : species.entrySet()) {
            size += ITEM_SIZE + letters(each.getKey());
            for (Area area : each.getValue().areas()) {
                size += ITEM_SIZE + letters(area.dimension()) + letters(area.biome());
            }
        }
        return size;
    }

    private static int letters(ResourceLocation id) {
        return id.getNamespace().length() + 1 + id.getPath().length();
    }

    /** Whether {@code fish} is in the log and its discovery XP has not been paid yet. */
    public boolean bonusPending(ResourceLocation fish) {
        Entry entry = species.get(fish);
        return entry != null && !entry.bonusEarned();
    }

    /** With the discovery XP of {@code fish}, which must be in the log, marked as paid for good. */
    public PlayerCatchLog withBonusEarned(ResourceLocation fish) {
        return with(fish, new Entry(species.get(fish).areas(), true));
    }

    private PlayerCatchLog with(ResourceLocation fish, Entry entry) {
        Map<ResourceLocation, Entry> copy = new HashMap<>(species);
        copy.put(fish, entry);
        return new PlayerCatchLog(copy);
    }
}
