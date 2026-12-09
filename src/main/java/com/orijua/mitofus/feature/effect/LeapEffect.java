package com.orijua.mitofus.feature.effect;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Throws the caster along the ground, away from where it looks ({@code backward}, the default) or towards it, e.g.
 * {"type": "leap", "strength": 1.2, "lift": 0.35}. {@code strength} is the horizontal push (about 4 blocks per point on flat
 * ground) and {@code lift} the upward one. It never hurts anyone.
 */
public record LeapEffect(double strength, double lift, boolean backward) implements Effect {
    public static final MapCodec<LeapEffect> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.doubleRange(0.1, 4).fieldOf("strength").forGetter(LeapEffect::strength),
            Codec.doubleRange(0, 2).optionalFieldOf("lift", 0.35).forGetter(LeapEffect::lift),
            Codec.BOOL.optionalFieldOf("backward", true).forGetter(LeapEffect::backward)
    ).apply(instance, LeapEffect::new));

    @Override
    public EffectType type() {
        return EffectType.LEAP;
    }

    /** The push this leap gives a caster looking along {@code look}: flat, away from it when backward. */
    public Vec3 push(Vec3 look) {
        Vec3 flat = new Vec3(look.x, 0, look.z);
        Vec3 along = flat.lengthSqr() < 1.0E-6 ? Vec3.ZERO : flat.normalize().scale(backward ? -strength : strength);
        return new Vec3(along.x, lift, along.z);
    }

    @Override
    public boolean apply(EffectContext context) {
        LivingEntity caster = context.caster();
        caster.setDeltaMovement(push(context.direction()));
        caster.hurtMarked = true; // a player's client only moves when told
        caster.fallDistance = 0;
        return true;
    }
}
