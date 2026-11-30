package com.orijua.mitofus.feature.character;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.save.PreservedAttachments;
import com.orijua.mitofus.feature.fatigue.FatigueService;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.vrhelmet.VrHelmetService;
import com.orijua.mitofus.feature.vrhelmet.WorldSeparation;
import io.netty.util.AttributeKey;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.common.ClientboundDisconnectPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.common.util.TriState;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;

/**
 * The player carries the character of their physical side. A pending recovery record makes the live inventory
 * provisional. The inactive tag and the complete outgoing copy remain authoritative until the swap commits.
 */
public final class Characters {
    /** Test override for applying the incoming snapshot. */
    private static volatile BiConsumer<ServerPlayer, CompoundTag> testApplier;
    private static final ThreadLocal<ServerPlayer> CROSSING = new ThreadLocal<>();
    private static final AttributeKey<Boolean> RECOVERY_DISCONNECT = AttributeKey.valueOf("mitofus:recovery_disconnect");

    private Characters() {
    }

    /** For tests: replaces the step that applies the incoming character (to make it fail); {@code null} puts it back. */
    public static void applierForTests(BiConsumer<ServerPlayer, CompoundTag> replacement) {
        testApplier = replacement;
    }

    /** What {@link #settle} did. */
    public enum Result {
        /** The first time: the player was taken as already carrying this world's things; nothing moved. */
        ADOPTED,
        /** They already carried this world's things. */
        UNCHANGED,
        SWAPPED,
        /** The crossing failed. Inspect the recovery state before exposing the inventory. */
        FAILED
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(Characters::onChangedDimension);
        // After ProgressionEvents.onRespawn (normal priority), which sets the health. Dying in Mitofus normally respawns in
        // Mitofus (nothing to swap); this only swaps in the reserve case, when the player reappears in the real world.
        gameBus.addListener(EventPriority.LOWEST, Characters::onRespawn);
        gameBus.addListener(EventPriority.HIGHEST, Characters::onItemUse);
        gameBus.addListener(EventPriority.LOWEST, Characters::onPickup);
        gameBus.addListener(EventPriority.HIGHEST, Characters::onDamage);
        gameBus.addListener(EventPriority.HIGHEST, Characters::onDeath);
    }

    public static CharacterVault vault(ServerPlayer player) {
        return player.getData(ModAttachments.CHARACTER_VAULT.get());
    }

    private static void saveVault(ServerPlayer player, CharacterVault vault) {
        player.setData(ModAttachments.CHARACTER_VAULT.get(), vault);
    }

    public static boolean unsettled(ServerPlayer player) {
        CharacterVault vault = vault(player);
        return vault.recovering() || PreservedAttachments.unresolved(player, "character_vault") || vault.live().filter(side -> side != WorldSide.of(player.level())).isPresent();
    }

    public static boolean crossing(ServerPlayer player) {
        return CROSSING.get() == player;
    }

    /**
     * Closes the open menu. The cursor goes back to the inventory first, and if it does not fit the player is told it
     * fell to the ground: vanilla drops it silently, in the world they are about to leave.
     */
    public static void prepareCrossing(ServerPlayer player) {
        ItemStack carried = player.containerMenu.getCarried();
        if (carried.isEmpty()) {
            player.closeContainer();
            return;
        }
        ItemStack cursor = carried.copy();
        player.containerMenu.setCarried(ItemStack.EMPTY);
        try {
            player.closeContainer();
        } finally {
            if (!player.getInventory().add(cursor)) {
                player.drop(cursor, false);
                player.displayClientMessage(Component.translatable("message.mitofus.character.cursor_dropped"), true);
            }
        }
    }

    /**
     * Whether a crossing into {@code target} would work: false only when it would need to swap in a stored character
     * that cannot be read. Asked BEFORE teleporting, so the crossing is refused instead of leaving the player in a world
     * wearing the other world's things.
     */
    public static boolean canCross(ServerPlayer player, WorldSide target) {
        CharacterVault vault = vault(player);
        if (vault.recovering() || PreservedAttachments.blocksCharacter(player)) {
            return false;
        }
        if (vault.live().isEmpty() || vault.live().get() == target) {
            return true;
        }
        try {
            return vault.stored().map(tag -> CharacterSnapshot.isReadable(tag, player.registryAccess())).orElse(true);
        } catch (RuntimeException e) {
            Mitofus.LOGGER.error("Could not validate the inactive character of {}", player.getUUID(), e);
            return false;
        }
    }

