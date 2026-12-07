package com.orijua.mitofus.feature.effect;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.equipment.SignatureDefinition;
import com.orijua.mitofus.feature.form.ElementRules;
import com.orijua.mitofus.feature.form.FormService;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * Hits every enemy in a cone in front of the player that it can see (a solid block in between protects), scaling the weapon's damage with STR/DEX.
 * Optional {@code target_effects} are given to each enemy hit, e.g. {"id": "mitofus:bleeding", "duration": 100}.
 * Optional {@code element} types the damage: each target's damage is multiplied once by the elemental matchup against the
 * target's element (a player's equipped form; a target with no element is neutral, 1.0). See form.ElementRules.
 * {@code on_hit_only}: knockback and {@code target_effects} only reach a target whose hit the game accepted
 * ({@link LivingEntity#hurt} returned true: not invulnerable, not in its hurt cooldown, not fully blocked by a shield;
 * a hit soaked by absorption hearts still counts), and the cast only counts as a mastery use when at least one hit was
 * accepted. Off by default, so other area skills keep their behaviour.
 * Optional {@code particle} is drawn along the slash on top of the sweep, e.g. {"type": "minecraft:flame"}.
 * {@code target_only}: hit only the context's target (still in range, in the cone and in sight), never anyone next to it,
 * e.g. a counter that answers one attacker. Off by default.
 * {@code widened_by_weapon}: the cone grows by the {@code sweep_extra_degrees} of the caster's main-hand weapon signature
 * (the Mesnadero Greatsword), never past a frontal 180 degrees and never narrower than {@code cone_degrees}. Range, damage
 * and targets per hit stay the same. Off by default, so only the skills that opt in (the Heavy Strike sweep) widen.
 * {@code slash_visual} only changes what is drawn, never what is hit: {@code line} (default) draws three sweeps along the
 * look direction; {@code arc} draws a thin arc of sparks at the edge of the reach across the cone actually used (widened
 * included), with both ends marked; {@code arc_bold} adds an inner arc and sweeps along the outer one. Arc points the
 * caster's eye cannot see (behind or inside a block) are not drawn.
 */
public record AreaDamageEffect(double range, double coneDegrees, double damageMultiplier,
                               double strengthScaling, double dexterityScaling,
                               List<MobEffectInstance> targetEffects, double damageMultiplierPerLevel,
                               Optional<ResourceLocation> element,
                               Optional<ParticleOptions> particle,
                               boolean onHitOnly,
                               boolean targetOnly,
                               boolean widenedByWeapon,
                               SlashVisual slashVisual) implements Effect {
    /** How the slash is drawn. Purely visual: the targets and damage are the same for every value. */
    public enum SlashVisual implements StringRepresentable {
        LINE("line"), ARC("arc"), ARC_BOLD("arc_bold");

        public static final Codec<SlashVisual> CODEC = StringRepresentable.fromEnum(SlashVisual::values);
        private final String name;

        SlashVisual(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    /** Degrees between two sparks of an arc. */
    static final double ARC_STEP_DEGREES = 10.0;
    /** Degrees between two sweeps on the outer arc of {@code arc_bold}. */
    static final double BOLD_SWEEP_STEP_DEGREES = 35.0;
    /** The slash is drawn this far below the eyes, as the line always was. */
    private static final double DRAW_DROP = 0.3;

    /** The widest a weapon can make the cone: a frontal half circle, so nothing behind the caster is ever hit. */
    public static final double MAX_WIDENED_CONE = 180.0;

    public AreaDamageEffect(double range, double coneDegrees, double damageMultiplier, double strengthScaling,
                            double dexterityScaling, List<MobEffectInstance> targetEffects, double damageMultiplierPerLevel) {
        this(range, coneDegrees, damageMultiplier, strengthScaling, dexterityScaling, targetEffects, damageMultiplierPerLevel,
                Optional.empty(), Optional.empty(), false, false, false, SlashVisual.LINE);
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
            SlashVisual.CODEC.optionalFieldOf("slash_visual", SlashVisual.LINE).forGetter(AreaDamageEffect::slashVisual)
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
        double attack = caster.getAttributes().hasAttribute(Attributes.ATTACK_DAMAGE) ? caster.getAttributeValue(Attributes.ATTACK_DAMAGE) : 0;
        float damage = context.magnitude() * EffectRules.areaDamage(attack, damageMultiplier + damageMultiplierPerLevel * (context.skillLevel() - 1), strengthScaling, dexterityScaling,
                context.casterStats().strength(), context.casterStats().dexterity());

        List<LivingEntity> hit = level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, eye).inflate(range),
                target -> (!targetOnly || context.target().filter(target::equals).isPresent())
                        && EffectTargets.canAffect(caster, target) && inCone(eye, look, target, minDot) && EffectTargets.canSee(caster, target));
        boolean anyAccepted = false;
        for (LivingEntity target : hit) {
            boolean accepted = target.hurt(EffectTargets.attackSource(caster), (float) (damage * elementMultiplier(level, target)));
            anyAccepted |= accepted;
            if (onHitOnly && !accepted) {
                continue;
            }
            target.knockback(0.5, -look.x, -look.z);
            targetEffects.forEach(effect -> target.addEffect(new MobEffectInstance(effect), caster));
        }

        drawSlash(level, caster, eye, look);
        level.playSound(null, caster.blockPosition(), SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.PLAYERS, 1.0f, 0.8f);
        // With on_hit_only, a cast whose every hit was rejected did nothing useful: no mastery use.
        return onHitOnly ? anyAccepted : !hit.isEmpty();
    }

    private void drawSlash(ServerLevel level, LivingEntity caster, Vec3 eye, Vec3 look) {
        if (slashVisual == SlashVisual.LINE) {
            for (int i = 1; i <= 3; i++) {
                Vec3 p = eye.add(look.scale(i * range / 4));
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, p.x, p.y - DRAW_DROP, p.z, 1, 0, 0, 0, 0);
                particle.ifPresent(extra -> level.sendParticles(extra, p.x, p.y - DRAW_DROP, p.z, 6, 0.3, 0.2, 0.3, 0.01));
            }
            return;
        }
        double cone = coneFor(caster);
        double[][] directions = EffectRules.arcDirections(look.x, look.y, look.z, cone, ARC_STEP_DEGREES);
        int last = directions.length - 1;
        int sweepEvery = Math.max(1, (int) Math.round(BOLD_SWEEP_STEP_DEGREES / (cone / last)));
        for (int i = 0; i <= last; i++) {
            Vec3 direction = new Vec3(directions[i][0], directions[i][1], directions[i][2]);
            Vec3 outer = visiblePoint(level, caster, eye, direction, range);
            boolean end = i == 0 || i == last;
            if (outer != null) {
                level.sendParticles(ParticleTypes.CRIT, outer.x, outer.y, outer.z, 1, 0, 0, 0, 0);
                particle.ifPresent(extra -> level.sendParticles(extra, outer.x, outer.y, outer.z, 1, 0.05, 0.05, 0.05, 0.01));
                if (end) {
                    level.sendParticles(slashVisual == SlashVisual.ARC ? ParticleTypes.ENCHANTED_HIT : ParticleTypes.POOF,
                            outer.x, outer.y, outer.z, 4, 0.05, 0.05, 0.05, 0.02);
                }
                if (slashVisual == SlashVisual.ARC_BOLD && (end || i % sweepEvery == 0)) {
                    level.sendParticles(ParticleTypes.SWEEP_ATTACK, outer.x, outer.y, outer.z, 1, 0, 0, 0, 0);
                }
            }
            if (slashVisual == SlashVisual.ARC_BOLD) {
                Vec3 inner = visiblePoint(level, caster, eye, direction, range * 0.55);
                if (inner != null) {
                    level.sendParticles(ParticleTypes.CRIT, inner.x, inner.y, inner.z, 1, 0, 0, 0, 0);
                }
            }
        }
        // The subtle arc keeps one sweep straight ahead, at the edge of the reach, so the slash still reads as a sweep.
        if (slashVisual == SlashVisual.ARC) {
            Vec3 ahead = visiblePoint(level, caster, eye, look, range);
            if (ahead != null) {
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, ahead.x, ahead.y, ahead.z, 1, 0, 0, 0, 0);
            }
        }
    }

    /** The point {@code distance} along {@code direction}, dropped to slash height; null when a block hides it from the eye. */
    private static Vec3 visiblePoint(ServerLevel level, LivingEntity caster, Vec3 eye, Vec3 direction, double distance) {
        Vec3 point = eye.add(direction.scale(distance)).subtract(0, DRAW_DROP, 0);
        HitResult hit = level.clip(new ClipContext(eye, point, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, caster));
        return hit.getType() == HitResult.Type.MISS ? point : null;
    }

    /** The cone this cast uses: {@code cone_degrees}, widened by the main-hand weapon when the skill opts in. */
    public double coneFor(LivingEntity caster) {
        if (!widenedByWeapon) {
            return coneDegrees;
        }
        int extra = SignatureDefinition.sweepExtraDegrees(caster.getMainHandItem());
        return Math.max(coneDegrees, Math.min(MAX_WIDENED_CONE, coneDegrees + extra));
    }

    /** The elemental matchup of this effect's {@code element} against the target's element, applied once per target. */
    public double elementMultiplier(ServerLevel level, LivingEntity target) {
        if (element.isEmpty()) {
            return 1.0;
        }
        Optional<ResourceLocation> defender = target instanceof Player player ? FormService.defenseElement(player) : Optional.empty();
        return ElementRules.multiplier(element, Definitions.get(level, ModDatapackRegistries.ELEMENT_TYPE, element.get()),
                defender, defender.flatMap(id -> Definitions.get(level, ModDatapackRegistries.ELEMENT_TYPE, id)));
    }

    private boolean inCone(Vec3 eye, Vec3 look, LivingEntity target, double minDot) {
        Vec3 toTarget = target.getBoundingBox().getCenter().subtract(eye);
        double distance = toTarget.length();
        return EffectRules.inCone(distance, distance < 1.0 ? 1.0 : toTarget.normalize().dot(look), range, minDot);
    }
}
