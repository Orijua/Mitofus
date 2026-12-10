package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.core.event.MitofusPlayerEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import javax.annotation.Nullable;

/** A player killed a non-player mob. Posted after the kill XP is awarded. */
public final class MobKilledEvent extends MitofusPlayerEvent {
    private final LivingEntity victim;
    private final @Nullable DamageSource source;

    public MobKilledEvent(ServerPlayer player, LivingEntity victim) {
        this(player, victim, null);
    }

    /**
     * {@code source} is the killing blow. Read it here, not from {@code victim.getLastDamageSource()}: vanilla records the
     * last damage source only after the death, so during this event it still holds the previous hit (or nothing).
     */
    public MobKilledEvent(ServerPlayer player, LivingEntity victim, @Nullable DamageSource source) {
        super(player);
        this.victim = victim;
        this.source = source;
    }

    public LivingEntity victim() {
        return victim;
    }

    /** The killing blow, or null for a simulated kill. */
    public @Nullable DamageSource source() {
        return source;
    }
}
