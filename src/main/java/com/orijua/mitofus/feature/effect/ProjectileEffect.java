package com.orijua.mitofus.feature.effect;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.feature.equipment.SignatureDefinition;
import com.orijua.mitofus.feature.vfx.Vfx;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import com.orijua.mitofus.feature.weapon.WeaponSpells;
import net.minecraft.world.entity.projectile.Fireball;
import net.minecraft.world.entity.projectile.SmallFireball;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * Shoots small fireballs where the player looks, spread a little when {@code count} > 1. Optional {@code vfx.cast} replaces
 * the default look (the blaze shoot sound); {@code launch} follows each fireball in flight, {@code hit} plays where its
 * damage lands and {@code kill} (or the default finisher) when it kills.
 * {@code takes_weapon_element}: a neutral spell that takes the element of the flask in the caster's main-hand weapon (the
 * Alchemist's Staff), read once at cast ({@link WeaponSpells#flaskAtCast}). Off by default; with no full flask nothing changes.
 */
public record ProjectileEffect(int count, double speed, double speedPerLevel, Optional<Vfx> vfx,
                               boolean takesWeaponElement) implements Effect {

    public ProjectileEffect(int count, double speed) {
        this(count, speed, 0.0, Optional.empty());
    }

    public ProjectileEffect(int count, double speed, double speedPerLevel, Optional<Vfx> vfx) {
        this(count, speed, speedPerLevel, vfx, false);
    }


    public static final MapCodec<ProjectileEffect> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.intRange(1, 10).optionalFieldOf("count", 1).forGetter(ProjectileEffect::count),
            Codec.doubleRange(0.1, 5).optionalFieldOf("speed", 1.0).forGetter(ProjectileEffect::speed),
            // Mastery: speed added for each skill level above the first.
            Codec.doubleRange(0, 5).optionalFieldOf("speed_per_level", 0.0).forGetter(ProjectileEffect::speedPerLevel),
            Vfx.CODEC.optionalFieldOf("vfx").forGetter(ProjectileEffect::vfx),
            Codec.BOOL.optionalFieldOf("takes_weapon_element", false).forGetter(ProjectileEffect::takesWeaponElement)
    ).apply(instance, ProjectileEffect::new));

    @Override
    public EffectType type() {
        return EffectType.PROJECTILE;
    }

    @Override
    public boolean apply(EffectContext context) {
        Vec3 look = context.direction();
        Vec3 start = context.position().add(look);
        Optional<SignatureDefinition.Fill> flask = takesWeaponElement ? WeaponSpells.flaskAtCast(context.caster()) : Optional.empty();
        Optional<Vfx> cues = flask.flatMap(SignatureDefinition.Fill::vfx).or(() -> vfx);
        for (int i = 0; i < count; i++) {
            double spread = EffectRules.projectileSpread(i, count);
            Vec3 direction = look.add(-look.z * spread, 0, look.x * spread).normalize().scale(speed + speedPerLevel * (context.skillLevel() - 1));
            Fireball bolt = flask.map(SignatureDefinition.Fill::ignites).orElse(true)
                    ? new SmallFireball(context.level(), context.caster(), direction)
                    : new SpellBolt(context.level(), context.caster(), direction);
            flask.ifPresent(liquid -> ProjectileElement.set(bolt, liquid.element(), liquid.burnSeconds()));
            bolt.setPos(start);
            com.orijua.mitofus.feature.training.TrainingTargets.launched(bolt);
            context.level().addFreshEntity(bolt);
            VfxEvents.launch(bolt, context.caster(), cues, direction, context.skillLevel());
        }
        VfxEvents.cast(context.caster(), cues, VfxEvents.DEFAULT_PROJECTILE, context.position(), look, 0, 0, Optional.empty(), context.skillLevel());
        return true;
    }
}
