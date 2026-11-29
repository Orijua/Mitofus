package com.orijua.mitofus.feature.npc;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

/** Stateless helpers to look for, take and store items in plain {@link Container}s (barrels, chests). */
public final class ContainerItems {
    private ContainerItems() {}

    /** What is short of {@code count} of {@code ingredient} in the containers (one of its items, with the count missing), or empty. */
    static ItemStack missing(List<Container> containers, Ingredient ingredient, int count) {
        int found = 0;
        for (Container container : containers) {
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                ItemStack stack = container.getItem(slot);
                if (ingredient.test(stack)) {
                    found += stack.getCount();
                }
            }
        }
        if (found >= count) {
            return ItemStack.EMPTY;
        }
        ItemStack[] options = ingredient.getItems();
        return options.length == 0 ? new ItemStack(Items.BARRIER, count - found) : options[0].copyWithCount(count - found);
    }

    /** Takes {@code count} of {@code ingredient} from the containers; returns what was taken. */
    static List<ItemStack> take(List<Container> containers, Ingredient ingredient, int count) {
        List<ItemStack> taken = new ArrayList<>();
        int missing = count;
        for (Container container : containers) {
            for (int slot = 0; slot < container.getContainerSize() && missing > 0; slot++) {
                ItemStack stack = container.getItem(slot);
                if (ingredient.test(stack)) {
                    ItemStack removed = container.removeItem(slot, Math.min(missing, stack.getCount()));
                    missing -= removed.getCount();
                    taken.add(removed);
                }
            }
            container.setChanged();
        }
        return taken;
    }

    /**
     * Takes {@code count} of {@code material} and, if {@code handle} is not empty, one of it, from the containers. The two
     * may match the same stack. If either cannot be fully taken, nothing is taken and the result is empty.
     */
    public static List<ItemStack> reserve(List<Container> containers, Ingredient material, int count, Ingredient handle) {
        List<ItemStack> before = new ArrayList<>();
        for (Container container : containers) {
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                before.add(container.getItem(slot).copy());
            }
        }
        List<ItemStack> taken = new ArrayList<>(take(containers, material, count));
        if (!handle.isEmpty()) {
            taken.addAll(take(containers, handle, 1));
        }
        if (countOf(taken, material, count, handle)) {
            return taken;
        }
        int index = 0;
        for (Container container : containers) {
            for (int slot = 0; slot < container.getContainerSize(); slot++) {
                container.setItem(slot, before.get(index++));
            }
            container.setChanged();
        }
        return List.of();
    }

    /** Whether {@code held} can still pay for {@code count} of {@code material} plus one {@code handle} (if any). */
    public static boolean covers(List<ItemStack> held, Ingredient material, int count, Ingredient handle) {
        List<ItemStack> copies = new ArrayList<>();
        held.forEach(stack -> copies.add(stack.copy()));
        return countOf(copies, material, count, handle);
    }

    /** Consumes {@code count} of {@code material} then one {@code handle} from {@code stacks}; false if either falls short. */
    private static boolean countOf(List<ItemStack> stacks, Ingredient material, int count, Ingredient handle) {
        List<ItemStack> pool = new ArrayList<>();
        stacks.forEach(stack -> pool.add(stack.copy()));
        return consume(pool, material, count) && (handle.isEmpty() || consume(pool, handle, 1));
    }

    private static boolean consume(List<ItemStack> pool, Ingredient ingredient, int count) {
        int needed = count;
        for (ItemStack stack : pool) {
            if (needed > 0 && ingredient.test(stack)) {
                int used = Math.min(needed, stack.getCount());
                stack.shrink(used);
                needed -= used;
            }
        }
        return needed <= 0;
    }

    static boolean hasRoom(Container container) {
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            if (container.getItem(slot).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    static void put(Container container, ItemStack piece) {
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            if (container.getItem(slot).isEmpty()) {
                container.setItem(slot, piece);
                container.setChanged();
                return;
            }
        }
    }
}
