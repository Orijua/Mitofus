package com.orijua.mitofus.feature.training;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.TraceableEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import javax.annotation.Nullable;

/**
 * When the things a player sends off (arrows, fireballs, potions and the clouds they leave) were launched, so that one from
 * before a round cannot touch the dummy during it. The time is kept on the entity and saved with it. The game does not say which
 * arrow or potion lit a creature or put a status on it, but they only do it in their own tick: {@link #acting} is that one.
 */
final class Shots {
    private static final String LAUNCHED = "mitofus.launched";

    /** The launched thing whose tick is running now. Server thread only. */
    private static @Nullable Entity acting;

    private Shots() {
    }

    static void register(IEventBus gameBus) {
        gameBus.addListener(EventPriority.LOWEST, Shots::onJoin);
        gameBus.addListener(EventPriority.LOWEST, (EntityTickEvent.Pre event) -> {
            if (!event.getEntity().level().isClientSide) {
                acting = isLaunched(event.getEntity()) ? event.getEntity() : null;
            }
        });
        gameBus.addListener((EntityTickEvent.Post event) -> {
            if (!event.getEntity().level().isClientSide) {
                acting = null;
            }
        });
    }

    private static boolean isLaunched(Entity entity) {
        return entity instanceof TraceableEntity && !(entity instanceof ItemEntity);
    }

    private static void onJoin(EntityJoinLevelEvent event) {
        Entity entity = event.getEntity();
        // Not one loaded from disk with no time on it: when it was launched is not known any more.
        if (event.getLevel().isClientSide() || event.loadedFromDisk() || !isLaunched(entity) || entity.getPersistentData().contains(LAUNCHED)
                || !(((TraceableEntity) entity).getOwner() instanceof ServerPlayer)) {
            return;
        }
        // The cloud of a lingering potion is as old as the potion.
        entity.getPersistentData().putLong(LAUNCHED, acting != null ? launchedAt(acting) : event.getLevel().getGameTime());
    }

    /** The game time {@code entity} was launched at; before any round when that is not known. */
    private static long launchedAt(Entity entity) {
        if (entity.getPersistentData().contains(LAUNCHED)) {
            return entity.getPersistentData().getLong(LAUNCHED);
        }
        // What has no owner to ask (a trident's lightning) does not outlive a few ticks.
        return isLaunched(entity) ? Long.MIN_VALUE : entity.level().getGameTime() - entity.tickCount;
    }

    /** Whether {@code entity}, which dealt a blow, was launched before {@code time}. */
    static boolean before(long time, Entity entity) {
        return launchedAt(entity) < time;
    }

    /** Whether what is happening now is the doing of something launched before {@code time}. */
    static boolean actingBefore(long time) {
        return acting != null && before(time, acting);
    }
}
