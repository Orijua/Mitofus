package com.orijua.mitofus.feature.equipment;

import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.smithing.SmithingHammers;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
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

    private record Notice(Component text, int tick) {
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

    /** Why the player cannot use the piece: the level it asks for, or the general text when only its attributes are unmet. */
    public static Component refusal(Player player, ItemStack stack) {
        Optional<EquipRequirements> requirements = EquipLevels.requirements(stack);
        return requirements.isPresent() && belowLevel(player, stack)
                ? Component.translatable("message.mitofus.level_unmet", requirements.get().level())
                : Component.translatable("message.mitofus.requirements_unmet");
    }

    /** The tooltip line of a piece whose requirements are not met: what the player cannot do with it. */
    static Component tooltipLine(Player player, ItemStack stack) {
        if (EquipmentBonuses.isArmor(stack)) {
            return Component.translatable(belowLevel(player, stack) ? "tooltip.mitofus.cannot_wear" : "tooltip.mitofus.bonuses_inactive");
        }
        // A tool keeps its own work: only hitting with it is refused.
        return Component.translatable(stack.getItem() instanceof DiggerItem || SmithingHammers.isHammer(stack)
                ? "tooltip.mitofus.cannot_fight" : "tooltip.mitofus.cannot_use");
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

    private static boolean refusesWearing(Player player, ItemStack stack) {
        Equipable equipable = Equipable.get(stack);
        return equipable != null && equipable.getEquipmentSlot().isArmor() && belowLevel(player, stack);
    }

    // ---- Refusing ----

    private static void onAttack(AttackEntityEvent event) {
        Player player = event.getEntity();
        ItemStack weapon = player.getMainHandItem();
        if (!EquipmentEvents.meetsRequirements(player, weapon)) {
            event.setCanceled(true);
            tell(player, refusal(player, weapon));
        }
    }

    /** Before the item acts: a loaded crossbow shoots with no draw, and armor would show on the body for an instant. */
    private static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();
        if (refusesUse(player, stack) || refusesWearing(player, stack)) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
            tell(player, refusal(player, stack));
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
            if (free < 0) {
                break;
            }
            int level = EquipLevels.requirements(worn).orElseThrow().level();
            player.setItemSlot(slot, ItemStack.EMPTY);
            player.getInventory().setItem(free, worn);
            returned.add(Component.translatable("message.mitofus.armor_returned.piece", worn.getHoverName(), level));
        }
        if (!returned.isEmpty()) {
            player.displayClientMessage(Component.translatable("message.mitofus.armor_returned",
                    ComponentUtils.formatList(returned, Component.literal(", "))), false);
        }
    }

    /** Shows a refusal over the hotbar, once in a while for the same text. The client event says nothing: the server's does. */
    private static void tell(Player player, Component text) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        int now = serverPlayer.server.getTickCount();
        Notice last = NOTICES.get(player.getUUID());
        if (last == null || !last.text().equals(text) || now - last.tick() >= NOTICE_TICKS) {
            NOTICES.put(player.getUUID(), new Notice(text, now));
            player.displayClientMessage(text, true);
        }
    }

    private static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        NOTICES.remove(event.getEntity().getUUID());
    }
}
