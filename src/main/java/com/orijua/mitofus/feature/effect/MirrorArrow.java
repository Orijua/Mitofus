package com.orijua.mitofus.feature.effect;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.training.TrainingTargets;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The Mirror Arrow (an {@code arrow_shot} with {@code mirror_seconds}): the creature the arrow hits is marked, and a spectral
 * double of the archer stands by it. The archer's next melee hit, on any creature, is repeated by the double on the marked one,
 * once, at the arrow's share of that hit's damage, as long as the mark lasts and the marked one is within {@link #RANGE}.
 * Marks are not saved: a restart simply drops them.
 * <p>
 * A training dummy has a mark of its own: a hit on straw is only repeated on straw, and one on a creature only on a creature.
 */
public final class MirrorArrow {
    /** How far from the archer the marked creature may be when the double strikes. */
    public static final double RANGE = 16.0;
    public static final ResourceLocation MARK_CUE = Mitofus.id("light_impact");
    public static final ResourceLocation STRIKE_CUE = Mitofus.id("light_big_impact");
    private static final String SECONDS = "mitofus.mirror_seconds";
    private static final String SHARE = "mitofus.mirror_share";

    /** The mark of each archer: who, until when (game time) and at what share. */
    public record Mark(UUID target, long until, double share) {
    }

    private static final Map<UUID, Mark> MARKS = new ConcurrentHashMap<>();
    /** The marks on training dummies. */
    private static final Map<UUID, Mark> TRAINING_MARKS = new ConcurrentHashMap<>();

    private MirrorArrow() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(MirrorArrow::onDamage);
    }

    /** Makes {@code arrow} a Mirror Arrow. */
    public static void tag(AbstractArrow arrow, int seconds, double share) {
        arrow.getPersistentData().putInt(SECONDS, seconds);
        arrow.getPersistentData().putDouble(SHARE, share);
    }

    private static Map<UUID, Mark> marks(boolean training) {
        return training ? TRAINING_MARKS : MARKS;
    }

    /** The mark {@code archer} has now on a creature, if it has not run out. */
    public static Optional<Mark> mark(ServerPlayer archer) {
        return mark(archer, false);
    }

    /** The mark {@code archer} has now on a creature or, for {@code training}, on a dummy, if it has not run out. */
    public static Optional<Mark> mark(ServerPlayer archer, boolean training) {
        Mark mark = marks(training).get(archer.getUUID());
        if (mark == null || mark.until() < archer.level().getGameTime()) {
            return Optional.empty();
        }
        return Optional.of(mark);
    }

    /** Marks {@code target} for {@code archer} (a newer mark replaces the old one). */
    public static void mark(ServerPlayer archer, LivingEntity target, int seconds, double share) {
        marks(TrainingTargets.is(target)).put(archer.getUUID(), new Mark(target.getUUID(), archer.level().getGameTime() + seconds * 20L, share));
        VfxEvents.on(archer, MARK_CUE, target);
    }

    private static void onDamage(LivingDamageEvent.Post event) {
        LivingEntity hurt = event.getEntity();
        Entity direct = event.getSource().getDirectEntity();
        if (!(event.getSource().getEntity() instanceof ServerPlayer archer) || hurt == archer) {
            return;
        }
        if (direct instanceof AbstractArrow arrow && arrow.getPersistentData().getInt(SECONDS) > 0) {
            mark(archer, hurt, arrow.getPersistentData().getInt(SECONDS), arrow.getPersistentData().getDouble(SHARE));
        } else if (direct == archer && event.getSource().is(DamageTypes.PLAYER_ATTACK)) {
            strike(archer, event.getOriginalDamage(), TrainingTargets.is(hurt));
        }
    }

    /** The double repeats a melee hit of {@code damage} on the marked creature. @return whether it struck. */
    public static boolean strike(ServerPlayer archer, float damage) {
        return strike(archer, damage, false);
    }

    /** The double repeats a melee hit of {@code damage} on the marked creature (or dummy, for {@code training}). @return whether it struck. */
    private static boolean strike(ServerPlayer archer, float damage, boolean training) {
        Optional<Mark> mark = mark(archer, training);
        if (mark.isEmpty() || !(archer.level() instanceof ServerLevel level)) {
            return false;
        }
        marks(training).remove(archer.getUUID()); // before the blow, so the repeated hit never repeats again
        if (!(level.getEntity(mark.get().target()) instanceof LivingEntity target) || !target.isAlive() || target.distanceTo(archer) > RANGE) {
            return false;
        }
        target.invulnerableTime = 0;
        boolean hurt = target.hurt(archer.damageSources().playerAttack(archer), (float) (damage * mark.get().share()));
        if (hurt) {
            VfxEvents.on(archer, STRIKE_CUE, target);
        }
        return hurt;
    }

    /** For tests and a reset: forgets every mark. */
    public static void clear() {
        MARKS.clear();
        TRAINING_MARKS.clear();
    }
}