    /** Makes the player carry the character of the world they stand in. Safe to call any time, any number of times. */
    public static Result settle(ServerPlayer player) {
        WorldSide want = WorldSide.of(player.level());
        CharacterVault vault = vault(player);
        if (vault.recovering() || PreservedAttachments.blocksCharacter(player)) {
            return Result.FAILED;
        }
        if (vault.live().isEmpty()) {
            // Adoption: there is no vault yet (a new player). What they carry is taken as this world's character,
            // wherever they happen to be, and nothing is moved or lost.
            saveVault(player, vault.adopted(want));
            Mitofus.LOGGER.info("{} is taken as carrying the {} character", player.getGameProfile().getName(), want);
            return Result.ADOPTED;
        }
        if (vault.live().get() == want) {
            return Result.UNCHANGED;
        }
        Prepared prepared = prepare(player, vault, Optional.empty());
        if (prepared == null) {
            return Result.FAILED;
        }
        Result result = applyIncoming(player, player.serverLevel(), prepared);
        if (result == Result.FAILED) {
            // Keep the authoritative copy even if the best-effort undo succeeds on the wrong side.
            restoreOutgoing(player, prepared.outgoing());
        }
        return result;
    }

    /** Runs a controlled crossing and, if needed, exactly one return to the original location. */
    public static Result cross(ServerPlayer player, ServerLevel destination, Runnable teleport, Runnable returnTrip) {
        if (CROSSING.get() != null || vault(player).recovering()) {
            return Result.FAILED;
        }
        ServerLevel source = player.serverLevel();
        WorldSide target = WorldSide.of(destination);
        CharacterVault original = vault(player);
        CharacterRecovery.Origin origin = new CharacterRecovery.Origin(
                source.dimension(), player.position(), player.getYRot(), player.getXRot());
        CROSSING.set(player);
        try {
            boolean swap = original.live().filter(side -> side != target).isPresent();
            Prepared prepared = swap ? prepare(player, original, Optional.of(origin)) : null;
            if (swap && prepared == null) {
                return Result.FAILED;
            }
            if (!swap) {
                prepareCrossing(player);
            }
            boolean completed = attemptTrip(player, teleport, "destination");
            boolean arrived = completed && player.level() == destination && WorldSide.of(player.level()) == target;
            if (arrived && !swap) {
                return settle(player);
            }
            if (swap) {
                // Until the incoming apply starts, travel callbacks still operate on the outgoing character.
                boolean knownSide = player.level() == source || player.level() == destination;
                prepared = refreshOutgoing(player, prepared, completed && knownSide);
                if (prepared == null) {
                    return Result.FAILED;
                }
                if (arrived && applyIncoming(player, destination, prepared) == Result.SWAPPED) {
                    return Result.SWAPPED;
                }
            }

            if (!atOrigin(player, source, origin.position())) {
                if (arrived) {
                    if (!returnWithProvisionalState(player, returnTrip)) {
                        return Result.FAILED;
                    }
                } else {
                    boolean returned = attemptTrip(player, returnTrip, "return");
                    if (swap) {
                        boolean knownSide = player.level() == source || player.level() == destination;
                        prepared = refreshOutgoing(player, prepared, returned && knownSide);
                        if (prepared == null) {
                            return Result.FAILED;
                        }
                    }
                }
            }
            if (atOrigin(player, source, origin.position())
                    && original.live().filter(side -> side != WorldSide.of(source)).isEmpty()
                    && (!arrived || (restoreOutgoing(player, prepared.outgoing())
                    && atOrigin(player, source, origin.position())))) {
                saveVault(player, original);
            }
            return Result.FAILED;
        } catch (RuntimeException e) {
            Mitofus.LOGGER.error("Could not finish character travel for {}", player.getUUID(), e);
            return Result.FAILED;
        } finally {
            CROSSING.remove();
        }
    }

