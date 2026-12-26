package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.core.config.ReadableAttackBalance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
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
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.Deque;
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
 * are. A profile of the balance can also make the mob press its target: it closes in for the first part of the warning, then
 * fixes its direction ahead of whoever keeps walking (the moment to change direction), lunges, and is not pushed back meanwhile. Goals are not saved, so they are set again on every join: nothing is migrated and nothing of an attack in progress is
 * saved, and an unload, a dimension change or a lost target drops the warning without a hit.
 */
public final class ReadableAttacks {
    /** The vanilla wolf's leap: its push, sideways and up, and how far its target may be (2 to 4 blocks). */
    private static final float LEAP_SPEED = 0.4f;
    /** The vanilla push carries a wolf 2 blocks, short of the farthest targets: a longer leap pushes this much per block, up to a 5-block way. */
    private static final double LEAP_SPEED_PER_BLOCK = 0.25;
    private static final double LONGEST_LEAP_SPEED = 4 * LEAP_SPEED_PER_BLOCK;
    private static final double LEAP_FROM_SQR = 4.0;
    private static final double LEAP_TO_SQR = 16.0;
    /** While it warns, a wolf comes no nearer than 2.5 blocks: its last steps still carry it on, and it needs room to leap. */
    private static final double LEAP_ROOM_SQR = 6.25;
    /** A leap that lands nowhere (water, a web) ends after this many ticks. */
    private static final int LONGEST_LEAP = 20;

