package com.orijua.mitofus.feature.bag;

import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * How many slots of a bag hold something, for its tooltip. It counts slots, not room: a material may still fit on a stack that is not full.
 *
 * @param used        slots that take items and hold a stack, full or not
 * @param capacity    slots that take items
 * @param takeOutOnly stacks in rows that only give back what they hold
 */
public record BagOccupancy(int used, int capacity, int takeOutOnly) {
    /** Empty when something in the bag cannot be shown: a count without it would be wrong. */
    public static Optional<BagOccupancy> of(BagContents contents) {
        if (!contents.kept().isEmpty()) {
            return Optional.empty();
        }
        int used = contents.shown().headMap(contents.openSlots()).size();
        return Optional.of(new BagOccupancy(used, contents.openSlots(), contents.shown().size() - used));
    }

    public int free() {
        return capacity - used;
    }

    /** The tooltip's lines for a bag of {@code capacity} slots; {@code contents} is null when the server has not said what it holds. */
    public static List<Component> lines(@Nullable BagContents contents, int capacity) {
        Optional<BagOccupancy> known = contents == null ? Optional.empty() : of(contents);
        if (known.isEmpty()) {
            return List.of(Component.translatable("tooltip.mitofus.materials_bag.slots_unknown", capacity));
        }
        BagOccupancy slots = known.get();
        List<Component> lines = new ArrayList<>();
        lines.add(slots.free() == 1
                ? Component.translatable("tooltip.mitofus.materials_bag.slots_one_empty", slots.used(), slots.capacity())
                : Component.translatable("tooltip.mitofus.materials_bag.slots", slots.used(), slots.capacity(), slots.free()));
        if (slots.takeOutOnly() == 1) {
            lines.add(Component.translatable("tooltip.mitofus.materials_bag.take_out_only_one"));
        } else if (slots.takeOutOnly() > 1) {
            lines.add(Component.translatable("tooltip.mitofus.materials_bag.take_out_only", slots.takeOutOnly()));
        }
        return lines;
    }
}
