package com.orijua.mitofus.feature.region.client;

import com.orijua.mitofus.core.registry.ModParticles;
import com.orijua.mitofus.feature.region.Lobishome;
import com.orijua.mitofus.feature.region.LobishomeMotion;
import com.orijua.mitofus.feature.vfx.VfxRules;
import com.orijua.mitofus.feature.vfx.client.VfxSettings;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** The particles of the Lobishome: earth under its hands, breath, dark wisps while the moon helps it, and its claw marks. */
public final class LobishomeEffects {
    /** Blocks per tick from which its feet throw earth. */
    private static final double RUN = 0.17;
    private static final int LANDING_CLODS = 14;

    private LobishomeEffects() {
    }

    public static void tick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof Lobishome mob && mob.level().isClientSide && mob.isAlive() && !mob.isInvisible()) {
            LobishomeMotion motion = mob.motion();
            Vec3 forward = Vec3.directionFromRotation(0, mob.yBodyRot);
            if (motion.justLanded()) {
                landing(mob);
            }
            if (mob.onGround() && mob.tickCount % 2 == 0 && Math.hypot(mob.getX() - mob.xo, mob.getZ() - mob.zo) > RUN) {
                running(mob, forward);
            }
            if (breathesOut(mob, motion)) {
                breath(mob, forward);
            }
            if (mob.hasMoonBonus() && mob.tickCount % 3 == 0) {
                moonWisp(mob, forward);
            }
            if (motion.justClawed()) {
                clawMarks(mob);
            }
        }
    }

    private static void landing(Lobishome mob) {
        for (int i = 0; i < LANDING_CLODS; i++) {
            Vec3 out = Vec3.directionFromRotation(0, 360f * i / LANDING_CLODS);
            earth(mob, out.scale(0.5), out.scale(0.16).add(0, 0.12, 0));
        }
    }

    private static void running(Lobishome mob, Vec3 forward) {
        for (int i = 0; i < 2; i++) {
            earth(mob, forward.scale(-0.7).add(spread(mob, 0.6), 0, spread(mob, 0.6)), forward.scale(-0.08).add(0, 0.16, 0));
        }
    }

    /** A bit of the block it stands on. */
    private static void earth(Lobishome mob, Vec3 offset, Vec3 speed) {
        Vec3 at = mob.position().add(offset.scale(mob.getAgeScale()));
        BlockState ground = mob.level().getBlockState(BlockPos.containing(at.x, at.y - 0.3, at.z));
        if (!ground.isAir()) {
            add(mob, new BlockParticleOption(ParticleTypes.BLOCK, ground), at.add(0, 0.1, 0), speed);
        }
    }

    /** All through its roar, and two puffs in each breath of the hunt. */
    private static boolean breathesOut(Lobishome mob, LobishomeMotion motion) {
        int breath = mob.tickCount % 16;
        return motion.roar(0) < 0.7f ? mob.tickCount % 2 == 0 : mob.isAggressive() && (breath == 0 || breath == 2);
    }

    private static void breath(Lobishome mob, Vec3 forward) {
        Vec3 mouth = mob.position().add(forward.scale(1.35).add(0, 1.02, 0).scale(mob.getAgeScale()));
        add(mob, ParticleTypes.WHITE_SMOKE, mouth, forward.scale(0.06).add(mob.getX() - mob.xo, 0.01, mob.getZ() - mob.zo));
    }

    private static void moonWisp(Lobishome mob, Vec3 forward) {
        if (count(mob, 0) == 0) {
            return;
        }
        double along = mob.getRandom().nextDouble() * 1.3 - 0.7;
        Vec3 back = forward.scale(along).add(spread(mob, 0.4), 1.25 + mob.getRandom().nextDouble() * 0.25, spread(mob, 0.4));
        add(mob, ModParticles.SHADOW_WISP.get(), mob.position().add(back.scale(mob.getAgeScale())), new Vec3(0, 0.03, 0));
    }

    /** Shown at any intensity, because they tell where the blow was. */
    private static void clawMarks(Lobishome mob) {
        if (count(mob, 1) == 0) {
            return;
        }
        Vec3 front = Vec3.directionFromRotation(0, mob.yHeadRot).scale(1.45).add(0, 0.95, 0);
        add(mob, ModParticles.CLAW_MARKS.get(), mob.position().add(front.scale(mob.getAgeScale())), Vec3.ZERO);
    }

    /** How many of one particle the player's effect settings let through. */
    private static int count(Lobishome mob, int essential) {
        return VfxRules.scaledCount(1, essential, false, VfxSettings.intensity(), VfxSettings.others(), mob.getRandom().nextDouble());
    }

    private static double spread(Lobishome mob, double width) {
        return (mob.getRandom().nextDouble() - 0.5) * width;
    }

    private static void add(Lobishome mob, ParticleOptions particle, Vec3 at, Vec3 speed) {
        mob.level().addParticle(particle, at.x, at.y, at.z, speed.x, speed.y, speed.z);
    }
}
