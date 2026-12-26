package com.orijua.mitofus.feature.bag;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.DyeColor;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * What a character keeps in their materials bags: one store for each color, whichever bag item of that color opens it. Saved with the
 * character and synced to its owner, who sees it on the item. The items stay as they were saved until they are read
 * ({@link BagContents}), so one this build does not know (its mod is missing) is kept too.
 *
 * @param contents only the colors that hold something
 */
public record MaterialsBag(Map<DyeColor, List<Entry>> contents) {
    /** One stack: its slot in the window and the item as the game saves it. */
    public record Entry(int slot, CompoundTag item) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("slot").forGetter(Entry::slot),
                CompoundTag.CODEC.fieldOf("item").forGetter(Entry::item)
        ).apply(instance, Entry::new));
    }

    /** The color of a bag item that has none of its own. Its contents are the saved {@code entries}; {@code dyed} has the other colors. */
    public static final DyeColor DEFAULT = DyeColor.BLUE;

    public static final MaterialsBag EMPTY = new MaterialsBag(Map.of());

    public static final Codec<MaterialsBag> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Entry.CODEC.listOf().optionalFieldOf("entries", List.of()).forGetter(bag -> bag.of(DEFAULT)),
            Codec.unboundedMap(DyeColor.CODEC, Entry.CODEC.listOf()).optionalFieldOf("dyed", Map.of()).forGetter(MaterialsBag::dyed)
    ).apply(instance, MaterialsBag::load));

    public static final StreamCodec<ByteBuf, MaterialsBag> STREAM_CODEC = ByteBufCodecs.fromCodecTrusted(CODEC);

    public MaterialsBag {
        EnumMap<DyeColor, List<Entry>> filled = new EnumMap<>(DyeColor.class);
        contents.forEach((color, entries) -> {
            if (!entries.isEmpty()) {
                filled.put(color, List.copyOf(entries));
            }
        });
        contents = Collections.unmodifiableMap(filled);
    }

    private static MaterialsBag load(List<Entry> undyed, Map<DyeColor, List<Entry>> dyed) {
        return new MaterialsBag(dyed).with(DEFAULT, Stream.concat(undyed.stream(), dyed.getOrDefault(DEFAULT, List.of()).stream()).toList());
    }

    private Map<DyeColor, List<Entry>> dyed() {
        return with(DEFAULT, List.of()).contents;
    }

    /** What the bags of that color hold. The same list for as long as nothing changes it. */
    public List<Entry> of(DyeColor color) {
        return contents.getOrDefault(color, List.of());
    }

    /** The same with {@code entries} in the bags of that color; the other colors are not touched. */
    public MaterialsBag with(DyeColor color, List<Entry> entries) {
        Map<DyeColor, List<Entry>> changed = new EnumMap<>(DyeColor.class);
        changed.putAll(contents);
        changed.put(color, entries);
        return new MaterialsBag(changed);
    }
}