    private static boolean atOrigin(ServerPlayer player, ServerLevel level, Vec3 position) {
        return player.level() == level && player.position().distanceToSqr(position) < 1.0e-6;
    }

    private static boolean attemptTrip(ServerPlayer player, Runnable teleport, String stage) {
        try {
            teleport.run();
            return true;
        } catch (RuntimeException e) {
            Mitofus.LOGGER.error("Character travel {} failed for {}", stage, player.getUUID(), e);
            return false;
        }
    }

    private static Prepared refreshOutgoing(ServerPlayer player, Prepared prepared, boolean trustedTravel) {
        try {
            CompoundTag observed = CharacterSnapshot.capture(player);
            if (observed.equals(prepared.outgoing())) {
                return prepared;
            }
            if (trustedTravel && CharacterSnapshot.isReadable(observed, player.registryAccess())) {
                CharacterVault vault = vault(player);
                CharacterRecovery record = vault.readRecovery().orElseThrow();
                saveVault(player, vault.withRecovery(record.withOutgoing(observed)));
                return new Prepared(prepared.incoming(), prepared.decoded(), observed);
            }
        } catch (RuntimeException e) {
            Mitofus.LOGGER.error("Could not capture the outgoing character after travel for {}", player.getUUID(), e);
        }
        requireReview(player);
        return null;
    }

    /** Changes to a partially applied character cannot safely be assigned to either inventory. */
    private static boolean returnWithProvisionalState(ServerPlayer player, Runnable returnTrip) {
        try {
            CompoundTag before = CharacterSnapshot.capture(player);
            attemptTrip(player, returnTrip, "return");
            if (before.equals(CharacterSnapshot.capture(player))) {
                return true;
            }
        } catch (RuntimeException e) {
            Mitofus.LOGGER.error("Could not compare the provisional character around return travel for {}", player.getUUID(), e);
        }
        requireReview(player);
        return false;
    }

    private static void requireReview(ServerPlayer player) {
        CharacterVault vault = vault(player);
        vault.readRecovery().ifPresent(record -> saveVault(player, vault.withRecovery(record.forOperatorReview())));
        Mitofus.LOGGER.warn("Travel changed a character without a safe attribution for {}; operator review is required", player.getUUID());
    }

    private record Prepared(CompoundTag incoming, CharacterSnapshot.Contents decoded, CompoundTag outgoing) {
    }

    private static Prepared prepare(ServerPlayer player, CharacterVault vault, Optional<CharacterRecovery.Origin> origin) {
        try {
            CompoundTag incoming = vault.stored().orElseGet(CharacterSnapshot::empty);
            Optional<CharacterSnapshot.Contents> decoded = CharacterSnapshot.decode(incoming, player.registryAccess());
            if (decoded.isEmpty()) {
                Mitofus.LOGGER.error("Cannot read the inactive character of {}; check the saved character vault", player.getUUID());
                return null;
            }
            prepareCrossing(player);
            CompoundTag outgoing = CharacterSnapshot.capture(player);
            if (!CharacterSnapshot.isReadable(outgoing, player.registryAccess())) {
                Mitofus.LOGGER.error("Cannot validate the outgoing character of {}; check the live inventory", player.getUUID());
                return null;
            }
            saveVault(player, vault.withRecovery(new CharacterRecovery(Optional.of(outgoing), origin, false)));
            return new Prepared(incoming, decoded.get(), outgoing);
        } catch (RuntimeException e) {
            Mitofus.LOGGER.error("Could not prepare character recovery for {}", player.getUUID(), e);
            return null;
        }
    }

