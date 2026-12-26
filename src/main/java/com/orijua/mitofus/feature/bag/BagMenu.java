package com.orijua.mitofus.feature.bag;

import com.orijua.mitofus.core.registry.ModMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** The materials bag's window: a chest whose slots take only materials, by any click. */
public final class BagMenu extends ChestMenu {
    private final BagContainer bag;

    BagMenu(int containerId, Inventory inventory, BagContainer bag) {
        super(ModMenus.MATERIALS_BAG.get(), containerId, inventory, bag, bag.getContainerSize() / 9);
        this.bag = bag;
    }

    /** Client-side constructor, called by the MenuType when the server opens the menu. */
    public BagMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buf) {
        this(containerId, inventory, new BagContainer(buf.readVarInt(), buf.readVarInt()));
    }

    BagContainer bag() {
        return bag;
    }

    /** The chest adds its own slots, which would take anything. */
    @Override
    protected Slot addSlot(Slot slot) {
        return super.addSlot(slot.container instanceof BagContainer ? new Slot(slot.container, slot.getContainerSlot(), slot.x, slot.y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return container.canPlaceItem(getContainerSlot(), stack);
            }
        } : slot);
    }

    /** As in a chest, but the game adds to an equal stack without asking its slot, so what may go in is checked here. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < bag.getContainerSize()) {
            return super.quickMoveStack(player, index);
        }
        Slot slot = slots.get(index);
        ItemStack stack = slot.getItem();
        ItemStack before = stack.copy();
        if (!bag.canPlaceItem(0, stack) || !moveItemStackTo(stack, 0, bag.openSlots(), false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return before;
    }
}
