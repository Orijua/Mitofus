package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.core.config.BossBalance;
import com.orijua.mitofus.feature.world.MitofusWorld;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Marker;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;

/**
 * Tells each player who walks up to the cracked stone of the Field of the Fallen, above the hotbar, whether the Lord of the
 * Bones is ready ({@link StoneReadiness}). It only reads what {@link BossRising} keeps in the stone and never changes the
 * encounter. What was told lives in memory. The numbers are the {@code readiness} part of {@code boss/bone_lord.json}.
 */
public final class FallenFieldReadiness {
    /** How long the game keeps a message above the hotbar. */
    private static final int MESSAGE_TICKS = 60;
    private static final FallenFieldReadiness LIVE = new FallenFieldReadiness((player, text) -> player.displayClientMessage(text, true));

    private final Map<UUID, ReadinessWatch> watches = new HashMap<>();
    private final BiConsumer<Player, Component> tell;

    /** With {@code tell} as the way to reach a player (game tests record it). */
    public FallenFieldReadiness(BiConsumer<Player, Component> tell) {
        this.tell = tell;
    }

    /** Its check runs at a lower priority than {@link BossRising}'s, in the same tick, so it always sees a warning that starts. */
    public static void register(IEventBus gameBus) {
        gameBus.addListener(EventPriority.LOW, (LevelTickEvent.Post event) -> {
            if (event.getLevel() instanceof ServerLevel level && MitofusWorld.is(level) && level.getGameTime() % BossRising.CHECK_TICKS == 0) {
                LIVE.tick(level, level.players(), BossRising.isNight(level.getDayTime()));
            }
        });
        gameBus.addListener((PlayerEvent.PlayerLoggedOutEvent event) -> LIVE.forget(event.getEntity()));
        gameBus.addListener((PlayerEvent.PlayerChangedDimensionEvent event) -> LIVE.forget(event.getEntity()));
        gameBus.addListener((ServerStoppedEvent event) -> LIVE.watches.clear());
    }

    /** Drops what the player was told. */
    public void forget(Player player) {
        watches.remove(player.getUUID());
    }

    /** One check of {@code players} (the level's, or a test's), right after the one of {@link BossRising}. */
    public void tick(ServerLevel level, List<? extends Player> players, boolean night) {
        BossBalance balance = BossBalance.boneLord();
        for (Player player : players) {
            Marker stone = player.isAlive() && !player.isSpectator() && player.level() == level
                    ? nearestStone(level, player, balance.readiness().againRadius()) : null;
            if (stone == null) {
                ReadinessWatch watch = watches.get(player.getUUID());
                if (watch != null) {
                    watch.leave();
                }
                continue;
            }
            StoneReadiness state = read(level, stone, night);
            if (state == null) {
                continue;
            }
            StoneReadiness news = watches.computeIfAbsent(player.getUUID(), id -> new ReadinessWatch()).check(
                    Math.sqrt(player.distanceToSqr(stone)), state, warning(level, stone, balance.rising()), level.getGameTime(), balance.readiness());
            if (news != null) {
                tell.accept(player, Component.translatable(news.messageKey()));
            }
        }
    }

    private static @Nullable Marker nearestStone(ServerLevel level, Player player, double radius) {
        return FallenFieldRising.stonesNear(level, player.getX(), player.getY(), player.getZ(), radius).stream()
                .min(Comparator.comparingDouble(player::distanceToSqr)).orElse(null);
    }

    /** The state of {@code stone}, without changing or loading anything; null while the entities around it are still loading. */
    public static @Nullable StoneReadiness read(ServerLevel level, Marker stone, boolean night) {
        CompoundTag data = stone.getPersistentData();
        boolean remembered = data.hasUUID(BossRising.BOSS);
        boolean found = BossRising.bossOf(level, stone).isPresent();
        if (remembered && !found && !BossRising.entitiesLoadedAround(level, stone)) {
            return null;
        }
        return StoneReadiness.of(data.contains(BossRising.RISING_AT), found, remembered,
                level.getGameTime() < data.getLong(BossRising.REST_UNTIL), night || !FallenFieldRising.SITE.nightOnly());
    }

    private static ReadinessWatch.Warning warning(ServerLevel level, Marker stone, BossBalance.Rising rising) {
        CompoundTag data = stone.getPersistentData();
        if (data.contains(BossRising.RISING_AT)) {
            long since = level.getGameTime() - (data.getLong(BossRising.RISING_AT) - rising.warningSeconds() * 20L);
            return since == 0 ? ReadinessWatch.Warning.TREMBLES_NOW : onScreen(since);
        }
        // The boss is made at the moment its rising is told, so its age is the age of that message.
        return BossRising.bossOf(level, stone).map((Mob boss) -> onScreen(boss.tickCount)).orElse(ReadinessWatch.Warning.NONE);
    }

    private static ReadinessWatch.Warning onScreen(long ticksSince) {
        return ticksSince < MESSAGE_TICKS ? ReadinessWatch.Warning.ON_SCREEN : ReadinessWatch.Warning.NONE;
    }
}