    private static Result applyIncoming(ServerPlayer player, ServerLevel destination, Prepared prepared) {
        WorldSide target = WorldSide.of(destination);
        try {
            BiConsumer<ServerPlayer, CompoundTag> override = testApplier;
            Set<Tag> effects;
            if (override == null) {
                effects = CharacterSnapshot.apply(player, prepared.incoming(), prepared.decoded());
            } else {
                override.accept(player, prepared.incoming());
                effects = CharacterSnapshot.effectTags(prepared.decoded().effects());
            }
            float health = refreshVitals(player, prepared.incoming());
            CharacterSnapshot.verify(player, prepared.incoming(), prepared.decoded(), effects, health, false);
            if (player.level() != destination || WorldSide.of(player.level()) != target) {
                return Result.FAILED;
            }
            saveVault(player, CharacterVault.of(target, prepared.outgoing()));
            return Result.SWAPPED;
        } catch (RuntimeException e) {
            Mitofus.LOGGER.error("Could not apply the {} character of {}; attempting recovery", target, player.getUUID(), e);
            return Result.FAILED;
        }
    }

    /**
     * Hands items taken from the leaving character back to it after a failed exit. When a recovery is pending its outgoing
     * copy is the authoritative character (the live inventory is about to be overwritten by it), so the items go there,
     * each in a free slot; otherwise, or when no slot is free, they go to the live inventory.
     */
    public static void returnToOutgoing(ServerPlayer player, List<ItemStack> stacks) {
        CharacterVault vault = vault(player);
        CharacterRecovery record = vault.readRecovery().orElse(null);
        CompoundTag outgoing = record == null ? null : record.outgoing().orElse(null);
        ListTag inventory = outgoing == null ? null : CharacterSnapshot.inventory(outgoing).copy();
        for (ItemStack stack : stacks) {
            int slot = inventory == null ? -1 : freeSlot(inventory);
            if (slot < 0) {
                if (!player.getInventory().add(stack)) {
                    player.drop(stack, false);
                }
                continue;
            }
            CompoundTag entry = (CompoundTag) stack.save(player.registryAccess());
            entry.putByte("Slot", (byte) slot);
            inventory.add(entry);
        }
        if (inventory != null && inventory.size() != CharacterSnapshot.inventory(outgoing).size()) {
            saveVault(player, vault.withRecovery(record.withOutgoing(CharacterSnapshot.withInventory(outgoing, inventory))));
        }
    }

    private static int freeSlot(ListTag inventory) {
        boolean[] used = new boolean[Inventory.INVENTORY_SIZE];
        for (int i = 0; i < inventory.size(); i++) {
            int slot = Byte.toUnsignedInt(inventory.getCompound(i).getByte("Slot"));
            if (slot < used.length) {
                used[slot] = true;
            }
        }
        for (int slot = 0; slot < used.length; slot++) {
            if (!used[slot]) {
                return slot;
            }
        }
        return -1;
    }

    private static boolean restoreOutgoing(ServerPlayer player, CompoundTag outgoing) {
        try {
            CharacterSnapshot.Contents decoded = CharacterSnapshot.decode(outgoing, player.registryAccess())
                    .orElseThrow(() -> new IllegalStateException("Unreadable outgoing recovery snapshot"));
            Set<Tag> effects = CharacterSnapshot.apply(player, outgoing, decoded);
            float health = refreshVitals(player, outgoing);
            CharacterSnapshot.restoreFire(player, outgoing);
            CharacterSnapshot.verify(player, outgoing, decoded, effects, health, true);
            return true;
        } catch (RuntimeException e) {
            Mitofus.LOGGER.error("Could not restore the outgoing character of {}; retaining the recovery copy", player.getUUID(), e);
            return false;
        }
    }

    private static float refreshVitals(ServerPlayer player, CompoundTag snapshot) {
        ProgressionService.refreshEffects(player);
        return CharacterSnapshot.applyHealth(player, snapshot);
    }

    public static void rememberForcedExit(ServerPlayer player) {
        CharacterVault vault = vault(player);
        Optional<CharacterRecovery> recovery = vault.readRecovery();
        if (!vault.recovering() || recovery.isPresent()) {
            CharacterRecovery record = recovery.orElseGet(() -> new CharacterRecovery(Optional.empty(), Optional.empty(), true));
            saveVault(player, vault.withRecovery(record.withForcedExit()));
        }
    }

