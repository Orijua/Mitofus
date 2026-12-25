package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.core.config.CovadongaBalance;
import com.orijua.mitofus.core.config.MobBalance;
import com.orijua.mitofus.feature.world.CovadongaCamp;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.UUID;

/**
 * The bandit of Covadonga's smoke camp (#437): the vindicator's body and iron axe, but one deliberate strike instead of its
 * own attack. He walks up to his target, stops, holds the axe up for the wind-up (synced, so the model shows it with sound
 * and effects off), then brings it down once: whoever is still in reach is hit unless a shield takes the blow. After the
 * strike he stands for a short recovery, longer after a blocked one, which is the window to answer. No fake-outs: a wind-up
 * always ends in its strike.
 * <p>
 * He keeps to his camp: he does not chase past its clearing, walks back to the fire, never joins a raid, takes no elite roll
 * and his axe never disables a shield. The players who hit him or blocked his strike are remembered for the reward
 * ({@link CovadongaCamp#defeated}). The numbers are the {@code camp} part of Covadonga's JSON.
 */
public class CovadongaBandit extends Vindicator {
    private static final EntityDataAccessor<Boolean> WINDING_UP = SynchedEntityData.defineId(CovadongaBandit.class,
            EntityDataSerializers.BOOLEAN);
    private static final String HOME = "MitofusHome";
    private static final String PARTICIPANTS = "MitofusParticipants";
    /** How close to his home he wanders when he has nobody to fight. */
    private static final int HOME_RADIUS = 6;

    private final Set<UUID> participants = new LinkedHashSet<>();
    private @Nullable BlockPos home;
    /** Made in {@link #registerGoals}, which the Mob constructor calls before this class's fields are initialised. */
    private StrikeGoal strike;

    public CovadongaBandit(EntityType<? extends Vindicator> type, Level level) {
        super(type, level);
        setCanJoinRaid(false);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(WINDING_UP, false);
    }

