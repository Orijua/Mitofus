package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.core.registry.ModAttachments;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Keeps {@link ModAttachments#BOSS_LOOK} in step with each boss's element and phase, so the players who see it draw its
 * aura. It changes only when the phase does (and once when the boss first ticks): a few bytes per change, never per tick.
 */
public final class BossLooks {
    private BossLooks() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener((EntityTickEvent.Post event) -> refresh(event.getEntity()));
    }

    /** Sends the look only if it changed. Server side, bosses only. */
    public static void refresh(Entity entity) {
        if (!(entity instanceof BossMob boss) || entity.level().isClientSide()) {
            return;
        }
        BossLook look = BossLook.of(boss);
        if (!look.equals(entity.getExistingData(ModAttachments.BOSS_LOOK).orElse(BossLook.NONE))) {
            entity.setData(ModAttachments.BOSS_LOOK, look);
        }
    }
}
