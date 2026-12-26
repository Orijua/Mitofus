package com.orijua.mitofus.feature.effect;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.feature.form.FormContributions;
import com.orijua.mitofus.feature.vfx.Vfx;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Gives {@code effects} to the caster and to every other living player within {@code radius} blocks (a healer's aura), e.g.
 * {"type": "area_buff", "radius": 6, "effects": [{"id": "minecraft:regeneration", "amplifier": 1, "duration": 160}]}. Alone, it
 * works like a self buff. Instant effects (Instant Health) happen at once. {@code duration_per_level} and {@code vfx.cast} work as
 * in {@link SelfBuffEffect}.
 */
public record AreaBuffEffect(double radius, List<MobEffectInstance> effects, int durationPerLevel, Optional<Vfx> vfx) implements Effect {
    public static final MapCodec<AreaBuffEffect> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.doubleRange(1, 32).fieldOf("radius").forGetter(AreaBuffEffect::radius),
            MobEffectInstance.CODEC.listOf().fieldOf("effects").forGetter(AreaBuffEffect::effects),
            Codec.intRange(0, 72000).optionalFieldOf("duration_per_level", 0).forGetter(AreaBuffEffect::durationPerLevel),
            Vfx.CODEC.optionalFieldOf("vfx").forGetter(AreaBuffEffect::vfx)
    ).apply(instance, AreaBuffEffect::new));

    @Override
    public EffectType type() {
        return EffectType.AREA_BUFF;
    }

    /** The caster first, then the other living players among {@code candidates} within the radius. */
    public List<LivingEntity> receivers(LivingEntity caster, List<? extends Player> candidates) {
        List<LivingEntity> receivers = new ArrayList<>();
        receivers.add(caster);
        for (Player player : candidates) {
            if (player != caster && player.isAlive() && !player.isSpectator() && player.distanceTo(caster) <= radius) {
                receivers.add(player);
            }
        }
        return receivers;
    }

    @Override
    public boolean apply(EffectContext context) {
        int extra = durationPerLevel * (context.skillLevel() - 1);
        for (LivingEntity receiver : receivers(context.caster(), context.level().players())) {
            for (MobEffectInstance effect : effects) {
                if (effect.getEffect().value().isInstantenous()) {
                    FormContributions.heal(context.caster(), receiver, () -> effect.getEffect().value()
                            .applyInstantenousEffect(context.caster(), context.caster(), receiver, effect.getAmplifier(), 1.0));
                } else {
                    receiver.addEffect(new MobEffectInstance(effect.getEffect(), effect.getDuration() + extra,
                            effect.getAmplifier(), effect.isAmbient(), effect.isVisible(), effect.showIcon()), context.caster());
                }
            }
        }
        VfxEvents.cast(context.caster(), vfx, VfxEvents.DEFAULT_SELF_BUFF, context.position(), context.direction(), radius, 0,
                Optional.empty(), context.skillLevel());
        return true;
    }
}
