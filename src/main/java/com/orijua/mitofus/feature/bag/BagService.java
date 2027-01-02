package com.orijua.mitofus.feature.bag;

import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.core.save.PreservedAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.LinkedHashSet;
import java.util.Set;

/** Opening a materials bag, and the materials that go into the carried ones by themselves when picked up. */
public final class BagService {
    private static final String ATTACHMENT = "materials_bag";

    private BagService() {
    }

    public static void register(IEventBus gameBus) {
        // Last, so a pickup another mod refuses or takes for itself is left alone.
        gameBus.addListener(EventPriority.LOWEST, BagService::onPickup);
        // After save.SaveMigrations, which brings back what can be read again.
        gameBus.addListener((PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                confirm(player);
            }
        });
    }

    /**
     * Sends the character what their bags hold, also when it is nothing, so the tooltip can tell an empty bag from one whose save could not
     * be read in full: that one is never sent (see {@link ModAttachments#MATERIALS_BAG}).
     */
    public static void confirm(ServerPlayer player) {
        if (PreservedAttachments.unresolved(player, ATTACHMENT)) {
            return;
        }
        // The first read makes the empty record, as opening a bag does.
        player.getData(ModAttachments.MATERIALS_BAG.get());
        player.syncData(ModAttachments.MATERIALS_BAG.get());
    }

    /** Opens what the character keeps in bags of the color of {@code item}, unless it could not be read when loaded (they are told). */
    static void open(ServerPlayer player, ItemStack item) {
        if (PreservedAttachments.blocked(player, ATTACHMENT)) {
            return;
        }
        SavedBag bag = SavedBag.open(player, MaterialsBagItem.color(item));
        player.openMenu(new SimpleMenuProvider((id, inventory, ignored) -> new BagMenu(id, inventory, bag), item.getHoverName()),
                buf -> buf.writeVarInt(bag.getContainerSize()).writeVarInt(bag.openSlots()));
    }

    /** The colors of the bags the player carries, in the order of their inventory. */
    private static Set<DyeColor> carried(ServerPlayer player) {
        Set<DyeColor> colors = new LinkedHashSet<>();
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack held = player.getInventory().getItem(slot);
            if (held.is(ModItems.MATERIALS_BAG.get())) {
                colors.add(MaterialsBagItem.color(held));
            }
        }
        return colors;
    }

    /** The bag of that color as it is in the open window, or read from the save. */
    private static SavedBag bag(ServerPlayer player, DyeColor color) {
        return player.containerMenu instanceof BagMenu menu && menu.stillValid(player) && menu.bag() instanceof SavedBag open && open.color() == color
                ? open : SavedBag.open(player, color);
    }

    /** Puts {@code stack} in the carried bags that already hold that material, and takes it off {@code stack}. Returns how many went in. */
    private static int store(ServerPlayer player, ItemStack stack) {
        Item item = stack.getItem();
        int stored = 0;
        for (DyeColor color : carried(player)) {
            if (stack.isEmpty()) {
                break;
            }
            SavedBag bag = bag(player, color);
            if (bag.hasAnyMatching(held -> held.is(item))) {
                stored += bag.insert(stack);
            }
        }
        return stored;
    }

    /** What does not fit in the bags is left on the item, and the game goes on with it as usual. */
    private static void onPickup(ItemEntityPickupEvent.Pre event) {
        if (!(event.getPlayer() instanceof ServerPlayer player) || event.canPickup().isFalse()) {
            return;
        }
        ItemEntity entity = event.getItemEntity();
        boolean allowed = event.canPickup().isTrue()
                || !entity.hasPickUpDelay() && (entity.getTarget() == null || entity.getTarget().equals(player.getUUID()));
        // The game already holds this very stack: it has to be changed in place.
        ItemStack stack = entity.getItem();
        if (!allowed || !stack.is(BagContainer.MATERIALS) || PreservedAttachments.unresolved(player, ATTACHMENT)) {
            return;
        }
        Item item = stack.getItem();
        ItemStack before = stack.copy();
        int moved = store(player, stack);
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