    /** Hold the refund with its original character if the connection cannot return there safely. */
    public static boolean deferRefund(ServerPlayer player, ItemStack stack) {
        CharacterVault vault = vault(player);
        Optional<CharacterRecovery> recovery = vault.readRecovery();
        if (recovery.isEmpty() || recovery.get().outgoing().isEmpty()) {
            return false;
        }
        CharacterRecovery record = recovery.get();
        CompoundTag refund = (CompoundTag) stack.save(player.registryAccess());
        saveVault(player, vault.withRecovery(record.withRefund(refund)));
        return true;
    }

    /** Called once during admission, before vanilla publishes the inventory. */
    public static boolean recoverOnLogin(ServerPlayer player) {
        WorldSide savedSide = WorldSide.of(player.level());
        if (!recoverOnLoginAttempt(player)) {
            return false;
        }
        FatigueService.applyOfflineRest(player, savedSide);
        return true;
    }

    private static boolean recoverOnLoginAttempt(ServerPlayer player) {
        CharacterVault vault = vault(player);
        if (!vault.recovering()) {
            return settle(player) != Result.FAILED;
        }
        Optional<CharacterRecovery> saved = vault.readRecovery();
        if (saved.isEmpty() || vault.live().isEmpty()) {
            Mitofus.LOGGER.warn("Cannot decode the recovery record or identify its original side for {}", player.getUUID());
            return false;
        }
        CharacterRecovery record = saved.get();
        if (record.requiresReview()) {
            Mitofus.LOGGER.warn("Character recovery requires operator review for {}", player.getUUID());
            return false;
        }
        try {
            if (!recoverSaved(player, vault, record)) {
                return false;
            }
            if (!record.forcedExit()) {
                return !unsettled(player);
            }
            if (VrHelmetService.retryForcedExit(player)) {
                return !unsettled(player);
            }
            rememberForcedExit(player);
            return false;
        } catch (RuntimeException e) {
            if (record.forcedExit()) {
                rememberForcedExit(player);
            }
            Mitofus.LOGGER.error("Could not retry character recovery for {}", player.getUUID(), e);
            return false;
        }
    }

    private static boolean recoverSaved(ServerPlayer player, CharacterVault vault, CharacterRecovery recovery) {
        WorldSide original = vault.live().orElseThrow();
        Optional<CompoundTag> outgoing = recovery.outgoing();
        if (recovery.origin().isPresent()) {
            CharacterRecovery.Origin origin = recovery.origin().get();
            ServerLevel level = player.server.getLevel(origin.dimension());
            if (level == null || WorldSide.of(level) != original || outgoing.isEmpty()
                    || !Double.isFinite(origin.position().x) || !Double.isFinite(origin.position().y)
                    || !Double.isFinite(origin.position().z) || !Float.isFinite(origin.yaw()) || !Float.isFinite(origin.pitch())) {
                Mitofus.LOGGER.warn("Cannot resolve the saved character origin for {}", player.getUUID());
                return false;
            }
            if (!atOrigin(player, level, origin.position())) {
                CROSSING.set(player);
                try {
                    if (!returnWithProvisionalState(player,
                            () -> WorldSeparation.travel(player, level, origin.position(), origin.yaw(), origin.pitch()))) {
                        return false;
                    }
                } finally {
                    CROSSING.remove();
                }
            }
            if (!atOrigin(player, level, origin.position())) {
                Mitofus.LOGGER.warn("Could not return to the saved character origin for {}", player.getUUID());
                return false;
            }
        }
        if (WorldSide.of(player.level()) != original) {
            // An earlier login or respawn had no known safe origin. Retry from the authoritative outgoing copy.
            CompoundTag incoming = vault.stored().orElseGet(CharacterSnapshot::empty);
            var decoded = CharacterSnapshot.decode(incoming, player.registryAccess());
            return !recovery.forcedExit() && outgoing.isPresent() && decoded.isPresent()
                    && applyIncoming(player, player.serverLevel(), new Prepared(incoming, decoded.get(), outgoing.get())) == Result.SWAPPED;
        }
        ServerLevel source = player.serverLevel();
        if (outgoing.isPresent() && !restoreOutgoing(player, outgoing.get())) {
            return false;
        }
        if (!stillAtRecoverySource(player, source, recovery.origin())) {
            Mitofus.LOGGER.warn("Character restoration changed the saved recovery location for {}", player.getUUID());
            return false;
        }
        if (recovery.refund().isPresent()) {
            var refund = ItemStack.parse(player.registryAccess(), recovery.refund().get());
            if (refund.isEmpty()) {
                return false;
            }
            ItemStack stack = refund.get();
            try {
                if (!player.getInventory().add(stack)) {
                    var drop = player.drop(stack, false);
                    if (drop == null || !drop.isAddedToLevel()) {
                        requireReview(player);
                        return false;
                    }
                }
            } catch (RuntimeException e) {
                requireReview(player);
                throw e;
            }
            if (!stillAtRecoverySource(player, source, recovery.origin())) {
                requireReview(player);
                return false;
            }
        }
        saveVault(player, vault.withoutRecovery());
        return true;
    }

