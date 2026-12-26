package com.orijua.mitofus.feature.bag;

import com.orijua.mitofus.core.registry.ModAttachments;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * One color of a character's {@link MaterialsBag} opened on the server: every change is saved at once. Once those contents are changed by
 * anything else, this one is obsolete: it saves nothing more and its window closes, so the same items are never in two places.
 */
final class SavedBag extends BagContainer {
    private final ServerPlayer player;
    private final DyeColor color;
    /** What cannot be shown: saved again as it was. */
    private final List<MaterialsBag.Entry> kept;
    /** The saved contents as this one last read or wrote them. */
    private List<MaterialsBag.Entry> last;

    private SavedBag(ServerPlayer player, DyeColor color, List<MaterialsBag.Entry> saved, BagContents contents) {
        super(contents.slots(), contents.openSlots());
        this.player = player;
        this.color = color;
        this.kept = contents.kept();
        this.last = saved;
        // Not through setItem, which would cut a stack that is bigger than its item allows today.
        contents.shown().forEach(getItems()::set);
    }

    static SavedBag open(ServerPlayer player, DyeColor color) {
        List<MaterialsBag.Entry> saved = saved(player).of(color);
        return new SavedBag(player, color, saved, BagContents.read(player.registryAccess(), saved));
    }

    private static MaterialsBag saved(ServerPlayer player) {
        return player.getData(ModAttachments.MATERIALS_BAG.get());
    }

    DyeColor color() {
        return color;
    }

    /** Whether something else changed what the bags of this color hold since. */
    private boolean obsolete() {
        return saved(player).of(color) != last;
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
        MaterialsBag changed = saved(player).with(color, entries);
        last = changed.of(color);
        player.setData(ModAttachments.MATERIALS_BAG.get(), changed);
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
