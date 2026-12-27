package com.orijua.mitofus.feature.effect;

import com.orijua.mitofus.core.config.SurpriseHitBalance;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * The private sign of {@link BonusType#DAMAGE_VS_UNAWARE}: a creature that never targets the player would show it on every
 * hit, so each one shows it again only after {@link SurpriseHitBalance#repeatSeconds()}. Only in memory.
 */
public final class SurpriseHits {
    /** Attacker, creature and the server tick its sign last showed. Those whose wait is over go with the attacker's next sign. */
    private static final Map<UUID, Map<UUID, Long>> SHOWN = new HashMap<>();

    private SurpriseHits() {
    }

    static void register(IEventBus gameBus) {
        gameBus.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> forget(event.getEntity().getUUID()));
        gameBus.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> forget(event.getEntity().getUUID()));
        // Last, so a death that another listener cancels forgets nothing.
        gameBus.addListener(EventPriority.LOWEST, (LivingDeathEvent event) -> forget(event.getEntity().getUUID()));
        gameBus.addListener((ServerStoppedEvent event) -> SHOWN.clear());
    }

    /** The damage of a hit that got the bonus landed on {@code target}. */
    static void landed(ServerPlayer attacker, LivingEntity target) {
        // An arrow can land after its archer died, left or went to another world, where the target's place means nothing.
        if (attacker.isAlive() && attacker.level() == target.level()
                && shows(attacker.getUUID(), target.getUUID(), attacker.server.getTickCount(), SurpriseHitBalance.current().repeatTicks())) {
            VfxEvents.onToSelf(attacker, VfxEvents.SURPRISE_HIT, target);
        }
    }

    /** Whether the sign shows at {@code now}; if so, the wait starts. */
    static boolean shows(UUID attacker, UUID target, long now, int waitTicks) {
        Map<UUID, Long> shown = SHOWN.computeIfAbsent(attacker, id -> new HashMap<>());
        shown.values().removeIf(at -> now - at >= waitTicks);
        return shown.putIfAbsent(target, now) == null;
    }

    static void forget(UUID attacker) {
        SHOWN.remove(attacker);
    }

    /** Whether anything is kept for {@code attacker}. For tests. */
    public static boolean remembers(UUID attacker) {
        return SHOWN.containsKey(attacker);
    }
}
