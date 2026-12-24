package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.core.config.ReadableAttackBalance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.ZombieAttackGoal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Common mobs warn before they strike (#575), so a new player can read the first fights: a zombie raises its arms with one
 * grunt and swings once, a hostile wolf opens its mouth with one growl, leaps and bites once, and a skeleton or stray makes one sound
 * when it starts its (vanilla) draw. The hit is the mob's own vanilla hit, with its damage, reach and shield rules; it lands
 * once, when the warning ends (for a leaping wolf, when it reaches its target), on a target still in reach and in sight. Then the mob stands for a short recovery: the window
 * to answer. The pose is synced vanilla state, so it shows with effects reduced or off and the sound muted.
 * <p>
 * Only the entity types listed in {@link ReadableAttackBalance} are changed, and only while their attack goal is the vanilla
 * one: a mob whose goal another mod replaced keeps its behaviour. The Keeper of Altamira and every Mitofus mob stay as they
 * are. Goals are not saved, so they are set again on every join: nothing is migrated and nothing of an attack in progress is
 * saved, and an unload, a dimension change or a lost target drops the warning without a hit.
 */
public final class ReadableAttacks {
    /** The vanilla wolf's leap: its push, sideways and up, and how far its target may be (2 to 4 blocks). */
    private static final float LEAP_SPEED = 0.4f;
    /** The vanilla push carries a wolf 2 blocks, short of the farthest targets: a longer leap pushes this much per block, up to 4 blocks away. */
    private static final double LEAP_SPEED_PER_BLOCK = 0.21;
    private static final double LONGEST_LEAP_SPEED = 3 * LEAP_SPEED_PER_BLOCK;
    private static final double LEAP_FROM_SQR = 4.0;
    private static final double LEAP_TO_SQR = 16.0;
    /** A leap that lands nowhere (water, a web) ends after this many ticks. */
    private static final int LONGEST_LEAP = 20;

    private ReadableAttacks() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(ReadableAttacks::onJoin);
    }

    private static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof PathfinderMob mob) {
            prepare(mob, event.getLevel().dimension().location(), ReadableAttackBalance.current());
        }
    }

    /**
     * Gives {@code mob} its readable attack if its type is listed and the attacks warn in {@code dimension}. Returns whether
     * it has one now. Safe to call again: a mob that already has it is left alone.
     */
    public static boolean prepare(PathfinderMob mob, ResourceLocation dimension, ReadableAttackBalance balance) {
        if (AltamiraKeeper.is(mob) || !balance.appliesIn(dimension)) {
            return false;
        }
        ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        if (mob instanceof Zombie && balance.zombie().entities().contains(type)) {
            return replaceMelee(mob, ZombieAttackGoal.class, () -> new WarnedStrikeGoal(mob, Family.ZOMBIE, 1.0, false));
        }
        if (mob instanceof Wolf && balance.wolf().entities().contains(type)) {
            boolean warned = replaceMelee(mob, MeleeAttackGoal.class, () -> new WarnedStrikeGoal(mob, Family.WOLF, 1.0, true));
            if (warned) {
                replace(mob, LeapAtTargetGoal.class, () -> new UnwarnedLeapGoal(mob));
            }
            return warned;
        }
        if (mob instanceof AbstractSkeleton && balance.archer().entities().contains(type)) {
            if (find(mob, DrawSoundGoal.class).isEmpty()) {
                mob.goalSelector.addGoal(0, new DrawSoundGoal(mob));
            }
            return true;
        }
        return false;
    }

    /** The mob's readable strike, if it has one (for tests). */
    public static Optional<WarnedStrikeGoal> strikeGoal(Mob mob) {
        return find(mob, WarnedStrikeGoal.class).map(wrapped -> (WarnedStrikeGoal) wrapped.getGoal());
    }

    /** Whether the mob has the draw sound (for tests). */
    public static boolean hasDrawSound(Mob mob) {
        return find(mob, DrawSoundGoal.class).isPresent();
    }

    /** Swaps the vanilla goal of exactly {@code vanilla}'s class for the readable strike, at the same priority. */
    private static boolean replaceMelee(PathfinderMob mob, Class<? extends Goal> vanilla, Supplier<Goal> readable) {
        if (find(mob, WarnedStrikeGoal.class).isPresent()) {
            return true;
        }
        return replace(mob, vanilla, readable);
    }

    private static boolean replace(PathfinderMob mob, Class<? extends Goal> vanilla, Supplier<Goal> readable) {
        Optional<WrappedGoal> original = find(mob, vanilla);
        if (original.isEmpty()) {
            return false; // another mod changed its attack: leave it as it is
        }
        mob.goalSelector.removeGoal(original.get().getGoal());
        mob.goalSelector.addGoal(original.get().getPriority(), readable.get());
        return true;
    }

    /** The goal whose class is exactly {@code type} (a subclass, such as a modded or drowned attack, does not count). */
    private static Optional<WrappedGoal> find(Mob mob, Class<? extends Goal> type) {
        List<WrappedGoal> goals = List.copyOf(mob.goalSelector.getAvailableGoals());
        return goals.stream().filter(wrapped -> wrapped.getGoal().getClass() == type).findFirst();
    }

    private static void play(Mob mob, ResourceLocation id, float volume, float pitch) {
        SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(id);
        if (sound != null) {
            mob.level().playSound(null, mob.getX(), mob.getY(), mob.getZ(), sound, SoundSource.HOSTILE, volume, pitch);
        }
    }

    /** The two melee families: what they warn against and how their warning shows. */
    public enum Family {
        /** Zombies: against any target; the arms go up for the warning only. */
        ZOMBIE,
        /** Wolves: only an untamed wolf after a player; the mouth opens (client.WolfMouthLayer) until the bite. */
        WOLF;

        ReadableAttackBalance.Melee numbers() {
            ReadableAttackBalance balance = ReadableAttackBalance.current();
            return this == ZOMBIE ? balance.zombie() : balance.wolf();
        }
    }

    /**
     * The vanilla melee attack (walking up, path finding, reach and the hit itself), with a warning before each hit and a
     * recovery after it. While the warning and the recovery run the mob stands still and nothing else takes over; the
     * warning always ends in its one swing, which hits only the same target if it is still the mob's target, in reach and in
     * sight. A wolf warns from as far as it can leap: if its target is not in reach when the warning ends, it leaps at it and
     * bites on contact, or lands having missed. A tamed wolf, or a wolf after another animal, attacks as in vanilla.
     * The pose is the synced "aggressive" flag, which is therefore off outside the warning.
     */
    public static final class WarnedStrikeGoal extends MeleeAttackGoal {
        /** Where the strike is: walking up, warning, in the air towards the target (wolves), standing after the swing. */
        public enum Phase { APPROACH, WINDUP, LEAP, RECOVERY }

        private final PathfinderMob attacker;
        private final Family family;
        private Phase phase = Phase.APPROACH;
        private int ticks;
        private @Nullable LivingEntity armed;
        private int strikes;

        WarnedStrikeGoal(PathfinderMob attacker, Family family, double speed, boolean followUnseen) {
            super(attacker, speed, followUnseen);
            this.attacker = attacker;
            this.family = family;
        }

        public Phase phase() {
            return phase;
        }

        /** Swings since the goal was made (for tests). */
        public int strikes() {
            return strikes;
        }

        /** Whether its hit on {@code target} is warned (true for zombies; for wolves, untamed against a player). */
        public boolean warns(LivingEntity target) {
            return family == Family.ZOMBIE || wolfWarns(attacker, target);
        }

        @Override
        public boolean canContinueToUse() {
            return phase == Phase.APPROACH ? super.canContinueToUse() : stillArmed();
        }

        /** A warning or recovery is not cut short by another goal (such as avoiding a llama). */
        @Override
        public boolean isInterruptable() {
            return phase == Phase.APPROACH;
        }

        @Override
        public void start() {
            super.start();
            phase = Phase.APPROACH;
            armed = null;
            attacker.setAggressive(false);
        }

        /** A warning in progress is dropped: no late hit. */
        @Override
        public void stop() {
            super.stop();
            pose(false);
            phase = Phase.APPROACH;
            armed = null;
        }

        @Override
        public void tick() {
            switch (phase) {
                case APPROACH -> super.tick();
                case WINDUP -> {
                    hold();
                    if (--ticks <= 0) {
                        release();
                    }
                }
                case LEAP -> {
                    hold();
                    ticks++;
                    if (reaches(armed) || ticks > 1 && attacker.onGround() || ticks >= LONGEST_LEAP) {
                        strike();
                    }
                }
                case RECOVERY -> {
                    hold();
                    if (--ticks <= 0) {
                        phase = Phase.APPROACH;
                    }
                }
            }
        }

        @Override
        protected void checkAndPerformAttack(LivingEntity target) {
            if (!warns(target)) {
                super.checkAndPerformAttack(target);
                return;
            }
            if (canPerformAttack(target) || canLeapAt(target)) {
                ReadableAttackBalance.Melee numbers = family.numbers();
                phase = Phase.WINDUP;
                ticks = numbers.windupTicks();
                armed = target;
                attacker.getNavigation().stop();
                pose(true);
                play(attacker, numbers.sound(), numbers.volume(), numbers.pitch());
            }
        }

        /** Stands still, facing its target (turning is not a lunge). */
        private void hold() {
            attacker.getNavigation().stop();
            LivingEntity target = attacker.getTarget();
            if (target != null) {
                attacker.getLookControl().setLookAt(target, 30.0f, 30.0f);
            }
        }

        private boolean canLeapAt(LivingEntity target) {
            double distance = attacker.distanceToSqr(target);
            return family == Family.WOLF && attacker.onGround() && distance >= LEAP_FROM_SQR && distance <= LEAP_TO_SQR
                    && attacker.getSensing().hasLineOfSight(target);
        }

        /** The warning is over: a target in reach is struck now, and a wolf leaps at one that is not. */
        private void release() {
            if (family == Family.WOLF && armed != null && attacker.onGround() && !reaches(armed)) {
                phase = Phase.LEAP;
                ticks = 0;
                Vec3 way = new Vec3(armed.getX() - attacker.getX(), 0, armed.getZ() - attacker.getZ());
                Vec3 towards = way.normalize().scale(Math.clamp((way.length() - 1) * LEAP_SPEED_PER_BLOCK, LEAP_SPEED, LONGEST_LEAP_SPEED));
                attacker.setDeltaMovement(towards.x, LEAP_SPEED, towards.z);
                attacker.hasImpulse = true;
            } else {
                strike();
            }
        }

        /** The one swing of this warning; then the recovery. */
        private void strike() {
            pose(false);
            LivingEntity target = armed;
            armed = null;
            phase = Phase.RECOVERY;
            ticks = family.numbers().recoveryTicks();
            strikes++;
            attacker.swing(InteractionHand.MAIN_HAND);
            if (reaches(target)) {
                if (!attacker.onGround()) {
                    attacker.setDeltaMovement(attacker.getDeltaMovement().multiply(0.2, 1, 0.2)); // the bite stops the leap at the target
                }
                attacker.doHurtTarget(target);
            }
        }

        private boolean reaches(@Nullable LivingEntity target) {
            return target != null && target == attacker.getTarget() && target.isAlive()
                    && attacker.isWithinMeleeAttackRange(target) && attacker.getSensing().hasLineOfSight(target);
        }

        /** The warned target is still the one it is after, alive and fair game. */
        private boolean stillArmed() {
            LivingEntity target = attacker.getTarget();
            if (target == null || !target.isAlive() || !attacker.isAlive()) {
                return false;
            }
            if (phase != Phase.RECOVERY && target != armed) {
                return false;
            }
            return !(target instanceof Player player) || !player.isSpectator() && !player.isCreative();
        }

        private void pose(boolean up) {
            attacker.setAggressive(up);
        }
    }

    private static boolean wolfWarns(Mob attacker, @Nullable LivingEntity target) {
        return attacker instanceof Wolf wolf && !wolf.isTame() && target instanceof Player;
    }

    /** The vanilla leap, except at a target the wolf warns: that leap is part of the strike and comes after the warning. */
    static final class UnwarnedLeapGoal extends LeapAtTargetGoal {
        private final Mob wolf;

        UnwarnedLeapGoal(Mob wolf) {
            super(wolf, LEAP_SPEED);
            this.wolf = wolf;
        }

        @Override
        public boolean canUse() {
            return !wolfWarns(wolf, wolf.getTarget()) && super.canUse();
        }
    }

    /** One sound when a skeleton or stray starts drawing its bow; the vanilla draw and release are untouched. */
    static final class DrawSoundGoal extends Goal {
        private final Mob archer;

        DrawSoundGoal(Mob archer) {
            this.archer = archer;
            setFlags(EnumSet.noneOf(Flag.class));
        }

        private boolean drawing() {
            return archer.isAlive() && archer.isUsingItem() && archer.getUseItem().getItem() instanceof BowItem;
        }

        @Override
        public boolean canUse() {
            return drawing();
        }

        @Override
        public boolean canContinueToUse() {
            return drawing();
        }

        @Override
        public void start() {
            ReadableAttackBalance.Draw numbers = ReadableAttackBalance.current().archer();
            play(archer, numbers.sound(), numbers.volume(), numbers.pitch());
        }
    }
}
