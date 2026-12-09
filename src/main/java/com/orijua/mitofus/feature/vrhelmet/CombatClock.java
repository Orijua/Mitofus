package com.orijua.mitofus.feature.vrhelmet;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;

import java.util.Map;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * When each player last dealt or took effective damage (server tick). Forms and the village chief's branch change use it
 * to refuse a change in the middle of a fight. Only in memory.
 */
public final class CombatClock {
    private static final Map<UUID, Long> LAST_COMBAT = new ConcurrentHashMap<>();

    private CombatClock() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(CombatClock::onDamaged);
        gameBus.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                forget(player);
            }
        });
        gameBus.addListener((ServerStoppingEvent event) -> forgetAll());
        gameBus.addListener((ServerStartingEvent event) -> forgetAll());
    }

    private static void onDamaged(LivingDamageEvent.Post event) {
        if (event.getNewDamage() <= 0) {
            return;
        }
        if (event.getEntity() instanceof ServerPlayer victim) {
            mark(victim, victim.server.getTickCount());
        }
        Entity source = event.getSource().getEntity();
        if (source instanceof ServerPlayer attacker && source != event.getEntity()) {
            mark(attacker, attacker.server.getTickCount());
        }
    }

    public static void mark(ServerPlayer player, long tick) {
        LAST_COMBAT.put(player.getUUID(), tick);
    }

    public static OptionalLong last(ServerPlayer player) {
        Long last = LAST_COMBAT.get(player.getUUID());
        return last == null ? OptionalLong.empty() : OptionalLong.of(last);
    }

    /** Whether the player dealt or took damage less than {@code seconds} ago (a hit exactly {@code seconds * 20} ticks ago no longer counts). */
    public static boolean inCombat(ServerPlayer player, int seconds) {
        OptionalLong last = last(player);
        return last.isPresent() && player.server.getTickCount() - last.getAsLong() < seconds * 20L;
    }

    public static void forget(ServerPlayer player) {
        LAST_COMBAT.remove(player.getUUID());
    }

    public static void forgetAll() {
        LAST_COMBAT.clear();
    }
}
