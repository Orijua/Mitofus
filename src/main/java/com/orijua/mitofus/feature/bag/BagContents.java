package com.orijua.mitofus.feature.bag;

import com.orijua.mitofus.core.config.MaterialsBagBalance;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * The saved entries of one bag, read into the slots of its window.
 *
 * @param slots     as many as the data says, or more if there is something further down: those rows only give back what they hold
 * @param openSlots the first slots, which take items
 * @param shown     the stacks by slot
 * @param kept      what cannot be shown (an item not fully known, a slot out of the window or already taken)
 */
public record BagContents(int slots, int openSlots, SortedMap<Integer, ItemStack> shown, List<MaterialsBag.Entry> kept) {
    private static final int MAX_SLOTS = MaterialsBagBalance.MAX_ROWS * 9;

    public static BagContents read(HolderLookup.Provider registries, List<MaterialsBag.Entry> entries) {
        TreeMap<Integer, ItemStack> shown = new TreeMap<>();
        List<MaterialsBag.Entry> kept = new ArrayList<>();
        for (MaterialsBag.Entry entry : entries) {
            ItemStack stack = entry.slot() < 0 || entry.slot() >= MAX_SLOTS || shown.containsKey(entry.slot()) ? ItemStack.EMPTY
                    : read(registries, entry.item());
            if (stack.isEmpty()) {
                kept.add(entry);
            } else {
                shown.put(entry.slot(), stack);
            }
        }
        int openRows = MaterialsBagBalance.current().rows();
        int rows = Math.max(openRows, shown.isEmpty() ? 0 : shown.lastKey() / 9 + 1);
        return new BagContents(rows * 9, openRows * 9, shown, kept);
    }

    /** The stack, or an empty one unless all of it can be read: the game's own reading drops what it does not know, and saving would lose it. */
    private static ItemStack read(HolderLookup.Provider registries, CompoundTag item) {
        ItemStack stack = ItemStack.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), item).result().orElse(ItemStack.EMPTY);
        // A count out of range is read as 1.
        return item.contains("count") && item.getInt("count") != stack.getCount() ? ItemStack.EMPTY : stack;
    }
}
