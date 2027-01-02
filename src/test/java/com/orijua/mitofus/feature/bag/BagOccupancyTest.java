package com.orijua.mitofus.feature.bag;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The count of the bag's tooltip. Reading real items, and what reaches the client, are in the game tests (MaterialsBagTests). */
class BagOccupancyTest {
    /** A bag with a stack in each of {@code slots}: only where they are matters to the count, so they are not real items. */
    private static BagContents bag(int openSlots, List<MaterialsBag.Entry> kept, int... slots) {
        TreeMap<Integer, ItemStack> shown = new TreeMap<>();
        IntStream.of(slots).forEach(slot -> shown.put(slot, null));
        return new BagContents(54, openSlots, shown, kept);
    }

    @ParameterizedTest
    @ValueSource(ints = {9, 18, 54})
    void countsFromEmptyToFull(int capacity) {
        assertEquals(Optional.of(new BagOccupancy(0, capacity, 0)), BagOccupancy.of(bag(capacity, List.of())));
        BagOccupancy ends = BagOccupancy.of(bag(capacity, List.of(), 0, capacity - 1)).orElseThrow();
        assertEquals(new BagOccupancy(2, capacity, 0), ends);
        assertEquals(capacity - 2, ends.free());
        BagOccupancy full = BagOccupancy.of(bag(capacity, List.of(), IntStream.range(0, capacity).toArray())).orElseThrow();
        assertEquals(new BagOccupancy(capacity, capacity, 0), full);
        assertEquals(0, full.free());
    }

    @Test
    void rowsThatOnlyGiveBackAreCountedApart() {
        assertEquals(Optional.of(new BagOccupancy(7, 9, 2)), BagOccupancy.of(bag(9, List.of(), 0, 1, 2, 3, 4, 5, 6, 9, 17)));
    }

    @Test
    void anEntryThatCannotBeShownLeavesNoCount() {
        List<MaterialsBag.Entry> kept = List.of(new MaterialsBag.Entry(3, new CompoundTag()));
        assertEquals(Optional.empty(), BagOccupancy.of(bag(18, kept, 0, 1)));
        assertEquals(Optional.empty(), BagOccupancy.of(bag(18, kept)));
    }

    @Test
    void theItemsAreReadAgainWhenAnythingTheyComeFromChanges() {
        UUID owner = new UUID(0, 1);
        List<MaterialsBag.Entry> entries = List.of(new MaterialsBag.Entry(0, new CompoundTag()));
        BagPreviewKey key = new BagPreviewKey(owner, DyeColor.BLUE, 2, entries);
        assertTrue(key.matches(new UUID(0, 1), DyeColor.BLUE, 2, entries));
        assertFalse(key.matches(new UUID(0, 2), DyeColor.BLUE, 2, entries), "another character");
        assertFalse(key.matches(owner, DyeColor.RED, 2, entries), "another color");
        assertFalse(key.matches(owner, DyeColor.BLUE, 1, entries), "another size");
        assertFalse(key.matches(owner, DyeColor.BLUE, 2, List.of(new MaterialsBag.Entry(0, new CompoundTag()))), "sent again");
    }
}
