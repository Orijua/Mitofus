package com.orijua.mitofus.feature.danger;

import com.orijua.mitofus.core.config.DangerNoticeBalance;
import com.orijua.mitofus.core.config.OutsideBalance.LevelRange;
import com.orijua.mitofus.feature.mob.MobLevelEvents;
import com.orijua.mitofus.feature.notification.NotificationEvents;
import com.orijua.mitofus.feature.notification.SystemNotification.Kind;
import com.orijua.mitofus.feature.progression.ClassService;
import com.orijua.mitofus.feature.progression.ClassSlot;
import com.orijua.mitofus.feature.progression.PlayerClasses;
import com.orijua.mitofus.feature.world.MitofusWorld;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Tells a player who enters land of Mitofus whose ordinary enemies are clearly above their level, once, with a system window
 * only they see. It never stops them. The rule is in {@link LandDanger} and {@link LandWatch}, the numbers in
 * {@link DangerNoticeBalance}. The client can turn the notice off.
 */
public final class DangerNotices {
    private static final int TICKS_PER_SECOND = 20;
    private static final Map<UUID, LandWatch> WATCHES = new HashMap<>();

    private DangerNotices() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player && player.tickCount % TICKS_PER_SECOND == 0) {
                check(player, player.server.getTickCount());
            }
        });
        gameBus.addListener((PlayerEvent.PlayerRespawnEvent event) -> arrived(event.getEntity().getUUID()));
        gameBus.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> forget(event.getEntity().getUUID()));
        gameBus.addListener((ServerStoppedEvent event) -> WATCHES.clear());
    }

    /** The player was put somewhere else (the coach, a respawn): wherever that is, they have just entered it. */
    public static void arrived(UUID player) {
        LandWatch watch = WATCHES.get(player);
        if (watch != null) {
            watch.leave();
        }
    }

    /** Drops everything remembered about the player. */
    public static void forget(UUID player) {
        WATCHES.remove(player);
    }

    /** The check of one second at server tick {@code now}. */
    public static void check(ServerPlayer player, long now) {
        if (!counts(player)) {
            arrived(player.getUUID());
            return;
        }
        LevelRange land = MobLevelEvents.tierAt(player.serverLevel(), player.blockPosition()).levels();
        int level = highestClassLevel(ClassService.classes(player));
        LandDanger danger = WATCHES.computeIfAbsent(player.getUUID(), id -> new LandWatch())
                .check(land, level, now, DangerNoticeBalance.current());
        if (danger != LandDanger.NONE) {
            NotificationEvents.send(player, danger == LandDanger.RED ? Kind.VERY_DANGEROUS_LAND : Kind.DANGEROUS_LAND, List.of(
                    Component.translatable("notification.mitofus.dangerous_land.body", land.minLevel(), land.maxLevel(), level)));
        }
    }

    private static boolean counts(ServerPlayer player) {
        return player.isAlive() && !player.isCreative() && !player.isSpectator()
                && MitofusWorld.is(player.level()) && player.level().getDifficulty() != Difficulty.PEACEFUL;
    }

    /** The highest level among all the player's branches, the set-aside ones too; a player with no class counts as level 1. */
    static int highestClassLevel(PlayerClasses classes) {
        return Math.max(1, Stream.concat(classes.slots().stream(), classes.dormantBranches().stream())
                .mapToInt(ClassSlot::classLevel).max().orElse(1));
    }
}
