package com.orijua.mitofus.feature.mob;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.TarascaBalance;
import com.orijua.mitofus.core.registry.ModEffects;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * La Tarasca, the region boss of the northern plateau (#403): a shelled, four-legged beast with a boss bar, a fixed Earth
 * element and three phases (numbers in {@code tarasca/default.json}, see {@link TarascaBalance}). Its mechanic is shell and
 * charge:
 * <ul>
 *   <li>Phase one: bites, and every few seconds paws the ground and charges in a straight line; a hit throws the player
 *   back. After a charge it is dazed and takes more damage: the window to strike.</li>
 *   <li>Phase two (at 66 %): it also hides in its shell, where it takes no damage, and rolls at the player; then it is dazed.</li>
 *   <li>Phase three (at 33 %): faster and more often; where each charge or roll ends, rubble bursts out and slows.</li>
 * </ul>
 * Left alone it heals and, once whole, calms back to phase one. It digs out at the Tarasca's Hollow ({@link TarascaRising}).
 */
public class Tarasca extends Monster implements BossMob {
    /** What it is doing, synced so the client can pose it. */
    public enum State { WALK, WINDUP, CHARGE, ROLL, DAZED }

    public static final ResourceLocation RUBBLE_CUE = Mitofus.id("earth_ring");
    public static final ResourceLocation CLANK_CUE = Mitofus.id("tarasca_clank");
    /** Her daze ends and she takes normal damage again. */
    public static final ResourceLocation RECOVER_CUE = Mitofus.id("tarasca_recover");
    /** The reach of that cue's ring, in widths of her hitbox: wide enough to show around her shell and legs. */
    private static final double RECOVER_RING = 1.5;
    private static final ResourceLocation ENRAGED_SPEED = Mitofus.id("tarasca_enraged");
    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(Tarasca.class, EntityDataSerializers.INT);

    private final ServerBossEvent bossEvent = new ServerBossEvent(BossSupport.barName(this), BossEvent.BossBarColor.WHITE,
            BossEvent.BossBarOverlay.NOTCHED_10);
    /** 1, 2 or 3; only goes up during a fight and back to 1 once healed. Saved. */
    private int phase = 1;
    private int ticksSinceHurt;
    private int chargeCooldown;
    private int rollCooldown;
    /** Ticks left in the current state (windup, charge, roll or daze). */
    private int stateTicks;
    private Vec3 chargeDirection = Vec3.ZERO;
    /** Who this charge or roll already hit: once each. */
    private final Set<UUID> struck = new HashSet<>();

    public Tarasca(EntityType<? extends Tarasca> type, Level level) {
        super(type, level);
        xpReward = 40;
        setPersistenceRequired();
        TarascaBalance balance = TarascaBalance.current();
        chargeCooldown = balance.charge().intervalTicks(1);
        rollCooldown = balance.roll().everySeconds() * 20;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 220.0)
                .add(Attributes.ATTACK_DAMAGE, 8.0)
                .add(Attributes.ARMOR, 12.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.8)
                .add(Attributes.FOLLOW_RANGE, 32.0)
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, State.WALK.ordinal());
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 12.0f));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public State state() {
        int ordinal = entityData.get(STATE);
        return ordinal >= 0 && ordinal < State.values().length ? State.values()[ordinal] : State.WALK;
    }

    private void setState(State state, int ticks) {
        entityData.set(STATE, state.ordinal());
        stateTicks = ticks;
        boolean free = state == State.WALK;
        goalSelector.setControlFlag(Goal.Flag.MOVE, free);
        goalSelector.setControlFlag(Goal.Flag.LOOK, free);
        if (!free) {
            getNavigation().stop();
        }
    }

    /** In its shell (rolling) it takes no damage. */
    public boolean inShell() {
        return state() == State.ROLL;
    }

    public boolean isDazed() {
        return state() == State.DAZED;
    }

    @Override
    public Optional<ResourceLocation> element() {
        return Optional.of(TarascaBalance.current().element());
    }

    @Override
    public int phase() {
        return phase;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!level().isClientSide && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            if (inShell()) {
                if (source.getEntity() != null) {
                    VfxEvents.on(this, CLANK_CUE, this);
                    playSound(SoundEvents.SHIELD_BLOCK, 1.0f, 0.6f);
                }
                return false;
            }
            if (isDazed()) {
                amount *= (float) TarascaBalance.current().dazedDamageTaken();
            }
        }
        boolean hurt = super.hurt(source, amount);
        if (hurt) {
            ticksSinceHurt = 0;
        }
        if (hurt && !level().isClientSide && isAlive()) {
            int reached = TarascaBalance.current().phaseAt(getHealth() / getMaxHealth());
            if (phase < 2 && reached >= 2) {
                phase = 2;
                rollCooldown = Math.min(rollCooldown, 60);
                bossEvent.setColor(BossEvent.BossBarColor.YELLOW);
                playSound(SoundEvents.RAVAGER_ROAR, 2.0f, 0.8f);
                BossSupport.announce(this, bossEvent, "message.mitofus.tarasca_phase_two");
            }
            if (phase < 3 && reached >= 3) {
                phase = 3;
                applyEnragedSpeed();
                bossEvent.setColor(BossEvent.BossBarColor.RED);
                playSound(SoundEvents.RAVAGER_ROAR, 2.0f, 0.6f);
                BossSupport.announce(this, bossEvent, "message.mitofus.tarasca_enraged");
            }
        }
        return hurt;
    }

    private void applyEnragedSpeed() {
        getAttribute(Attributes.MOVEMENT_SPEED).addOrUpdateTransientModifier(new AttributeModifier(ENRAGED_SPEED,
                TarascaBalance.current().phaseThreeSpeedBonus(), AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
    }

    private void calmDown() {
        phase = 1;
        getAttribute(Attributes.MOVEMENT_SPEED).removeModifier(ENRAGED_SPEED);
        bossEvent.setColor(BossEvent.BossBarColor.WHITE);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        ticksSinceHurt++;
        TarascaBalance balance = TarascaBalance.current();
        LivingEntity target = getTarget();
        switch (state()) {
            case WALK -> {
                boolean engaged = target != null && target.isAlive();
                if (engaged && phase >= 2 && --rollCooldown <= 0) {
                    startRoll(balance);
                } else if (engaged && --chargeCooldown <= 0 && distanceToSqr(target) <= balance.charge().range() * balance.charge().range()) {
                    startWindup(balance);
                }
            }
            case WINDUP -> {
                if (target != null) {
                    getLookControl().setLookAt(target, 30.0f, 30.0f);
                }
                if (tickCount % 5 == 0) {
                    dust(8);
                }
                if (--stateTicks <= 0) {
                    startCharge(balance, target);
                }
            }
            case CHARGE -> moveOn(balance, balance.charge().speed(), balance.charge().damage(), true);
            case ROLL -> {
                if (target != null) {
                    Vec3 toward = target.position().subtract(position()).multiply(1, 0, 1);
                    if (toward.lengthSqr() > 0.01) {
                        chargeDirection = toward.normalize();
                    }
                }
                moveOn(balance, balance.roll().speed(), balance.roll().damage(), false);
            }
            case DAZED -> {
                if (tickCount % 10 == 0 && level() instanceof ServerLevel server) {
                    server.sendParticles(ParticleTypes.CRIT, getX(), getY() + getBbHeight() + 0.3, getZ(), 3, 0.3, 0.1, 0.3, 0.0);
                }
                if (--stateTicks <= 0) {
                    setState(State.WALK, 0);
                    VfxEvents.cast(this, Optional.empty(), RECOVER_CUE, position(), getLookAngle(), RECOVER_RING * getBbWidth(), 360,
                            Optional.of(balance.element()), phase);
                }
            }
        }
        if (tickCount % 20 == 0) {
            if (BossSupport.healIfLeftAlone(this, ticksSinceHurt, balance.outOfCombatTicks(), balance.regenPercent()) && phase > 1) {
                calmDown();
            }
            if (TarascaRising.sinkIfLeft(this, ticksSinceHurt)) {
                return;
            }
            BossSupport.showBarNear(this, bossEvent);
        }
        bossEvent.setProgress(getHealth() / getMaxHealth());
    }

    /** It paws the ground before a charge: the player's warning. */
    public void startWindup(TarascaBalance balance) {
        setState(State.WINDUP, balance.charge().windupTicks());
        playSound(SoundEvents.RAVAGER_STEP, 1.5f, 0.6f);
        playSound(SoundEvents.POLAR_BEAR_WARNING, 1.5f, 0.6f);
    }

    /** Runs straight at where the target stands now. */
    public void startCharge(TarascaBalance balance, LivingEntity target) {
        Vec3 toward = target != null ? target.position().subtract(position()).multiply(1, 0, 1) : getLookAngle().multiply(1, 0, 1);
        chargeDirection = toward.lengthSqr() > 0.01 ? toward.normalize() : Vec3.directionFromRotation(0, getYRot());
        setYRot((float) (Math.atan2(chargeDirection.z, chargeDirection.x) * 180.0 / Math.PI) - 90.0f);
        yBodyRot = getYRot();
        struck.clear();
        setState(State.CHARGE, balance.charge().maxTicks());
        playSound(SoundEvents.RAVAGER_ROAR, 1.5f, 1.0f);
    }

    /** Hides in its shell and rolls at the target. */
    public void startRoll(TarascaBalance balance) {
        struck.clear();
        setState(State.ROLL, balance.roll().durationSeconds() * 20);
        playSound(SoundEvents.SHULKER_CLOSE, 1.5f, 0.5f);
    }

    /** One tick of a charge or a roll: move, hit who it touches once, and stop at a wall or when its time is up. */
    private void moveOn(TarascaBalance balance, double speed, double damage, boolean throwBack) {
        setDeltaMovement(chargeDirection.x * speed, getDeltaMovement().y, chargeDirection.z * speed);
        if (tickCount % 3 == 0) {
            dust(4);
        }
        for (Player player : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(0.4),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative() && !struck.contains(p.getUUID()))) {
            struck.add(player.getUUID());
            strike(player, damage, throwBack ? balance.charge().knockback() : 0.0);
        }
        if (--stateTicks <= 0 || horizontalCollision) {
            endMove(balance);
        }
    }

    /**
     * One blow of a charge or a roll. A charge throws back whoever it reaches, even behind a raised shield: only a steady
     * shield (the Tarasca Shell) keeps its holder in place. Only a blow that lands shows its impact, never a blocked one.
     */
    public void strike(Player player, double damage, double knockback) {
        if (player.hurt(damageSources().mobAttack(this), (float) damage)) {
            VfxEvents.blow(this, BossSupport.impactCue(TarascaBalance.current().element()), player);
        }
        if (knockback > 0) {
            player.knockback(knockback, -chargeDirection.x, -chargeDirection.z);
            player.hurtMarked = true;
        }
    }

    /** A charge or a roll ended: rubble in phase three, then it is dazed. */
    public void endMove(TarascaBalance balance) {
        setDeltaMovement(Vec3.ZERO.add(0, getDeltaMovement().y, 0));
        if (phase >= 3) {
            rubbleAmong(((ServerLevel) level()).players());
        }
        TarascaBalance.Charge charge = balance.charge();
        chargeCooldown = charge.intervalTicks(phase);
        rollCooldown = balance.roll().everySeconds() * 20;
        setState(State.DAZED, charge.dazeSeconds() * 20);
        playSound(SoundEvents.ANVIL_LAND, 0.8f, 0.5f);
    }

    /** The rubble burst around it among {@code players} (the level's, or a test's). Returns those caught. */
    public Map<Player, Float> rubbleAmong(List<? extends Player> players) {
        TarascaBalance balance = TarascaBalance.current();
        TarascaBalance.Rubble rubble = balance.rubble();
        Map<Player, Float> caught = BossSupport.hitAround(this, position(), players, rubble.radius(), rubble.damage(), balance.element());
        if (rubble.slowSeconds() > 0) {
            caught.keySet().forEach(player -> player.addEffect(new MobEffectInstance(ModEffects.SLOWED, rubble.slowSeconds() * 20, 1), this));
        }
        VfxEvents.cast(this, Optional.empty(), RUBBLE_CUE, position(), getLookAngle(), rubble.radius(), 360, Optional.of(balance.element()), phase);
        dust(30);
        return caught;
    }

    private void dust(int count) {
        if (level() instanceof ServerLevel server) {
            BlockPos below = blockPosition().below();
            var state = server.getBlockState(below).isAir() ? Blocks.DIRT.defaultBlockState() : server.getBlockState(below);
            server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state), getX(), getY() + 0.1, getZ(), count,
                    getBbWidth() / 2, 0.1, getBbWidth() / 2, 0.1);
        }
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossEvent.removePlayer(player);
    }

    @Override
    public void setCustomName(Component name) {
        super.setCustomName(name);
        bossEvent.setName(BossSupport.barName(this));
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Phase", phase);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        phase = tag.contains("Phase") ? Math.clamp(tag.getInt("Phase"), 1, 3) : 1;
        if (phase >= 3) {
            applyEnragedSpeed();
        }
        bossEvent.setColor(phase >= 3 ? BossEvent.BossBarColor.RED : phase == 2 ? BossEvent.BossBarColor.YELLOW : BossEvent.BossBarColor.WHITE);
        if (hasCustomName()) {
            bossEvent.setName(BossSupport.barName(this));
        }
    }

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.RAVAGER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.RAVAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.RAVAGER_DEATH;
    }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        playSound(SoundEvents.RAVAGER_STEP, 0.4f, 0.7f);
    }
}
