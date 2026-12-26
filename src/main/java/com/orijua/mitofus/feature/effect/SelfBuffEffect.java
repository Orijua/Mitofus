package com.orijua.mitofus.feature.effect;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.feature.form.FormContributions;
import com.orijua.mitofus.feature.vfx.Vfx;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import net.minecraft.world.effect.MobEffectInstance;

import java.util.List;
import java.util.Optional;

/**
 * Applies vanilla potion effects to the caster, e.g. {"id": "minecraft:resistance", "amplifier": 1, "duration": 200}.
 * Optional {@code vfx.cast} replaces the default look (the iron armour equip sound).
 */
public record SelfBuffEffect(List<MobEffectInstance> effects, int durationPerLevel, Optional<Vfx> vfx) implements Effect {
    /** Radius of a buff's activation ring, in blocks: visual only. */
    public static final double BUFF_RING_RADIUS = 1.5;


    public SelfBuffEffect(List<MobEffectInstance> effects) {
        this(effects, 0, Optional.empty());
    }


    public static final MapCodec<SelfBuffEffect> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            MobEffectInstance.CODEC.listOf().fieldOf("effects").forGetter(SelfBuffEffect::effects),
            // Mastery: ticks added to every effect for each skill level above the first.
            Codec.intRange(0, 72000).optionalFieldOf("duration_per_level", 0).forGetter(SelfBuffEffect::durationPerLevel),
            Vfx.CODEC.optionalFieldOf("vfx").forGetter(SelfBuffEffect::vfx)
    ).apply(instance, SelfBuffEffect::new));

    @Override
    public EffectType type() {
        return EffectType.SELF_BUFF;
    }

    @Override
    public boolean apply(EffectContext context) {
        int extra = durationPerLevel * (context.skillLevel() - 1);
        for (MobEffectInstance effect : effects) {
            if (effect.getEffect().value().isInstantenous()) {
                // An instant effect (Instant Health) happens now, as a potion would do it, instead of waiting for the next tick.
                FormContributions.heal(context.caster(), context.caster(), () -> effect.getEffect().value()
                        .applyInstantenousEffect(context.caster(), context.caster(), context.caster(), effect.getAmplifier(), 1.0));
                continue;
            }
            context.caster().addEffect(new MobEffectInstance(effect.getEffect(), effect.getDuration() + extra,
                    effect.getAmplifier(), effect.isAmbient(), effect.isVisible(), effect.showIcon()));
        }
        // The 1.5-block reach is only the size of the activation ring drawn around the caster.
        VfxEvents.cast(context.caster(), vfx, VfxEvents.DEFAULT_SELF_BUFF, context.position(), context.direction(), BUFF_RING_RADIUS, 0,
                Optional.empty(), context.skillLevel());
        return true;
    }
}
