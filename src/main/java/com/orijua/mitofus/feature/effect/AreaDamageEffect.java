package com.orijua.mitofus.feature.effect;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import com.orijua.mitofus.feature.equipment.SignatureDefinition;
import com.orijua.mitofus.feature.mob.MobElements;
import com.orijua.mitofus.feature.vfx.Vfx;
import com.orijua.mitofus.feature.weapon.WeaponSpells;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.entity.PartEntity;

/**
 * Hits every enemy in a cone in front of the player that it can see (a solid block in between protects), scaling the weapon's damage with STR/DEX.
 * Optional {@code target_effects} are given to each enemy hit, e.g. {"id": "mitofus:bleeding", "duration": 100}.
 * Optional {@code element} types the damage: each target's damage is multiplied once by the elemental matchup against the
 * target's element (a player's equipped form or a boss's fixed type; a target with no element is neutral, 1.0). See form.ElementRules.
 * {@code on_hit_only}: knockback and {@code target_effects} only reach a target whose hit the game accepted
 * ({@link LivingEntity#hurt} returned true: not invulnerable, not in its hurt cooldown, not fully blocked by a shield;
 * a hit soaked by absorption hearts still counts), and the cast only counts as a mastery use when at least one hit was
 * accepted. Off by default, so other area skills keep their behaviour.
 * Optional {@code vfx} names the visual cues ({@link Vfx}): {@code cast} replaces the default look (three sweeps ahead and the
 * sweep sound), {@code hit} plays on each target whose hit the game accepted. Visuals never change what is hit.
 * Legacy {@code particle} (older datapacks): drawn along the slash on top of the default look, e.g. {"type": "minecraft:flame"};
 * ignored when {@code vfx} is present, so nothing draws twice.
 * {@code target_only}: hit only the context's target (still in range, in the cone and in sight), never anyone next to it,
 * e.g. a counter that answers one attacker. Off by default.
 * {@code widened_by_weapon}: the cone grows by the {@code sweep_extra_degrees} of the caster's main-hand weapon signature
 * (the Mesnadero Greatsword), never past a frontal 180 degrees and never narrower than {@code cone_degrees}. Range, damage
 * and targets per hit stay the same. Off by default, so only the skills that opt in (the Heavy Strike sweep) widen.
 * A spell ({@code base_damage} above 0) with an {@code element} also takes the {@code spell_status} of the caster's
 * main-hand weapon signature for that element, read once at cast ({@link WeaponSpells}): its status on each accepted hit.
 */
