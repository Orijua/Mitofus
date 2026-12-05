package com.orijua.mitofus.feature.equipment.option;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Less damage of one kind while worn, e.g. {"type": "damage_reduction", "damage": "minecraft:is_projectile"}.
 * The rolled value is the share of the original damage removed (0.1 = 10%). Several pieces add up: four pieces at
 * 10% take 40% off, never below zero.
 */
public record DamageReductionOptionEffect(TagKey<DamageType> damage) implements OptionEffect {
    public static final MapCodec<DamageReductionOptionEffect> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            TagKey.codec(Registries.DAMAGE_TYPE).fieldOf("damage").forGetter(DamageReductionOptionEffect::damage)
    ).apply(instance, DamageReductionOptionEffect::new));

    @Override
    public OptionEffectType type() {
        return OptionEffectType.DAMAGE_REDUCTION;
    }

    @Override
    public Component formatValue(float value) {
        return Component.literal(String.format("-%.0f%%", value * 100));
    }

    @Override
    public void onWearerHurt(ServerPlayer wearer, LivingIncomingDamageEvent event, float value) {
        if (event.getSource().is(damage)) {
            event.setAmount(reduced(event.getAmount(), event.getContainer().getOriginalDamage(), value));
        }
    }

    /** {@code amount} minus {@code share} of the original damage, so pieces add up instead of compounding. */
    public static float reduced(float amount, float original, float share) {
        return Math.max(0, amount - original * share);
    }
}