    private ReadableAttacks() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(ReadableAttacks::onJoin);
        gameBus.addListener(ReadableAttacks::onKnockBack);
    }

    private static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof PathfinderMob mob) {
            prepare(mob, event.getLevel().dimension().location(), ReadableAttackBalance.current());
        }
    }

    /** Asked at each blow and never stored on the mob, so nothing is left behind however the strike ends. The blow that kills pushes. */
    private static void onKnockBack(LivingKnockBackEvent event) {
        if (event.getEntity() instanceof PathfinderMob mob && !mob.level().isClientSide() && !mob.isDeadOrDying()) {
            strikeGoal(mob).ifPresent(goal -> event.setStrength((float) (event.getStrength() * (1 - goal.knockbackResistance()))));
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
        if (mob instanceof Zombie && balance.meleeFor(type).isPresent()) {
            return replaceMelee(mob, ZombieAttackGoal.class, () -> new WarnedStrikeGoal(mob, Family.ZOMBIE, 1.0, false));
        }
        if (mob instanceof Wolf && balance.meleeFor(type).isPresent()) {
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
        WOLF
    }

    /**
     * The vanilla melee attack (walking up, path finding, reach and the hit itself), with a warning before each hit and a
     * recovery after it. While they run nothing else takes over, and the mob stands still except for the advance and the lunge
     * its profile may give it. The warning always ends in its one swing, which hits only the same target if it is still the
     * mob's target, in reach, in front (once the direction is fixed) and in sight. A wolf warns from as far as it can leap: if its target is not in reach when the warning ends, it leaps at it and
     * bites on contact, or lands having missed. A tamed wolf, or a wolf after another animal, attacks as in vanilla.
     * The pose is the synced "aggressive" flag, which is therefore off outside the warning.
     */
    public static final class WarnedStrikeGoal extends MeleeAttackGoal {
        /** Where the strike is: walking up, warning, pushing forward (lunges), in the air towards the target (wolves), standing after the swing. */
        public enum Phase { APPROACH, WINDUP, LUNGE, LEAP, RECOVERY }

        /** A target this near has no side to step to: it is always in front. */
        private static final double TOUCHING = 0.3;
        /** How often the mob looks for its way again while it advances. */
        private static final int ADVANCE_REPATH = 4;
        /** Over how many ticks it reads the target's movement: short, so a player who turns in time is not followed. */
        private static final int READ_TICKS = 3;
        /** About how long a lunge and a leap take to reach the target. */
        private static final int LUNGE_TRAVEL = 2;
        private static final int LEAP_TRAVEL = 7;
        /** A lunge stops this short of the spot it aims at, face to face. */
        private static final double FACE_TO_FACE = 0.8;
        /** Even at a target that walks into it, a lunge is seen. */
        private static final double SHORTEST_LUNGE = 1.2;

        private final PathfinderMob attacker;
        private final Family family;
        private final double speed;
        private Phase phase = Phase.APPROACH;
        /** The numbers of the strike in progress: a reload does not change it halfway. */
        private @Nullable ReadableAttackBalance.Melee numbers;
        /** Where the strike goes (horizontal, length 1) and the spot it aims at, once the mob has stopped turning. */
        private @Nullable Vec3 direction;
        private @Nullable Vec3 aim;
        /** Where the target stood at the start of each of the last ticks of the warning, newest first. */
        private final Deque<Vec3> seen = new ArrayDeque<>();
        private int ticks;
        private @Nullable LivingEntity armed;
        private int strikes;

        WarnedStrikeGoal(PathfinderMob attacker, Family family, double speed, boolean followUnseen) {
            super(attacker, speed, followUnseen);
            this.attacker = attacker;
            this.family = family;
            this.speed = speed;
        }

        public Phase phase() {
            return phase;
        }

        /** Swings since the goal was made (for tests). */
        public int strikes() {
            return strikes;
        }

        /** Whether the mob has fixed the direction of its strike (for tests). */
        public boolean committed() {
            return direction != null;
        }

        /** The share of a blow's knockback it ignores now: from the warning until the strike ends. */
        double knockbackResistance() {
            return numbers == null || phase == Phase.APPROACH || phase == Phase.RECOVERY ? 0 : numbers.knockbackResistance();
        }

        /** Whether its hit on {@code target} is warned (true for zombies; for wolves, untamed against a player). */
        public boolean warns(LivingEntity target) {
            return family == Family.ZOMBIE || wolfWarns(attacker, target);
        }

        private Optional<ReadableAttackBalance.Melee> profile() {
            return ReadableAttackBalance.current().meleeFor(BuiltInRegistries.ENTITY_TYPE.getKey(attacker.getType()));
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
            reset();
            attacker.setAggressive(false);
        }

        /** A warning in progress is dropped: no late hit. */
        @Override
        public void stop() {
            super.stop();
            pose(false);
            reset();
        }

        private void reset() {
            phase = Phase.APPROACH;
            armed = null;
            numbers = null;
            direction = null;
            aim = null;
            seen.clear();
        }

        @Override
        public void tick() {
            switch (phase) {
                case APPROACH -> super.tick();
                case WINDUP -> {
                    ticks--;
                    watch();
                    if (numbers.windupTicks() - ticks <= numbers.advanceTicks()) {
                        advance();
                    } else {
                        if (direction == null && numbers.fixesDirection()) {
                            commit();
                        }
                        hold();
                    }
                    if (ticks <= 0) {
                        release();
                    }
                }
                case LUNGE -> {
                    hold();
                    if (reaches(armed) || --ticks <= 0) {
                        strike();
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
                        reset();
                    }
                }
            }
        }

        @Override
        protected void checkAndPerformAttack(LivingEntity target) {
            Optional<ReadableAttackBalance.Melee> profile = warns(target) ? profile() : Optional.empty();
            if (profile.isEmpty()) {
                super.checkAndPerformAttack(target);
                return;
            }
            if (canPerformAttack(target) || canPress(target, profile.get().startDistance()) || canLeapAt(target)) {
                numbers = profile.get();
                phase = Phase.WINDUP;
                ticks = numbers.windupTicks();
                armed = target;
                if (numbers.advanceTicks() == 0) {
                    attacker.getNavigation().stop();
                }
                pose(true);
                play(attacker, numbers.sound(), numbers.volume(), numbers.pitch());
            }
        }

        /** Keeps closing in on its target and turning to it, warning all the while. A wolf keeps the room it needs to leap. */
        private void advance() {
            attacker.getLookControl().setLookAt(armed, 30.0f, 30.0f);
            if (family == Family.WOLF && attacker.distanceToSqr(armed) < LEAP_ROOM_SQR) {
                attacker.getNavigation().stop();
            } else if (ticks % ADVANCE_REPATH == 0 || attacker.getNavigation().isDone()) {
                attacker.getNavigation().moveTo(armed, speed * numbers.advanceSpeed());
            }
        }

        private void watch() {
            seen.addFirst(armed.position());
            if (seen.size() > READ_TICKS + 1) {
                seen.removeLast();
            }
        }

        /** How far the target moves in a tick, going by its last steps (a player's own speed is not known to the server). */
        private Vec3 pace() {
            return seen.size() < 2 ? Vec3.ZERO : seen.getFirst().subtract(seen.getLast()).multiply(1, 0, 1).scale(1.0 / (seen.size() - 1));
        }

        /** Stops turning: from here on the strike goes to where the target will be if it keeps walking as it does now. */
        private void commit() {
            int travel = family == Family.WOLF ? LEAP_TRAVEL : LUNGE_TRAVEL;
            aim = armed.position().add(pace().scale(numbers.lead() * (Math.max(ticks, 0) + travel)));
            Vec3 way = new Vec3(aim.x - attacker.getX(), 0, aim.z - attacker.getZ());
            direction = way.lengthSqr() > 1.0E-4 ? way.normalize() : Vec3.directionFromRotation(0, attacker.getYRot());
        }

        /** Stands still, facing its target, or the direction it fixed until the strike is over. */
        private void hold() {
            attacker.getNavigation().stop();
            if (direction != null && phase != Phase.RECOVERY) {
                float yaw = (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
                attacker.setYRot(yaw);
                attacker.setYBodyRot(yaw);
                attacker.getLookControl().setLookAt(attacker.getEyePosition().add(direction.scale(4)));
                return;
            }
            LivingEntity target = attacker.getTarget();
            if (target != null) {
                attacker.getLookControl().setLookAt(target, 30.0f, 30.0f);
            }
        }

        /** Near enough to start warning while it closes in: at a height it can hit, so not at the foot of a pillar. */
        private boolean canPress(LivingEntity target, double startDistance) {
            double x = target.getX() - attacker.getX();
            double z = target.getZ() - attacker.getZ();
            return x * x + z * z <= startDistance * startDistance
                    && target.getHitbox().minY < attacker.getBoundingBox().maxY && target.getHitbox().maxY > attacker.getBoundingBox().minY
                    && attacker.getSensing().hasLineOfSight(target);
        }

        private boolean canLeapAt(LivingEntity target) {
            double distance = attacker.distanceToSqr(target);
            return family == Family.WOLF && attacker.onGround() && distance >= LEAP_FROM_SQR && distance <= LEAP_TO_SQR
                    && attacker.getSensing().hasLineOfSight(target);
        }

        /** The warning is over: a target in reach is struck now, a wolf leaps at one that is not, and a zombie may lunge. */
        private void release() {
            if (direction == null && numbers.fixesDirection()) {
                commit(); // it advanced for the whole warning
            }
            if (family == Family.WOLF && attacker.onGround() && !reaches(armed)) {
                phase = Phase.LEAP;
                ticks = 0;
                Vec3 to = aim != null ? aim : armed.position();
                Vec3 way = new Vec3(to.x - attacker.getX(), 0, to.z - attacker.getZ());
                Vec3 towards = (direction != null ? direction : way.normalize())
                        .scale(Math.clamp((way.length() - 1) * LEAP_SPEED_PER_BLOCK, LEAP_SPEED, LONGEST_LEAP_SPEED));
                push(new Vec3(towards.x, LEAP_SPEED, towards.z));
                return;
            }
            phase = Phase.LUNGE;
            ticks = numbers.strikeTicks();
            if (family == Family.ZOMBIE && numbers.lungeBlocks() > 0 && attacker.onGround()) {
                double way = Math.sqrt(Mth.square(aim.x - attacker.getX()) + Mth.square(aim.z - attacker.getZ()));
                double blocks = Math.clamp(way - FACE_TO_FACE, Math.min(SHORTEST_LUNGE, numbers.lungeBlocks()), numbers.lungeBlocks());
                Vec3 lunge = direction.scale(blocks * (1 - groundDrag()));
                push(new Vec3(lunge.x, attacker.getDeltaMovement().y, lunge.z));
            }
            if (reaches(armed) || --ticks <= 0) {
                strike();
            }
        }

        private void push(Vec3 movement) {
            attacker.setDeltaMovement(movement);
            attacker.hasImpulse = true;
        }

        /** The share of its speed a mob keeps each tick on the block it stands on (vanilla): a push of 1 carries it 1 / (1 - drag) blocks. */
        private double groundDrag() {
            BlockPos below = attacker.getBlockPosBelowThatAffectsMyMovement();
            return attacker.level().getBlockState(below).getFriction(attacker.level(), below, attacker) * 0.91;
        }

        /** The one swing of this warning; then the recovery. */
        private void strike() {
            pose(false);
            LivingEntity target = armed;
            boolean lands = reaches(target);
            armed = null;
            phase = Phase.RECOVERY;
            ticks = numbers.recoveryTicks();
            strikes++;
            attacker.swing(InteractionHand.MAIN_HAND);
            if (lands) {
                if (!attacker.onGround() || numbers.lungeBlocks() > 0) {
                    attacker.setDeltaMovement(attacker.getDeltaMovement().multiply(0.2, 1, 0.2)); // the hit stops the leap or lunge at the target
                }
                attacker.doHurtTarget(target);
            }
        }

        private boolean reaches(@Nullable LivingEntity target) {
            return target != null && target == attacker.getTarget() && target.isAlive()
                    && attacker.isWithinMeleeAttackRange(target) && inFront(target) && attacker.getSensing().hasLineOfSight(target);
        }

        private boolean inFront(LivingEntity target) {
            if (direction == null) {
                return true;
            }
            Vec3 way = new Vec3(target.getX() - attacker.getX(), 0, target.getZ() - attacker.getZ());
            return way.length() <= TOUCHING || way.normalize().dot(direction) >= Math.cos(Math.toRadians(numbers.arcDegrees() / 2.0));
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