    /** Only his own goals: none of the raid, door or villager hunting goals of a vindicator. */
    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        strike = new StrikeGoal();
        goalSelector.addGoal(2, strike);
        goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 0.8));
        goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 8.0f));
        goalSelector.addGoal(10, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** Makes a fresh bandit for the camp at {@code home}: the axe, a level from the nearest player (never elite), kept loaded. */
    public void prepare(BlockPos home) {
        setHome(home);
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));
        setDropChance(EquipmentSlot.MAINHAND, 0.0f);
        setPersistenceRequired();
        Player nearest = level().getNearestPlayer(this, 128.0);
        int playerLevel = nearest != null ? com.orijua.mitofus.feature.progression.ProgressionService.get(nearest).level() : 0;
        MobBalance balance = MobBalance.current();
        MobLevelService.assign(this, new MobLevel(MobLevelRules.roll(balance, playerLevel, getRandom()).level(), false), balance);
    }

    private void setHome(BlockPos home) {
        this.home = home.immutable();
        restrictTo(home, HOME_RADIUS);
    }

    public @Nullable BlockPos home() {
        return home;
    }

    /** Whether he is holding the axe up before a strike (synced to clients for the pose). */
    public boolean isWindingUp() {
        return entityData.get(WINDING_UP);
    }

    /** The players who hit him or blocked his strike since he appeared. */
    public Set<UUID> participants() {
        return Set.copyOf(participants);
    }

    /** The strike's phase, for tests. */
    public StrikeGoal.Phase strikePhase() {
        return strike.phase;
    }

    @Override
    public boolean canJoinRaid() {
        return false;
    }

    @Override
    public boolean canBeLeader() {
        return false;
    }

    /** His axe does not knock a raised shield out of the player's hands: blocking is how the fight is meant to be answered. */
    @Override
    public boolean canDisableShield() {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    /**
     * A player's hit that lands makes them a participant. They are noted before the blow, so a killing blow counts at the
     * defeat; a blow that changed nothing (during the hurt cooldown, or cancelled) takes the note back.
     */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        UUID attacker = source.getEntity() instanceof ServerPlayer player ? player.getUUID() : null;
        boolean added = attacker != null && participants.add(attacker);
        float before = getHealth();
        boolean hurt = super.hurt(source, amount);
        if (added && !hurt && getHealth() >= before && isAlive()) {
            participants.remove(attacker);
        }
        return hurt;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level && isDeadOrDying()) {
            CovadongaCamp.defeated(level, this);
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        LivingEntity target = getTarget();
        if (target != null && home != null && !strike.busy() && !nearHome(target)) {
            setTarget(null);
        }
    }

    /** Whether {@code entity} is within the camp's clearing (anywhere, for a bandit with no camp). */
    boolean nearHome(LivingEntity entity) {
        double radius = CovadongaBalance.current().camp().clearingRadiusBlocks();
        return home == null || entity.distanceToSqr(home.getX() + 0.5, home.getY(), home.getZ() + 0.5) <= radius * radius;
    }

    /**
     * The axe comes down: a target still in reach and in sight is hit, unless its shield takes the blow. Returns whether a
     * shield blocked it; a blocker counts as a participant.
     */
    boolean strike(@Nullable LivingEntity target) {
        swing(InteractionHand.MAIN_HAND);
        CovadongaBalance.Camp camp = CovadongaBalance.current().camp();
        if (target == null || !target.isAlive() || distanceTo(target) > camp.strikeReachBlocks() || !hasLineOfSight(target)) {
            return false;
        }
        DamageSource source = damageSources().mobAttack(this);
        boolean blocked = target.isDamageSourceBlocked(source);
        float damage = (float) (camp.strikeDamage() * (1.0 + MobLevelRules.damageBonus(MobBalance.current(), MobLevelService.get(this))));
        if (target.hurt(source, damage) && !blocked) {
            target.knockback(0.4, Math.sin(Math.toRadians(getYRot())), -Math.cos(Math.toRadians(getYRot())));
        }
        if (blocked && target instanceof ServerPlayer player) {
            participants.add(player.getUUID());
        }
        return blocked;
    }

    /** For game tests: the axe comes down on {@code target} now (see {@link #strike}). */
    public boolean strikeAt(LivingEntity target) {
        return strike(target);
    }

    private void setWindingUp(boolean windingUp) {
        entityData.set(WINDING_UP, windingUp);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (home != null) {
            tag.put(HOME, NbtUtils.writeBlockPos(home));
        }
        ListTag list = new ListTag();
        participants.forEach(uuid -> list.add(NbtUtils.createUUID(uuid)));
        tag.put(PARTICIPANTS, list);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setCanJoinRaid(false);
        NbtUtils.readBlockPos(tag, HOME).ifPresent(this::setHome);
        participants.clear();
        for (Tag uuid : tag.getList(PARTICIPANTS, Tag.TAG_INT_ARRAY)) {
            participants.add(NbtUtils.loadUUID(uuid));
        }
    }

    /** Approach, wind-up, strike and recovery against the current target. */
    public final class StrikeGoal extends Goal {
        /** Where the strike is: walking up, axe held up, standing after the blow. */
        public enum Phase { APPROACH, WINDUP, RECOVERY }

        private Phase phase = Phase.APPROACH;
        private int ticks;
        private int repath;

        StrikeGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        /** In the middle of a wind-up or recovery, which always run to their end. */
        boolean busy() {
            return phase != Phase.APPROACH;
        }

        @Override
        public boolean canUse() {
            LivingEntity target = getTarget();
            return target != null && target.isAlive() && nearHome(target);
        }

        @Override
        public boolean canContinueToUse() {
            return busy() || canUse();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            setAggressive(true);
            phase = Phase.APPROACH;
            repath = 0;
        }

        @Override
        public void stop() {
            setAggressive(false);
            setWindingUp(false);
            phase = Phase.APPROACH;
            getNavigation().stop();
        }

        @Override
        public void tick() {
            LivingEntity target = getTarget();
            CovadongaBalance.Camp camp = CovadongaBalance.current().camp();
            if (target != null) {
                getLookControl().setLookAt(target, 30.0f, 30.0f);
            }
            switch (phase) {
                case APPROACH -> {
                    if (target == null) {
                        return;
                    }
                    if (distanceTo(target) <= camp.strikeReachBlocks() * 0.8 && hasLineOfSight(target)) {
                        getNavigation().stop();
                        phase = Phase.WINDUP;
                        ticks = camp.windupTicks();
                        setWindingUp(true);
                        SoundEvent sound = BuiltInRegistries.SOUND_EVENT.get(camp.windupSound());
                        if (sound != null) {
                            level().playSound(null, getX(), getY(), getZ(), sound, SoundSource.HOSTILE, 1.0f, 0.8f);
                        }
                    } else if (--repath <= 0) {
                        repath = 10;
                        getNavigation().moveTo(target, 1.0);
                    }
                }
                case WINDUP -> {
                    getNavigation().stop();
                    if (--ticks <= 0) {
                        setWindingUp(false);
                        boolean blocked = strike(target);
                        phase = Phase.RECOVERY;
                        ticks = blocked ? camp.blockedRecoveryTicks() : camp.recoveryTicks();
                    }
                }
                case RECOVERY -> {
                    getNavigation().stop();
                    if (--ticks <= 0) {
                        phase = Phase.APPROACH;
                        repath = 0;
                    }
                }
            }
        }
    }
}