public record AreaDamageEffect(double range, double coneDegrees, double damageMultiplier,
                               double strengthScaling, double dexterityScaling,
                               List<MobEffectInstance> targetEffects, double damageMultiplierPerLevel,
                               Optional<ResourceLocation> element,
                               Optional<ParticleOptions> particle,
                               boolean onHitOnly,
                               boolean targetOnly,
                               boolean widenedByWeapon,
                               Optional<Vfx> vfx,
                               double baseDamage,
                               double intelligenceScaling,
                               double undeadMultiplier) implements Effect {
    /** The widest a weapon can make the cone: a frontal half circle, so nothing behind the caster is ever hit. */
    public static final double MAX_WIDENED_CONE = 180.0;

    public AreaDamageEffect(double range, double coneDegrees, double damageMultiplier, double strengthScaling,
                            double dexterityScaling, List<MobEffectInstance> targetEffects, double damageMultiplierPerLevel) {
        this(range, coneDegrees, damageMultiplier, strengthScaling, dexterityScaling, targetEffects, damageMultiplierPerLevel,
                Optional.empty(), Optional.empty(), false, false, false, Optional.empty());
    }

    public AreaDamageEffect(double range, double coneDegrees, double damageMultiplier, double strengthScaling, double dexterityScaling,
                            List<MobEffectInstance> targetEffects, double damageMultiplierPerLevel, Optional<ResourceLocation> element,
                            Optional<ParticleOptions> particle, boolean onHitOnly, boolean targetOnly, boolean widenedByWeapon, Optional<Vfx> vfx) {
        this(range, coneDegrees, damageMultiplier, strengthScaling, dexterityScaling, targetEffects, damageMultiplierPerLevel, element, particle,
                onHitOnly, targetOnly, widenedByWeapon, vfx, 0.0, 0.0, 1.0);
    }

    public AreaDamageEffect(double range, double coneDegrees, double damageMultiplier, double strengthScaling,
                            double dexterityScaling, List<MobEffectInstance> targetEffects) {
        this(range, coneDegrees, damageMultiplier, strengthScaling, dexterityScaling, targetEffects, 0.0);
    }

    public static final MapCodec<AreaDamageEffect> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.doubleRange(0.5, 16).fieldOf("range").forGetter(AreaDamageEffect::range),
            Codec.doubleRange(1, 360).optionalFieldOf("cone_degrees", 140.0).forGetter(AreaDamageEffect::coneDegrees),
            Codec.doubleRange(0, 100).optionalFieldOf("damage_multiplier", 1.0).forGetter(AreaDamageEffect::damageMultiplier),
            Codec.DOUBLE.optionalFieldOf("strength_scaling", 0.0).forGetter(AreaDamageEffect::strengthScaling),
            Codec.DOUBLE.optionalFieldOf("dexterity_scaling", 0.0).forGetter(AreaDamageEffect::dexterityScaling),
            MobEffectInstance.CODEC.listOf().optionalFieldOf("target_effects", List.of()).forGetter(AreaDamageEffect::targetEffects),
            // Mastery: the multiplier grows by this much for every skill level above the first.
            Codec.doubleRange(0, 10).optionalFieldOf("damage_multiplier_per_level", 0.0).forGetter(AreaDamageEffect::damageMultiplierPerLevel),
            ResourceLocation.CODEC.optionalFieldOf("element").forGetter(AreaDamageEffect::element),
            ParticleTypes.CODEC.optionalFieldOf("particle").forGetter(AreaDamageEffect::particle),
            Codec.BOOL.optionalFieldOf("on_hit_only", false).forGetter(AreaDamageEffect::onHitOnly),
            Codec.BOOL.optionalFieldOf("target_only", false).forGetter(AreaDamageEffect::targetOnly),
            Codec.BOOL.optionalFieldOf("widened_by_weapon", false).forGetter(AreaDamageEffect::widenedByWeapon),
            Vfx.CODEC.optionalFieldOf("vfx").forGetter(AreaDamageEffect::vfx),
            // A spell: this flat damage replaces the weapon's attack when above 0, and grows with Intelligence.
            Codec.doubleRange(0, 1000).optionalFieldOf("base_damage", 0.0).forGetter(AreaDamageEffect::baseDamage),
            Codec.DOUBLE.optionalFieldOf("intelligence_scaling", 0.0).forGetter(AreaDamageEffect::intelligenceScaling),
            // Undead targets (the minecraft:undead entity tag) take this many times the damage.
            Codec.doubleRange(0, 10).optionalFieldOf("undead_multiplier", 1.0).forGetter(AreaDamageEffect::undeadMultiplier)
    ).apply(instance, AreaDamageEffect::new));

    @Override
    public EffectType type() {
        return EffectType.AREA_DAMAGE;
    }

    @Override
    public boolean apply(EffectContext context) {
        LivingEntity caster = context.caster();
        ServerLevel level = context.level();
        Vec3 eye = context.position();
        Vec3 look = context.direction();
        double minDot = EffectRules.coneMinDot(coneFor(caster));
        // A caster without an attack attribute (some mobs) does no base damage.
        double attack = baseDamage > 0 ? baseDamage
                : caster.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE) ? caster.getAttributeValue(Attributes.ATTACK_DAMAGE) : 0;
        float damage = context.magnitude() * EffectRules.areaDamage(attack, damageMultiplier + damageMultiplierPerLevel * (context.skillLevel() - 1), strengthScaling, dexterityScaling,
                context.casterStats().strength(), context.casterStats().dexterity())
                * (float) (1.0 + intelligenceScaling * context.casterStats().intelligence());

        // Each creature once, by its own body or else by the nearest of its parts that the cone reaches.
        Map<LivingEntity, Entity> hit = new LinkedHashMap<>();
        level.getEntities(caster, new AABB(eye, eye).inflate(range), entity -> EffectTargets.creature(entity)
                        .filter(target -> (!targetOnly || context.target().filter(target::equals).isPresent()) && EffectTargets.canAffect(caster, target))
                        .isPresent() && inCone(eye, look, entity, minDot) && EffectTargets.canSee(caster, entity))
                .stream().sorted(Comparator.comparing((Entity entity) -> entity instanceof PartEntity)
                        .thenComparingDouble(entity -> entity instanceof PartEntity ? entity.getBoundingBox().getCenter().distanceToSqr(eye) : 0))
                .forEach(entity -> hit.putIfAbsent(EffectTargets.creature(entity).orElseThrow(), entity));
        // A damaging spell reads the main-hand weapon's spell rule once, here, so a weapon swap later changes nothing.
        Optional<SignatureDefinition.SpellStatus> weaponSpell = baseDamage > 0 ? WeaponSpells.atCast(caster, element) : Optional.empty();
        boolean anyAccepted = false;
        for (Map.Entry<LivingEntity, Entity> each : hit.entrySet()) {
            LivingEntity target = each.getKey();
            double undead = target.getType().is(net.minecraft.tags.EntityTypeTags.UNDEAD) ? undeadMultiplier : 1.0;
            double matchup = elementMultiplier(level, target);
            com.orijua.mitofus.feature.training.TrainingDummy.element(target, element);
            boolean accepted = each.getValue().hurt(EffectTargets.attackSource(caster), (float) (damage * matchup * undead));
            anyAccepted |= accepted;
            if (accepted) {
                VfxEvents.hit(caster, vfx, each.getValue(), look, element, context.skillLevel());
                weaponSpell.ifPresent(rule -> WeaponSpells.hit(caster, target, rule));
                com.orijua.mitofus.feature.form.MatchupCues.hit(level, caster, target, element, matchup);
                if (target.isDeadOrDying()) {
                    VfxEvents.kill(caster, vfx, target, look, element, context.skillLevel());
                }
            }
            if (onHitOnly && !accepted) {
                continue;
            }
            target.knockback(0.5, -look.x, -look.z);
            targetEffects.forEach(effect -> target.addEffect(new MobEffectInstance(effect), caster));
        }

        // The cast cue shows the area the server used, whether or not anything was hit.
        VfxEvents.cast(caster, vfx, VfxEvents.DEFAULT_AREA_DAMAGE, eye, look, range, coneFor(caster), element, context.skillLevel());
        weaponSpell.ifPresent(rule -> WeaponSpells.cast(caster, rule));
        legacyParticle().ifPresent(extra -> {
            for (int i = 1; i <= 3; i++) {
                Vec3 p = eye.add(look.scale(i * range / 4));
                level.sendParticles(extra, p.x, p.y - 0.3, p.z, 6, 0.3, 0.2, 0.3, 0.01);
            }
        });
        // With on_hit_only, a cast whose every hit was rejected did nothing useful: no mastery use.
        return onHitOnly ? anyAccepted : !hit.isEmpty();
    }

    /** The cone this cast uses: {@code cone_degrees}, widened by the main-hand weapon when the skill opts in. */
    /** The legacy {@code particle} of an older datapack, drawn only when the effect names no {@code vfx}. */
    public Optional<ParticleOptions> legacyParticle() {
        return vfx.isPresent() ? Optional.empty() : particle;
    }

    public double coneFor(LivingEntity caster) {
        if (!widenedByWeapon) {
            return coneDegrees;
        }
        int extra = SignatureDefinition.sweepExtraDegrees(caster.getMainHandItem());
        return Math.max(coneDegrees, Math.min(MAX_WIDENED_CONE, coneDegrees + extra));
    }

    /** The elemental matchup of this effect's {@code element} against the target's element, applied once per target. */
    public double elementMultiplier(ServerLevel level, LivingEntity target) {
        return MobElements.matchup(level, element, target);
    }

    private boolean inCone(Vec3 eye, Vec3 look, Entity target, double minDot) {
        Vec3 toTarget = target.getBoundingBox().getCenter().subtract(eye);
        double distance = toTarget.length();
        return EffectRules.inCone(distance, distance < 1.0 ? 1.0 : toTarget.normalize().dot(look), range, minDot);
    }
}
