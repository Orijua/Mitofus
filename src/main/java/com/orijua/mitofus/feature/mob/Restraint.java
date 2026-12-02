package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.core.registry.ModEffects;
import com.orijua.mitofus.feature.world.MitofusWorld;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Holds a stunned player still: while the stun lasts they cannot walk, jump, swim, glide, ride, hit, shoot, throw, mine or place
 * blocks (the client part, which zeroes the movement input, is in {@code RestraintClient}). Nothing is applied or removed: it is
 * deduced from the stun effect, so it cannot be left stuck on.
 *
 * <p>The movement is also held on the server ({@link #holdStill}): horizontal motion zeroed each tick and a player who drifts
 * past {@link RestraintRules#LEEWAY} blocks is put back where the hold began. Releasing a bow or a charged trident is refused
 * too, so the first tick of the hold has no window. Any right click with an item stays refused, food included. Mining, placing
 * and interacting with entities (trading, item frames, armor stands, shears, saddles, leads and the mod's own entity screens)
 * follow the same rules as {@link #isRestrained}.
 *
 * <p>A window already open when the stun starts (chest, trading, furnace...) is closed by {@link #enforce} every tick; the item
 * on the cursor goes back to the inventory. Creative and spectator players are not restrained. The client-only screens and the
 * player's own inventory are closed by the client as if Escape was pressed ({@code RestraintClient}). Chat, the pause menu and
 * system screens stay open.
 */
public final class Restraint {
    /** Where each restrained player was when the hold began; server-only, forgotten as soon as they are free or leave. */
    private static final java.util.Map<java.util.UUID, Vec3> ANCHORS = new java.util.concurrent.ConcurrentHashMap<>();

    private Restraint() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(Restraint::onTick);
        gameBus.addListener(Restraint::onAttack);
        gameBus.addListener(Restraint::onUseItem);
        gameBus.addListener(Restraint::onStartUsing);
        gameBus.addListener(Restraint::onStopUsing);
        gameBus.addListener(Restraint::onLogout);
        gameBus.addListener(Restraint::onMount);
        gameBus.addListener(Restraint::onDamageDealt);
        gameBus.addListener(Restraint::onBreak);
        gameBus.addListener(Restraint::onLeftClickBlock);
        gameBus.addListener(Restraint::onBreakSpeed);
        gameBus.addListener(Restraint::onPlace);
        gameBus.addListener(Restraint::onRightClickBlock);
        gameBus.addListener(Restraint::onInteractEntity);
        gameBus.addListener(Restraint::onInteractEntitySpecific);
    }

    /** Whether the player is held still now: stunned in Mitofus (the effect is synced to the client). */
    public static boolean isRestrained(Player player) {
        return player.hasEffect(ModEffects.STUNNED) && MitofusWorld.is(player.level()) && !player.isCreative()
                && !player.isSpectator() && player.isAlive();
    }

    /** What the server does every tick to a restrained player; harmless to repeat. */
    public static void enforce(ServerPlayer player) {
        if (!isRestrained(player)) {
            ANCHORS.remove(player.getUUID());
            return;
        }
        holdStill(player);
        if (player.isPassenger()) {
            player.stopRiding();
        }
        if (player.isFallFlying()) {
            player.stopFallFlying();
        }
        if (player.isUsingItem()) {
            player.stopUsingItem();
        }
        player.setSprinting(false);
        if (player.containerMenu != player.inventoryMenu) {
            // Server menus (chest, furnace, smelter, smithing anvil, terminal) opened before the stun: closed. Client-only
            // screens (NPC, apprentices, trading, Mitofus tabs) are not menus: the client closes them. The menu hands the cursor back to the
            // inventory (it only drops it when there is no room), so nothing is lost. Idempotent: the next tick finds it closed.
            player.closeContainer();
        }
    }

    /**
     * Server-side hold (the client already zeroes its own input, but a modified client could ignore it): the horizontal motion is
     * zeroed every tick, and a player who still ends up farther than the leeway from where the hold began is put back there.
     * Falling is left alone so a player held in the air still lands.
     */
    private static void holdStill(ServerPlayer player) {
        Vec3 anchor = ANCHORS.computeIfAbsent(player.getUUID(), id -> player.position());
        Vec3 now = player.position();
        if (RestraintRules.driftedTooFar(now.x - anchor.x, now.y - anchor.y, now.z - anchor.z,
                RestraintRules.LEEWAY)) {
            // The connection's own teleport also tells the client where it is, so it cannot keep walking from the old spot.
            player.moveTo(anchor.x, anchor.y, anchor.z, player.getYRot(), player.getXRot());
            player.connection.teleport(anchor.x, anchor.y, anchor.z, player.getYRot(), player.getXRot());
            player.setDeltaMovement(Vec3.ZERO);
            player.hurtMarked = true;
            return;
        }
        Vec3 motion = player.getDeltaMovement();
        if (motion.x != 0.0 || motion.z != 0.0) {
            player.setDeltaMovement(0.0, motion.y, 0.0);
            player.hurtMarked = true;
        }
    }

    /** Releasing a bow or a charged trident in the tick the hold begins goes nowhere (#32). */
    private static void onStopUsing(LivingEntityUseItemEvent.Stop event) {
        if (event.getEntity() instanceof Player player && isRestrained(player)) {
            event.setCanceled(true);
        }
    }

    private static void onLogout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        ANCHORS.remove(event.getEntity().getUUID());
    }

    private static void onTick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            enforce(player);
        }
    }

    private static void onAttack(AttackEntityEvent event) {
        if (isRestrained(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    /** Every use of an item in the hand is refused (bows, tridents, throwables and food too: final decision). */
    private static void onUseItem(PlayerInteractEvent.RightClickItem event) {
        if (isRestrained(event.getEntity())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    private static void onStartUsing(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof Player player && isRestrained(player)) {
            event.setCanceled(true);
        }
    }

    private static void onMount(EntityMountEvent event) {
        if (event.isMounting() && event.getEntityMounting() instanceof Player player && isRestrained(player)) {
            event.setCanceled(true);
        }
    }

    private static void onBreak(BlockEvent.BreakEvent event) {
        if (isRestrained(event.getPlayer())) {
            event.setCanceled(true);
        }
    }

    /** Starting to dig (fired on both sides). */
    private static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (isRestrained(event.getEntity())) {
            event.setCanceled(true);
        }
    }

    /** No progress is shown while the player keeps the button pressed. */
    private static void onBreakSpeed(PlayerEvent.BreakSpeed event) {
        if (isRestrained(event.getEntity())) {
            event.setNewSpeed(0.0f);
        }
    }

    private static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getEntity() instanceof Player player && isRestrained(player)) {
            event.setCanceled(true);
        }
    }

    /** Placing and any use of a block (chests, doors): cancelling also denies the block use and the item use. */
    private static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (isRestrained(event.getEntity())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    /** Any use of an entity (trade, item frame, armor stand, shears, saddle, lead, mod screens): refused like the clicks above. */
    private static void onInteractEntity(PlayerInteractEvent.EntityInteract event) {
        if (isRestrained(event.getEntity())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    /** Same as {@link #onInteractEntity} for the interaction at a point of the entity (armor stands, item frames). */
    private static void onInteractEntitySpecific(PlayerInteractEvent.EntityInteractSpecific event) {
        if (isRestrained(event.getEntity())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.FAIL);
        }
    }

    /** Safety net on the server: whatever slipped through (a skill, a projectile already in the air) does no damage. */
    private static void onDamageDealt(LivingIncomingDamageEvent event) {
        Entity attacker = event.getSource().getEntity();
        if (attacker instanceof Player player && player != event.getEntity() && isRestrained(player)) {
            event.setCanceled(true);
        }
    }
}
