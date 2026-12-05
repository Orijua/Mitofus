package com.orijua.mitofus.feature.equipment.option;

import com.mojang.serialization.MapCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;

/** More damage at night, e.g. the Taifa Sword. The value is the bonus (0.15 = +15%). */
public record NightDamageOptionEffect() implements OptionEffect {
    public static final MapCodec<NightDamageOptionEffect> CODEC = MapCodec.unit(new NightDamageOptionEffect());

    @Override
    public OptionEffectType type() {
        return OptionEffectType.NIGHT_DAMAGE;
    }

    @Override
    public Component formatValue(float value) {
        return Component.literal(String.format("+%.0f%%", value * 100));
    }

    @Override
    public float outgoingDamage(ServerPlayer attacker, LivingEntity target, float amount, float value) {
        return attacker.level().isNight() ? amount * (1 + value) : amount;
    }
}
