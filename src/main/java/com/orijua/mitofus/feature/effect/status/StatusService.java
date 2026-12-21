package com.orijua.mitofus.feature.effect.status;

import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModEffects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

import javax.annotation.Nullable;
import java.util.Optional;

/**
 * The one place where statuses are given: a passive that hits, a skill, an item option, a mob... all go through here, so
 * the chance, the limits, the renewal and the immunity windows are the same whatever the source.
 */
public final class StatusService {
    private static final String IMMUNE_TAG_PREFIX = "mitofus_status_immune_";

    private StatusService() {
    }

    /**
     * Rolls {@code chance} (kept under the status's maximum) and, if it comes up, gives {@code target} the status with the
     * asked intensity and duration (or the status's own), kept under its maximums.
     *
     * @return whether the target got it
     */
    public static boolean apply(@Nullable LivingEntity source, LivingEntity target, ResourceLocation statusId, double chance,
                                Optional<Integer> intensity, Optional<Integer> duration) {
        return give(source, target, statusId, Optional.of(chance), intensity, duration);
    }

    /**
     * Gives {@code target} the status with no chance roll, for a source whose design guarantees it (the Almond Staff's
     * roots). Everything else is as in {@link #apply}: the limits, the renewal and the immunity window.
     *
     * @return whether the target got it
     */
    public static boolean applyGuaranteed(@Nullable LivingEntity source, LivingEntity target, ResourceLocation statusId,
                                          Optional<Integer> intensity, Optional<Integer> duration) {
        return give(source, target, statusId, Optional.empty(), intensity, duration);
    }

    /** {@code chance} empty: no roll. */
    private static boolean give(@Nullable LivingEntity source, LivingEntity target, ResourceLocation statusId, Optional<Double> chance,
                                Optional<Integer> intensity, Optional<Integer> duration) {
        Optional<StatusDefinition> found = Definitions.get(target.level(), ModDatapackRegistries.STATUS, statusId);
        if (found.isEmpty() || !target.isAlive()) {
            return false;
        }
        StatusDefinition status = found.get();
        if (chance.isPresent() && target.getRandom().nextDouble() >= StatusRules.chance(chance.get(), status.limits())) {
            return false;
        }
        long now = target.level().getGameTime();
        String tag = IMMUNE_TAG_PREFIX + statusId.getPath();
        if (StatusRules.isImmune(now, target.getPersistentData().getLong(tag))) {
            return false;
        }
        int ticks = StatusRules.duration(duration, status.limits());
        int level = StatusRules.intensity(intensity, status.limits());
        if (!refresh(target, new MobEffectInstance(status.effect(), ticks, level - 1, false, true, true), source)) {
            return false;
        }
        long until = StatusRules.immuneUntil(now, ticks, status.limits());
        if (until > 0) {
            target.getPersistentData().putLong(tag, until);
        }
        if (status.effect().is(ModEffects.STUNNED.getId()) && target instanceof Mob mob) {
            mob.setTarget(null);
            mob.getNavigation().stop();
        }
        return true;
    }

    /**
     * Gives a game effect that renews its duration if the target already has it, and never stacks its intensity. A
     * stronger instance the target already has is kept (see {@link StatusRules#keepsExisting}).
     *
     * @return whether the target now has the new instance
     */
    public static boolean refresh(LivingEntity target, MobEffectInstance effect, @Nullable LivingEntity source) {
        MobEffectInstance current = target.getEffect(effect.getEffect());
        if (current != null && StatusRules.keepsExisting(current.getAmplifier(), current.getDuration(), effect.getAmplifier(), effect.getDuration())) {
            return false;
        }
        REPLACING.set(current);
        try {
            target.removeEffect(effect.getEffect());
            return target.addEffect(effect, source);
        } finally {
            REPLACING.remove();
        }
    }

    /** The instance {@link #refresh} takes off to put {@code effect} in its place, while it does so (it removes it first). */
    private static final ThreadLocal<MobEffectInstance> REPLACING = new ThreadLocal<>();

    /** While {@link #refresh} renews {@code effect}: what the target had before, so a renewal is not taken for a new status. */
    public static Optional<MobEffectInstance> replacing(MobEffectInstance effect) {
        MobEffectInstance current = REPLACING.get();
        return current != null && current.getEffect().equals(effect.getEffect()) ? Optional.of(current) : Optional.empty();
    }
}
