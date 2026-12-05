package com.orijua.mitofus.feature.weapon;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import java.util.Comparator;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Arrows that steer toward a marked creature (Falconer's Bow). The mark is the living creature closest to where the archer
 * aimed, within a narrow cone; each tick the arrow turns at most its turn rate toward it, keeping its speed. Server
 * only and not saved: an arrow reloaded from disk flies straight.
 */
public final class HomingArrows {
    /** Half-angle of the aiming cone, in radians (about 8 degrees). */
    static final double AIM_CONE = Math.toRadians(8);
    private static final Map<AbstractArrow, Homing> FLYING = new WeakHashMap<>();

    private record Homing(int target, float turn) {
    }

    private HomingArrows() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(HomingArrows::onArrowTick);
    }

    /** Marks the creature {@code archer} aims at within {@code range} as the arrow's target, if any. */
    static void aim(AbstractArrow arrow, LivingEntity archer, double range, float turn) {
        if (arrow.level().isClientSide || range <= 0) {
            return;
        }
        Vec3 eye = archer.getEyePosition();
        Vec3 look = archer.getLookAngle();
        archer.level().getEntitiesOfClass(LivingEntity.class, archer.getBoundingBox().inflate(range),
                        e -> e != archer && e.isAlive() && !e.isSpectator() && e.distanceTo(archer) <= range
                                && angle(look, e.getBoundingBox().getCenter().subtract(eye)) <= AIM_CONE)
                .stream()
                .min(Comparator.comparingDouble(e -> angle(look, e.getBoundingBox().getCenter().subtract(eye))))
                .ifPresent(target -> FLYING.put(arrow, new Homing(target.getId(), turn)));
    }

    public static boolean isHoming(AbstractArrow arrow) {
        return FLYING.containsKey(arrow);
    }

    private static double angle(Vec3 a, Vec3 b) {
        double lengths = a.length() * b.length();
        return lengths == 0 ? Math.PI : Math.acos(Math.max(-1, Math.min(1, a.dot(b) / lengths)));
    }

    private static void onArrowTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof AbstractArrow arrow) || arrow.level().isClientSide) {
            return;
        }
        Homing homing = FLYING.get(arrow);
        if (homing == null) {
            return;
        }
        Entity target = arrow.level().getEntity(homing.target());
        if (arrow.inGround || arrow.isRemoved() || !(target instanceof LivingEntity living) || !living.isAlive()) {
            FLYING.remove(arrow);
            return;
        }
        arrow.setDeltaMovement(steer(arrow.getDeltaMovement(), living.getBoundingBox().getCenter().subtract(arrow.position()), homing.turn()));
        arrow.hasImpulse = true;
    }

    /** {@code velocity} turned toward {@code toTarget} by at most {@code maxTurn} radians, at the same speed. */
    public static Vec3 steer(Vec3 velocity, Vec3 toTarget, double maxTurn) {
        double speed = velocity.length();
        if (speed == 0 || toTarget.lengthSqr() == 0) {
            return velocity;
        }
        Vec3 from = velocity.normalize();
        Vec3 to = toTarget.normalize();
        double between = angle(from, to);
        if (between <= maxTurn) {
            return to.scale(speed);
        }
        // Spherical interpolation from the current heading by maxTurn.
        double t = maxTurn / between;
        double sin = Math.sin(between);
        if (sin < 1e-6) {
            return velocity; // straight away from the target: no single direction to turn
        }
        Vec3 turned = from.scale(Math.sin((1 - t) * between) / sin).add(to.scale(Math.sin(t * between) / sin));
        return turned.normalize().scale(speed);
    }
}
