package com.orijua.mitofus.feature.bag;

import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.core.save.PreservedAttachments;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;

/** Opening the materials bag, and the materials that go into it by themselves when picked up. */
public final class BagService {
    static final String ATTACHMENT = "materials_bag";

    private BagService() {
    }

    public static void register(IEventBus gameBus) {
        // Last, so a pickup another mod refuses or takes for itself is left alone.
        gameBus.addListener(EventPriority.LOWEST, BagService::onPickup);
    }

    /** Opens the character's bag, unless what was saved in it could not be read (they are told). */
    static void open(ServerPlayer player) {
        if (PreservedAttachments.blocked(player, ATTACHMENT)) {
            return;
        }
        SavedBag bag = SavedBag.open(player);
        player.openMenu(new SimpleMenuProvider((id, inventory, ignored) -> new BagMenu(id, inventory, bag),
                Component.translatable("item.mitofus.materials_bag")), buf -> buf.writeVarInt(bag.getContainerSize()).writeVarInt(bag.openSlots()));
    }

    /** What does not fit in the bag is left on the item, and the game goes on with it as usual. */
    private static void onPickup(ItemEntityPickupEvent.Pre event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || event.canPickup().isFalse()) {
            return;
        }
        ItemEntity entity = event.getItemEntity();
        boolean allowed = event.canPickup().isTrue()
                || !entity.hasPickUpDelay() && (entity.getTarget() == null || entity.getTarget().equals(player.getUUID()));
        // The game already holds this very stack: it has to be changed in place.
        ItemStack stack = entity.getItem();
        if (!allowed || !stack.is(BagContainer.MATERIALS) || !player.getInventory().contains(held -> held.is(ModItems.MATERIALS_BAG.get()))
                || PreservedAttachments.unresolved(player, ATTACHMENT)) {
            return;
        }
        SavedBag bag = player.containerMenu instanceof BagMenu menu && menu.stillValid(player) && menu.bag() instanceof SavedBag open
                ? open : SavedBag.open(player);
        Item item = stack.getItem();
        ItemStack before = stack.copy();
        int moved = bag.hasAnyMatching(held -> held.is(item)) ? bag.insert(stack) : 0;
        if (moved == 0) {
            return;
        }
        // From here on, as ItemEntity.playerTouch does for what goes to the inventory.
        EventHooks.fireItemPickupPost(entity, player, before);
        player.take(entity, moved);
        if (stack.isEmpty()) {
            event.setCanPickup(TriState.FALSE);
            entity.discard();
            stack.setCount(moved);
        }
        player.awardStat(Stats.ITEM_PICKED_UP.get(item), moved);
        player.onItemPickup(entity);
    }
}
