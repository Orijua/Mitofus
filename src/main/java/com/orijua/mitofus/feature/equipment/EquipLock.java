package com.orijua.mitofus.feature.equipment;

import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.smithing.SmithingHammers;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.BlockAttachedEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.MerchantContainer;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * What a player cannot do with a piece whose requirements they do not meet ({@link EquipLevels#requirements}): hit with it,
 * draw, load, shoot or throw it, raise it as a shield, or wear it. Holding, storing, trading and using a tool as a tool stay
 * free. Players only, the same in every world.
 *
 * <p>Armor is refused for its level alone: its attributes may come from other armor, so sending it back for those could strip
 * the player piece by piece. Unmet attributes only turn its bonuses off ({@link EquipmentBonuses}).
 */
public final class EquipLock {
    /** How long the same refusal is not said again to the same player: a held button asks several times a second. */
    private static final int NOTICE_TICKS = 40;

    /** {@code reason}: what was missing, without the player's own value, so a value that changes is still the same refusal. */
    private record Notice(Object reason, int tick) {
    }

    /** The last refusal shown to each player; server-only, forgotten when they leave. */
    private static final Map<UUID, Notice> NOTICES = new ConcurrentHashMap<>();

    private EquipLock() {
    }

    static void register(IEventBus gameBus) {
        gameBus.addListener(EquipLock::onAttack);
        gameBus.addListener(EquipLock::onUseItem);
        gameBus.addListener(EquipLock::onStartUsing);
        gameBus.addListener(EquipLock::onPlayerTick);
        gameBus.addListener(EquipLock::onLogout);
    }

    // ---- Queries (both sides) ----

    /** Whether the player's level is below the one the piece asks for (its attributes are not looked at). */
    public static boolean belowLevel(Player player, ItemStack stack) {
        return EquipLevels.requirements(stack)
                .filter(requirements -> ProgressionService.get(player).level() < requirements.level()).isPresent();
    }

    /** Why the player cannot use the piece: the level it asks for or, with the level met, the first attribute they lack. */
    public static Component refusal(Player player, ItemStack stack) {
        return refusal(firstUnmet(player, stack));
    }

    private static Component refusal(Optional<EquipRequirements.Row> unmet) {
        return unmet.map(row -> row.stat()
                        .map(stat -> EquipmentTooltip.requirement(stat.displayName(), row))
                        .orElseGet(() -> Component.translatable("message.mitofus.level_unmet", row.needed())))
                .orElseGet(() -> Component.translatable("message.mitofus.requirements_unmet"));
    }

    private static Optional<EquipRequirements.Row> firstUnmet(Player player, ItemStack stack) {
        return EquipLevels.requirements(stack)
                .flatMap(requirements -> requirements.firstUnmet(ProgressionService.statsForRequirements(player, stack)));
    }

    /** The tooltip line of a piece whose requirements are not met: what the player cannot do with it. */
    static Component tooltipLine(Player player, ItemStack stack) {
        if (isWearable(stack)) {
            return Component.translatable(belowLevel(player, stack) ? "tooltip.mitofus.cannot_wear" : "tooltip.mitofus.bonuses_inactive");
        }
        // A tool (an axe, a hammer, shears, a rod...) keeps its own work: only hitting with it is refused.
        boolean onlyFights = isFightingUse(stack)
                || EquipmentBonuses.isWeapon(stack) && !(stack.getItem() instanceof DiggerItem) && !SmithingHammers.isHammer(stack);
        return Component.translatable(onlyFights ? "tooltip.mitofus.cannot_use" : "tooltip.mitofus.cannot_fight");
    }

    /** Whether using the item is fighting: drawing a bow, loading or shooting a crossbow, throwing a trident, raising a shield. */
    private static boolean isFightingUse(ItemStack stack) {
        return switch (stack.getUseAnimation()) {
            case BOW, CROSSBOW, SPEAR, BLOCK -> true;
            default -> false;
        };
    }

    private static boolean refusesUse(Player player, ItemStack stack) {
        return isFightingUse(stack) && !EquipmentEvents.meetsRequirements(player, stack);
    }

    private static boolean isWearable(ItemStack stack) {
        Equipable equipable = Equipable.get(stack);
        return equipable != null && equipable.getEquipmentSlot().getType() == EquipmentSlot.Type.HUMANOID_ARMOR;
    }

    private static boolean refusesWearing(Player player, ItemStack stack) {
        return isWearable(stack) && belowLevel(player, stack);
    }

    /** Boats, minecarts, paintings, item frames, leads and armor stands: breaking them is not fighting. */
    private static boolean isObject(Entity target) {
        return target instanceof VehicleEntity || target instanceof BlockAttachedEntity || target instanceof ArmorStand;
    }

    // ---- Refusing ----

    private static void onAttack(AttackEntityEvent event) {
        Player player = event.getEntity();
        ItemStack weapon = player.getMainHandItem();
        if (!isObject(event.getTarget()) && !EquipmentEvents.meetsRequirements(player, weapon)) {
            event.setCanceled(true);
            tellRefusal(player, weapon);
        }
    }

    /** Before the item acts: a loaded crossbow shoots with no draw, and armor would show on the body for an instant. */
    private static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();
        if (refusesUse(player, stack) || refusesWearing(player, stack)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            tellRefusal(player, stack);
        }
    }

    /** The same for a use that does not come from a click. */
    private static void onStartUsing(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof Player player && refusesUse(player, event.getItem())) {
            event.setCanceled(true);
        }
    }

    private static void onPlayerTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && player.isAlive() && !player.isSpectator()) {
            enforce(player);
        }
    }

    /**
     * What the server does every tick, harmless to repeat: lowers a bow or shield that stopped being allowed while in use, and
     * takes off armor above the player's level. Looking at what is worn, and not at how it got there, covers a click, a
     * dispenser, a command, a login, an appraisal and a slot that becomes free with one rule and no state.
     */
    public static void enforce(ServerPlayer player) {
        if (player.isUsingItem() && refusesUse(player, player.getUseItem())) {
            player.stopUsingItem();
        }
        returnArmor(player);
    }

    /**
     * Moves each worn piece above the player's level to a free inventory slot. With none free it stays on (without its bonuses)
     * until there is one: it is never dropped, and never merged or handed to {@link Inventory#add}, which can destroy it.
     */
    private static void returnArmor(ServerPlayer player) {
        List<Component> returned = new ArrayList<>();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) {
                continue;
            }
            ItemStack worn = player.getItemBySlot(slot);
            if (worn.isEmpty() || !belowLevel(player, worn)) {
                continue;
            }
            int free = player.getInventory().getFreeSlot();
            if (free < 0 || freeSlots(player) <= owedSlots(player)) {
                break;
            }
            int level = EquipLevels.requirements(worn).orElseThrow().level();
            player.setItemSlot(slot, ItemStack.EMPTY);
            player.getInventory().setItem(free, worn);
            returned.add(Component.translatable("message.mitofus.armor_returned.piece", worn.getHoverName(), level));
        }
        if (!returned.isEmpty()) {
            if (player.containerMenu != player.inventoryMenu) {
                player.inventoryMenu.broadcastChanges(); // an open chest does not sync the armor slots
            }
            Component text = Component.translatable("message.mitofus.armor_returned",
                    ComponentUtils.formatList(returned, Component.literal(", ")));
            tell(player, text, text, false);
        }
    }

    private static long freeSlots(ServerPlayer player) {
        return player.getInventory().items.stream().filter(ItemStack::isEmpty).count();
    }

    /**
     * The slots the open window may need to give things back when it closes: the stack on the cursor and what lies in a crafting
     * grid, an anvil and the like. Armor must not take them, or the window would drop those stacks on the ground.
     */
    private static long owedSlots(ServerPlayer player) {
        AbstractContainerMenu menu = player.containerMenu;
        long inside = menu.slots.stream().filter(slot -> slot.hasItem() && (slot.container instanceof CraftingContainer
                || slot.container instanceof SimpleContainer || slot.container instanceof MerchantContainer)).count();
        return inside + (menu.getCarried().isEmpty() ? 0 : 1);
    }

    private static void tellRefusal(Player player, ItemStack stack) {
        Optional<EquipRequirements.Row> unmet = firstUnmet(player, stack);
        tell(player, refusal(unmet), unmet.map(row -> new EquipRequirements.Row(row.stat(), 0, row.needed())), true);
    }

    /**
     * Shows a refusal (over the hotbar if {@code overlay}, else in the chat), once in a while for the same {@code reason}. The client
     * event says nothing: the server's does.
     */
    private static void tell(Player player, Component text, Object reason, boolean overlay) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        int now = serverPlayer.server.getTickCount();
        Notice last = NOTICES.get(player.getUUID());
        if (last == null || !last.reason().equals(reason) || now - last.tick() >= NOTICE_TICKS) {
            NOTICES.put(player.getUUID(), new Notice(reason, now));
            player.displayClientMessage(text, overlay);
        }
    }

    private static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        NOTICES.remove(event.getEntity().getUUID());
    }
}
