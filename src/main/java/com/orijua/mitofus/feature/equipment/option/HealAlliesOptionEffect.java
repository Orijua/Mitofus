package com.orijua.mitofus.feature.equipment.option;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.feature.form.FormContributions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * A hit heals the wielder and every player around, then the weapon rests, e.g. the Hermitage Morning Star:
 * {"type": "heal_allies", "radius": 4, "cooldown": 80}. The value is the health restored (1 = half a heart).
 */
public record HealAlliesOptionEffect(double radius, int cooldown) implements OptionEffect {
    public static final MapCodec<HealAlliesOptionEffect> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.doubleRange(1, 32).fieldOf("radius").forGetter(HealAlliesOptionEffect::radius),
            Codec.intRange(0, 12_000).optionalFieldOf("cooldown", 0).forGetter(HealAlliesOptionEffect::cooldown)
    ).apply(instance, HealAlliesOptionEffect::new));

    @Override
    public OptionEffectType type() {
        return OptionEffectType.HEAL_ALLIES;
    }

    @Override
    public Component formatValue(float value) {
        return Component.literal(String.format("+%.0f", value));
    }

    @Override
    public void onHit(ServerPlayer attacker, LivingEntity target, float damageDealt, float value) {
        if (OptionCooldowns.resting(attacker)) {
            return;
        }
        FormContributions.heal(attacker, attacker, () -> attacker.heal(value));
        for (Player ally : attacker.level().getEntitiesOfClass(Player.class, attacker.getBoundingBox().inflate(radius),
                p -> p != attacker && p.isAlive() && !p.isSpectator() && p.distanceTo(attacker) <= radius)) {
            FormContributions.heal(attacker, ally, () -> ally.heal(value));
        }
        OptionCooldowns.rest(attacker, cooldown);
    }
}
