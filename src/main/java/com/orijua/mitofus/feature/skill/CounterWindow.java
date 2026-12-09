package com.orijua.mitofus.feature.skill;

import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.effect.AfterBlockCondition;
import com.orijua.mitofus.feature.progression.ClassSlot;
import com.orijua.mitofus.feature.talent.SkillVariants;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The short chance to counter after a real block. A melee blow stopped by a raised shield opens a window for the player who
 * uses a counter variant (a skill with an {@code after_block} condition); casting that skill on the attacker inside the
 * window consumes it. Blocking itself never attacks. Server-only and not saved: a restart or reconnect simply closes it.
 */
public final class CounterWindow {
    /** The attacker whose blow was blocked and the first game tick at which the window is closed. */
    record Open(UUID attacker, long closesAt) {
    }

    private static final Map<UUID, Open> OPEN = new ConcurrentHashMap<>();

    private CounterWindow() {
    }

    /** Whether a window opened with {@code closesAt} is still open at {@code now}: open for exactly its length in ticks. */
    public static boolean isOpen(long now, long closesAt) {
        return now < closesAt;
    }

    /** Opens (or refreshes, never stacks) the player's window against {@code attacker} for {@code ticks}. */
    public static void open(ServerPlayer player, LivingEntity attacker, int ticks) {
        OPEN.put(player.getUUID(), new Open(attacker.getUUID(), player.level().getGameTime() + ticks));
    }

    /** The attacker the player may counter now, if the window is open and the attacker is still in the level. */
    public static Optional<LivingEntity> attacker(ServerPlayer player) {
        Open open = OPEN.get(player.getUUID());
        if (open == null) {
            return Optional.empty();
        }
        if (!isOpen(player.level().getGameTime(), open.closesAt())) {
            OPEN.remove(player.getUUID(), open);
            return Optional.empty();
        }
        return ((ServerLevel) player.level()).getEntity(open.attacker()) instanceof LivingEntity living
                ? Optional.of(living) : Optional.empty();
    }

    /** Ends the window: one counter per block, and switching variants clears it. */
    public static void close(ServerPlayer player) {
        OPEN.remove(player.getUUID());
    }

    /**
     * Runs after the shield options (low priority), so a block they add (the Wall Pavise from behind) counts too. Only a melee
     * blow from a living attacker stopped by a raised shield opens a window; projectiles and passive block chances do not.
     */
    static void onShieldBlock(LivingShieldBlockEvent event) {
        if (!event.getBlocked() || !(event.getEntity() instanceof ServerPlayer player)
                || !player.isUsingItem() || !player.getUseItem().canPerformAction(ItemAbilities.SHIELD_BLOCK)) {
            return;
        }
        if (!(event.getDamageSource().getEntity() instanceof LivingEntity attacker) || attacker == player
                || event.getDamageSource().getDirectEntity() != attacker) {
            return;
        }
        counter(player).ifPresent(counter -> {
            open(player, attacker, counter.windowTicks());
            player.displayClientMessage(Component.translatable("message.mitofus.counter_ready", counter.name()), true);
            player.level().playSound(null, player.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 0.4f, 1.8f);
        });
    }

    /** A counter variant the player uses now: its name and window length. */
    private record Counter(Component name, int windowTicks) {
    }

    private static Optional<Counter> counter(ServerPlayer player) {
        // A counter is either a bought variant (the swordsman's Counterblow) or a skill a held branch gives (the cleric's Shield Bash).
        List<ResourceLocation> candidates = new ArrayList<>(SkillVariants.activeSkills(player));
        for (ClassSlot held : player.getData(ModAttachments.PLAYER_CLASSES).slots()) {
            Definitions.get(player.level(), ModDatapackRegistries.PLAYER_CLASS, held.classId())
                    .ifPresent(branch -> candidates.addAll(branch.skills()));
        }
        for (ResourceLocation id : candidates) {
            Optional<Counter> found = SkillService.definition(player, id).flatMap(skill -> skill.conditions().stream()
                    .filter(AfterBlockCondition.class::isInstance)
                    .map(AfterBlockCondition.class::cast)
                    .findFirst()
                    .map(after -> new Counter(skill.name(), after.windowTicks())));
            if (found.isPresent()) {
                return found;
            }
        }
        return Optional.empty();
    }
}
