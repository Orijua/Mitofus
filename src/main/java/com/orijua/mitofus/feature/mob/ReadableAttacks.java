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
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.ZombieAttackGoal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BowItem;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Common mobs warn before they strike (#575), so a new player can read the first fights: a zombie raises its arms with one
 * grunt and swings once, a hostile wolf tilts its head with one growl and bites once, and a skeleton or stray makes one sound
 * when it starts its (vanilla) draw. The hit is the mob's own vanilla hit, with its damage, reach and shield rules; it lands
 * once, when the warning ends, on a target still in reach and in sight. Then the mob stands for a short recovery: the window
 * to answer. The pose is synced vanilla state, so it shows with effects reduced or off and the sound muted.
 * <p>
 * Only the entity types listed in {@link ReadableAttackBalance} are changed, and only while their attack goal is the vanilla
 * one: a mob whose goal another mod replaced keeps its behaviour. The Keeper of Altamira and every Mitofus mob stay as they
 * are. Goals are not saved, so they are set again on every join: nothing is migrated and nothing of an attack in progress is
 * saved, and an unload, a dimension change or a lost target drops the warning without a hit.
 */
public final class ReadableAttacks {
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
            return replaceMelee(mob, MeleeAttackGoal.class, () -> new WarnedStrikeGoal(mob, Family.WOLF, 1.0, true));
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
        /** Zombies: against any target; the arms go up (the synced "aggressive" flag) for the warning only. */
        ZOMBIE,
        /** Wolves: only an untamed wolf after a player; the head tilts (the synced "interested" flag). */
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
     * sight. A tamed wolf, or a wolf after another animal, attacks as in vanilla.
     */
    public static final class WarnedStrikeGoal extends MeleeAttackGoal {
        /** Where the strike is: walking up, warning, standing after the swing. */
        public enum Phase { APPROACH, WINDUP, RECOVERY }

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
            return family == Family.ZOMBIE || attacker instanceof Wolf wolf && !wolf.isTame() && target instanceof Player;
        }

        @Override
        public boolean canContinueToUse() {
            return phase == Phase.APPROACH ? super.canContinueToUse() : stillArmed();
        }

        /** A warning or recovery is not cut short by another goal (such as the wolf's leap). */
        @Override
        public boolean isInterruptable() {
            return phase == Phase.APPROACH;
        }

        @Override
        public void start() {
            super.start();
            phase = Phase.APPROACH;
            armed = null;
            if (family == Family.ZOMBIE) {
                attacker.setAggressive(false);
            }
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
            if (canPerformAttack(target)) {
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

        /** The one swing at the end of the warning; then the recovery. */
        private void release() {
            pose(false);
            LivingEntity target = armed;
            armed = null;
            phase = Phase.RECOVERY;
            ticks = family.numbers().recoveryTicks();
            strikes++;
            attacker.swing(InteractionHand.MAIN_HAND);
            if (target != null && target == attacker.getTarget() && target.isAlive()
                    && attacker.isWithinMeleeAttackRange(target) && attacker.getSensing().hasLineOfSight(target)) {
                attacker.doHurtTarget(target);
            }
        }

        /** The warned target is still the one it is after, alive and fair game. */
        private boolean stillArmed() {
            LivingEntity target = attacker.getTarget();
            if (target == null || !target.isAlive() || !attacker.isAlive()) {
                return false;
            }
            if (phase == Phase.WINDUP && target != armed) {
                return false;
            }
            return !(target instanceof Player player) || !player.isSpectator() && !player.isCreative();
        }

        private void pose(boolean up) {
            if (family == Family.ZOMBIE) {
                attacker.setAggressive(up);
            } else if (attacker instanceof Wolf wolf) {
                wolf.setIsInterested(up);
            }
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
