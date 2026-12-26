package com.orijua.mitofus.feature.bag;

import com.orijua.mitofus.Mitofus;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** The slots of the materials bag. The client has this one, only to know what fits where; the server's is a {@link SavedBag}. */
class BagContainer extends SimpleContainer {
    /** The profession materials the bag takes. What leaves the tag can still be taken out. */
    static final TagKey<Item> MATERIALS = TagKey.create(Registries.ITEM, Mitofus.id("bag_materials"));

    private final int openSlots;

    /** @param openSlots the first slots, which take items; the others only give back what is in them */
    BagContainer(int slots, int openSlots) {
        super(slots);
        this.openSlots = openSlots;
    }

    int openSlots() {
        return openSlots;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack stack) {
        return slot < openSlots && stack.is(MATERIALS);
    }
}