    private static boolean stillAtRecoverySource(ServerPlayer player, ServerLevel source,
                                                  Optional<CharacterRecovery.Origin> origin) {
        return player.level() == source && origin.map(saved -> atOrigin(player, source, saved.position())).orElse(true);
    }

    public static void syncInventory(ServerPlayer player) {
        player.server.getPlayerList().sendAllPlayerInfo(player);
        player.server.getPlayerList().sendActivePlayerEffects(player);
    }

    public static void disconnectIfUnsettled(ServerPlayer player) {
        if (unsettled(player)) {
            disconnectForRecovery(player);
        }
    }

    public static void disconnectForRecovery(ServerPlayer player) {
        Mitofus.LOGGER.warn("Character recovery is blocked for {} in {}. Back up the player save, inspect the raw character vault "
                        + "and the preceding recovery error or travel denial, and repair the cause before reconnecting.",
                player.getUUID(), player.level().dimension().location());
        if (!(player instanceof FakePlayer) && player.connection != null && player.connection.isAcceptingMessages()) {
            Component reason = Component.translatable("message.mitofus.character.recovery_blocked");
            var connection = player.connection.getConnection();
            if (!connection.channel().attr(RECOVERY_DISCONNECT).compareAndSet(null, true)) {
                return;
            }
            if (connection.isMemoryConnection()) {
                // Closing a local channel as soon as the write completes can close its peer before it reads the reason.
                // Stop all incoming traffic and let the client process the disconnect before forcing the close.
                connection.setReadOnly();
                player.connection.send(new ClientboundDisconnectPacket(reason));
                connection.channel().eventLoop().schedule(() -> connection.disconnect(reason), 1, TimeUnit.SECONDS);
            } else {
                player.connection.disconnect(reason);
            }
        }
    }

    private static void onItemUse(PlayerInteractEvent.RightClickItem event) {
        if (event.getEntity() instanceof ServerPlayer player && unsettled(player)) {
            event.setCanceled(true);
        }
    }

    private static void onPickup(ItemEntityPickupEvent.Pre event) {
        if (event.getPlayer() instanceof ServerPlayer player && unsettled(player)) {
            event.setCanPickup(TriState.FALSE);
        }
    }

    private static void onDamage(LivingIncomingDamageEvent event) {
        if ((event.getEntity() instanceof ServerPlayer victim && unsettled(victim))
                || (event.getSource().getEntity() instanceof ServerPlayer attacker && unsettled(attacker))) {
            event.setCanceled(true);
        }
    }

    private static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && unsettled(player)) {
            event.setCanceled(true);
        }
    }

    // Safety nets for the crossings that do not go through WorldSeparation.cross. Fake players (other mods') are left alone.

    private static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !(player instanceof FakePlayer) && !crossing(player)) {
            boolean withheld = unsettled(player);
            if (settle(player) == Result.FAILED) {
                disconnectForRecovery(player);
            } else if (withheld) {
                syncInventory(player);
            }
        }
    }

    private static void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && !(player instanceof FakePlayer)) {
            boolean withheld = unsettled(player);
            if (settle(player) == Result.FAILED) {
                disconnectForRecovery(player);
            } else if (withheld) {
                player.initInventoryMenu();
            }
        }
    }
}
