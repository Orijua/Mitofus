package com.orijua.mitofus.feature.equipment.option;

import com.mojang.serialization.MapCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** Heals the wielder when a hit kills, e.g. the Pilgrim's Blade. The value is the health restored (2 = one heart). */
public record HealOnKillOptionEffect() implements OptionEffect {
    public static final MapCodec<HealOnKillOptionEffect> CODEC = MapCodec.unit(new HealOnKillOptionEffect());

    @Override
    public OptionEffectType type() {
        return OptionEffectType.HEAL_ON_KILL;
    }

    @Override
    public Component formatValue(float value) {
        return Component.literal(String.format("+%.0f", value));
    }

    @Override
    public void onHit(ServerPlayer attacker, LivingEntity target, float damageDealt, float value) {
        if (target.isDeadOrDying()) {
            attacker.heal(value);
        }
    }
}
