package com.orijua.mitofus.feature.bag;

import com.orijua.mitofus.core.config.MaterialsBagBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * A character's {@link MaterialsBag} opened on the server: every change is saved at once. Once the saved bag is changed by anything else,
 * this one is obsolete: it saves nothing more and its window closes, so the same items are never in two places.
 */
final class SavedBag extends BagContainer {
    private static final int MAX_SLOTS = MaterialsBagBalance.MAX_ROWS * 9;

    private final ServerPlayer player;
    /** What cannot be shown (an item not fully known, a slot out of the window or already taken): saved again as it was. */
    private final List<MaterialsBag.Entry> kept;
    /** The saved bag as this one last read or wrote it. */
    private MaterialsBag last;

    private SavedBag(ServerPlayer player, int slots, int openSlots, MaterialsBag saved, Map<Integer, ItemStack> shown, List<MaterialsBag.Entry> kept) {
        super(slots, openSlots);
        this.player = player;
        this.kept = kept;
        this.last = saved;
        // Not through setItem, which would cut a stack that is bigger than its item allows today.
        shown.forEach(getItems()::set);
    }

    /** As big as the data says, or more if there is something further down: those rows only give back what they hold. */
    static SavedBag open(ServerPlayer player) {
        MaterialsBag saved = player.getData(ModAttachments.MATERIALS_BAG.get());
        TreeMap<Integer, ItemStack> shown = new TreeMap<>();
        List<MaterialsBag.Entry> kept = new ArrayList<>();
        for (MaterialsBag.Entry entry : saved.entries()) {
            ItemStack stack = entry.slot() < 0 || entry.slot() >= MAX_SLOTS || shown.containsKey(entry.slot()) ? ItemStack.EMPTY
                    : read(player, entry.item());
            if (stack.isEmpty()) {
                kept.add(entry);
            } else {
                shown.put(entry.slot(), stack);
            }
        }
        int openRows = MaterialsBagBalance.current().rows();
        int rows = Math.max(openRows, shown.isEmpty() ? 0 : shown.lastKey() / 9 + 1);
        return new SavedBag(player, rows * 9, openRows * 9, saved, shown, kept);
    }

    /** The stack, or an empty one unless all of it can be read: the game's own reading drops what it does not know, and saving would lose it. */
    private static ItemStack read(ServerPlayer player, CompoundTag item) {
        ItemStack stack = ItemStack.CODEC.parse(player.registryAccess().createSerializationContext(NbtOps.INSTANCE), item).result().orElse(ItemStack.EMPTY);
        // A count out of range is read as 1.
        return item.contains("count") && item.getInt("count") != stack.getCount() ? ItemStack.EMPTY : stack;
    }

    /** Whether something else changed the saved bag since. */
    private boolean obsolete() {
        return player.getData(ModAttachments.MATERIALS_BAG.get()) != last;
    }

    @Override
    public boolean stillValid(Player user) {
        return user == player && player.isAlive() && !obsolete();
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (obsolete()) {
            return;
        }
        List<MaterialsBag.Entry> entries = new ArrayList<>();
        for (int slot = 0; slot < getContainerSize(); slot++) {
            ItemStack stack = getItem(slot);
            if (!stack.isEmpty()) {
                entries.add(new MaterialsBag.Entry(slot, (CompoundTag) stack.save(player.registryAccess())));
            }
        }
        entries.addAll(kept);
        last = new MaterialsBag(entries);
        player.setData(ModAttachments.MATERIALS_BAG.get(), last);
    }

    /** Puts what fits of {@code stack} in, first on top of its equals, and takes it off {@code stack}. Returns how many went in. */
    int insert(ItemStack stack) {
        int before = stack.getCount();
        for (boolean empty : new boolean[]{false, true}) {
            for (int slot = 0; slot < getContainerSize() && !stack.isEmpty(); slot++) {
                ItemStack there = getItem(slot);
                if (!canPlaceItem(slot, stack) || there.isEmpty() != empty || !empty && !ItemStack.isSameItemSameComponents(there, stack)) {
                    continue;
                }
                int moved = Math.min(stack.getCount(), getMaxStackSize(stack) - there.getCount());
                if (moved > 0) {
                    getItems().set(slot, stack.copyWithCount(there.getCount() + moved));
                    stack.shrink(moved);
                }
            }
        }
        int inserted = before - stack.getCount();
        if (inserted > 0) {
            setChanged();
        }
        return inserted;
    }
}
