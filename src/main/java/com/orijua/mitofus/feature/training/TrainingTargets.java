package com.orijua.mitofus.feature.training;

import com.orijua.mitofus.feature.effect.EffectTargets;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.util.Optional;
import java.util.function.Supplier;

/**
 * The one boundary between training and real combat. Whatever pays a player for hitting something (experience, form and skill
 * use, life steal, weapon ageing, effects on others) asks {@link #is} about the creature that was hit. It is a question about
 * the target, never about the player: a blow that also reaches a real enemy pays for that enemy as always.
 */
public final class TrainingTargets {
    /** How far a skill's shot is followed to see whether it is aimed at a dummy. */
    private static final double AIM_RANGE = 64.0;

    /** What the skill being cast has hit so far; null outside a cast. Server thread only. */
    private static CastLog log;

    private static final class CastLog {
        private boolean dummy;
        private boolean real;
    }

    private TrainingTargets() {
    }

    /** Whether hitting {@code entity} is training, so it must pay nothing. */
    public static boolean is(Entity entity) {
        return entity instanceof TrainingDummy;
    }

    /** An area skill struck {@code target}. */
    public static void struck(LivingEntity target) {
        if (log == null || target.level().isClientSide) {
            return;
        }
        if (is(target)) {
            log.dummy = true;
        } else {
            log.real = true;
        }
    }

    /** What running a skill came to and whether it was only training. */
    public record Cast<T>(T outcome, boolean onlyTraining) {
    }

    /**
     * Runs a skill. It was only training when it struck a dummy and no real creature, or, for a damaging skill whose blow lands
     * later (an arrow, a fireball), when it was cast at a dummy.
     */
    public static <T> Cast<T> cast(ServerPlayer caster, boolean dealsDamage, Supplier<T> skill) {
        // Looked at before the cast: a leap moves the caster.
        Optional<LivingEntity> aim = dealsDamage ? EffectTargets.lookTarget(caster, AIM_RANGE) : Optional.empty();
        CastLog before = log;
        CastLog mine = new CastLog();
        log = mine;
        try {
            T outcome = skill.get();
            return new Cast<>(outcome, !mine.real && (mine.dummy || aim.filter(TrainingTargets::is).isPresent()));
        } finally {
            log = before;
        }
    }
}
