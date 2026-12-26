package com.orijua.mitofus.feature.effect;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.feature.vfx.Vfx;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;

/**
 * Shoots real arrows where the caster looks, as a fully drawn bow would, e.g.
 * {"type": "arrow_shot", "damage_multiplier": 1.6, "pierce": 2}. Each arrow's base damage is the vanilla 2 times
 * {@code damage_multiplier} (plus {@code damage_multiplier_per_level} for each mastery level above the first), raised by
 * {@code dexterity_scaling} per point of Dexterity; {@code pierce} is how many extra creatures it passes through,
 * {@code count} arrows fan out a little, and {@code target_effects} go to whoever an arrow hits. The arrows cannot be picked up.
 * {@code mirror_seconds} above 0 makes it a Mirror Arrow ({@link MirrorArrow}): the creature it hits is marked for that long, and
 * the caster's next melee hit is repeated on it at {@code mirror_share} of its damage.
 */
public record ArrowShotEffect(int count, double damageMultiplier, double damageMultiplierPerLevel, double dexterityScaling, int pierce,
                              double speed, List<MobEffectInstance> targetEffects, Optional<Vfx> vfx, int mirrorSeconds,
                              double mirrorShare) implements Effect {
    public static final MapCodec<ArrowShotEffect> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.intRange(1, 10).optionalFieldOf("count", 1).forGetter(ArrowShotEffect::count),
            Codec.doubleRange(0, 20).optionalFieldOf("damage_multiplier", 1.0).forGetter(ArrowShotEffect::damageMultiplier),
            Codec.doubleRange(0, 10).optionalFieldOf("damage_multiplier_per_level", 0.0).forGetter(ArrowShotEffect::damageMultiplierPerLevel),
            Codec.DOUBLE.optionalFieldOf("dexterity_scaling", 0.0).forGetter(ArrowShotEffect::dexterityScaling),
            Codec.intRange(0, 10).optionalFieldOf("pierce", 0).forGetter(ArrowShotEffect::pierce),
            Codec.doubleRange(0.5, 5).optionalFieldOf("speed", 3.0).forGetter(ArrowShotEffect::speed),
            MobEffectInstance.CODEC.listOf().optionalFieldOf("target_effects", List.of()).forGetter(ArrowShotEffect::targetEffects),
            Vfx.CODEC.optionalFieldOf("vfx").forGetter(ArrowShotEffect::vfx),
            Codec.intRange(0, 60).optionalFieldOf("mirror_seconds", 0).forGetter(ArrowShotEffect::mirrorSeconds),
            Codec.doubleRange(0, 5).optionalFieldOf("mirror_share", 1.0).forGetter(ArrowShotEffect::mirrorShare)
    ).apply(instance, ArrowShotEffect::new));

    @Override
    public EffectType type() {
        return EffectType.ARROW_SHOT;
    }

    /** The base damage of each arrow for a caster with {@code dexterity} at mastery {@code skillLevel}, before the talent magnitude. */
    public double baseDamage(int dexterity, int skillLevel) {
        return EffectRules.arrowDamage(damageMultiplier, damageMultiplierPerLevel, dexterityScaling, dexterity, skillLevel);
    }

    @Override
    public boolean apply(EffectContext context) {
        LivingEntity caster = context.caster();
        Vec3 look = context.direction();
        double damage = context.magnitude() * baseDamage(context.casterStats().dexterity(), context.skillLevel());
        for (int i = 0; i < count; i++) {
            double spread = EffectRules.projectileSpread(i, count);
            Vec3 direction = look.add(-look.z * spread, 0, look.x * spread).normalize();
            Arrow arrow = new Arrow(context.level(), caster, new ItemStack(Items.ARROW), null);
            arrow.setPos(caster.getX(), caster.getEyeY() - 0.1, caster.getZ());
            arrow.shoot(direction.x, direction.y, direction.z, (float) speed, 0.0f);
            arrow.setBaseDamage(damage / speed); // vanilla multiplies by the speed on impact
            arrow.setCritArrow(true);
            arrow.setPierceLevel((byte) pierce);
            arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
            targetEffects.forEach(effect -> arrow.addEffect(new MobEffectInstance(effect)));
            if (mirrorSeconds > 0) {
                MirrorArrow.tag(arrow, mirrorSeconds, mirrorShare);
            }
            com.orijua.mitofus.feature.training.TrainingTargets.launched(arrow);
            context.level().addFreshEntity(arrow);
            VfxEvents.launch(arrow, caster, vfx, direction, context.skillLevel());
        }
        VfxEvents.cast(caster, vfx, VfxEvents.DEFAULT_PROJECTILE, context.position(), look, 0, 0, Optional.empty(), context.skillLevel());
        return true;
    }
}
