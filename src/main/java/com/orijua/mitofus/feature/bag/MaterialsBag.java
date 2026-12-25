package com.orijua.mitofus.feature.bag;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.nbt.CompoundTag;

import java.util.List;

/**
 * What a character keeps in the materials bag, whichever bag item opens it. Saved with the character, never synced. The items stay as
 * they were saved until a {@link SavedBag} reads them, so one this build does not know (its mod is missing) is kept too.
 */
public record MaterialsBag(List<Entry> entries) {
    /** One stack: its slot in the window and the item as the game saves it. */
    public record Entry(int slot, CompoundTag item) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("slot").forGetter(Entry::slot),
                CompoundTag.CODEC.fieldOf("item").forGetter(Entry::item)
        ).apply(instance, Entry::new));
    }

    public static final MaterialsBag EMPTY = new MaterialsBag(List.of());

    public static final Codec<MaterialsBag> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Entry.CODEC.listOf().optionalFieldOf("entries", List.of()).forGetter(MaterialsBag::entries)
    ).apply(instance, MaterialsBag::new));

    public MaterialsBag {
        entries = List.copyOf(entries);
    }
}
