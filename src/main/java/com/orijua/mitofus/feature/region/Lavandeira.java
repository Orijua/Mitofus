package com.orijua.mitofus.feature.region;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.RegionMobBalance;
import com.orijua.mitofus.core.registry.ModEffects;
import com.orijua.mitofus.feature.mob.BossRising;
import com.orijua.mitofus.feature.quest.goal.GoalTracker;
import com.orijua.mitofus.feature.world.MitofusWorld;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/**
 * The lavandeira: an old woman who washes at a spring at night. Alone and harmless until she is hit or a player who took the
 * other end of her sheet twists the same way as she does. The wringing: used, she turns and holds out one end; then she leans
 * to one side, and the player answers with a step to a side. Against her lean she nods, blesses that player and fades; with it
 * she screams and fights. Not answering or leaving is safe. She fights with a crack of the sheet in front of her, after a
 * warning that fixes where it will land. Her numbers are {@link RegionMobBalance#lavandeira()}; {@link LavandeiraNight} puts
 * her at her place, once a night.
 */
public class Lavandeira extends Monster {
    /** What she is doing, synced so the client can pose her. */
    public enum State {
        WASHING, OFFERING, LEANING, NODDING, CHASING, WARNING, RECOVERING;

        /** She holds the sheet with a player. */
        public boolean wringing() {
            return this == OFFERING || this == LEANING;
        }

        public boolean fighting() {
            return ordinal() >= CHASING.ordinal();
        }
    }

    /** Reached by a player who comes close to her; it solves the rumor. */
    public static final ResourceLocation MET = Mitofus.id("met_lavandeira");
    private static final double MEET_RANGE = 8.0;
    /** She starts the crack a little inside its reach, so standing still is not a way out. */
    private static final double START_MARGIN = 0.8;
    private static final int SPLASH_TICKS = 50;

    private static final EntityDataAccessor<Integer> STATE = SynchedEntityData.defineId(Lavandeira.class, EntityDataSerializers.INT);
    /** The side she leans to: 1 her left, -1 her right. */
    private static final EntityDataAccessor<Integer> SIDE = SynchedEntityData.defineId(Lavandeira.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Optional<UUID>> HOLDER = SynchedEntityData.defineId(Lavandeira.class, EntityDataSerializers.OPTIONAL_UUID);

    private static final String HOME_YAW = "home_yaw";
    private static final String NIGHT = "night";
    private static final String SEEN_NIGHT = "seen_night";
    private static final String ANGRY = "angry";

    /** Where she looks while she washes. */
    private float homeYaw;
    /** The night she belongs to ({@link MitofusNights}), or -1 when she was not put there by her place. */
    private int night = -1;
    private boolean seenNight;
    private int stateTicks;
    private int ticksAlone;
    /** Where the holder stood when their answer started to count. */
    private Vec3 anchor = Vec3.ZERO;

    /** Server only: the player with the other end of the sheet. */
    private @Nullable ServerPlayer partner;

    // Client only: ticks in the state shown now.
    private int shownTicks;
    private State shownState = State.WASHING;

    public Lavandeira(EntityType<? extends Lavandeira> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        if (!level.isClientSide) {
            RegionMobBalance.Lavandeira numbers = numbers();
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(numbers.health());
            getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(numbers.damage());
            setHealth(getMaxHealth());
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, RegionMobBalance.Lavandeira.DEFAULT.health())
                .add(Attributes.ATTACK_DAMAGE, RegionMobBalance.Lavandeira.DEFAULT.damage())
                .add(Attributes.MOVEMENT_SPEED, 0.25)
                .add(Attributes.FOLLOW_RANGE, 24.0);
    }

    private static RegionMobBalance.Lavandeira numbers() {
        return RegionMobBalance.current().lavandeira();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, State.WASHING.ordinal());
        builder.define(SIDE, 1);
        builder.define(HOLDER, Optional.empty());
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
    }

    /** Her body turns with her at once, so her lean is never shown from the wrong side. */
    @Override
    protected BodyRotationControl createBodyControl() {
        return new BodyRotationControl(this) {
            @Override
            public void clientTick() {
                yBodyRot = Mth.approachDegrees(yBodyRot, getYRot(), 30.0f);
                yHeadRot = Mth.rotateIfNecessary(yHeadRot, yBodyRot, 40.0f);
            }
        };
    }

    public State state() {
        int ordinal = entityData.get(STATE);
        return ordinal >= 0 && ordinal < State.values().length ? State.values()[ordinal] : State.WASHING;
    }

    private void setState(State state) {
        entityData.set(STATE, state.ordinal());
        stateTicks = 0;
        if (state != State.CHASING) {
            getNavigation().stop();
        }
    }

    /** 1 when she leans to her left, -1 to her right. */
    public int leanSide() {
        return entityData.get(SIDE);
    }

    /** For her model: the player with the other end of the sheet, if they are here. */
    public @Nullable Player holder() {
        return entityData.get(HOLDER).map(id -> level().getPlayerByUUID(id)).orElse(null);
    }

    /** Puts her at her washing place for one night. */
    public void bindTo(int night, float yaw) {
        this.night = night;
        seenNight = true;
        face(yaw);
        homeYaw = yaw;
    }

    @Override
    public void moveTo(double x, double y, double z, float yaw, float pitch) {
        super.moveTo(x, y, z, yaw, pitch);
        homeYaw = yaw;
    }

    // ---- The wringing

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || state() != State.WASHING || player.isSpectator() || !isAlive()) {
            return super.mobInteract(player, hand);
        }
        if (player instanceof ServerPlayer server) {
            offer(server);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    private void offer(ServerPlayer player) {
        holdWith(player);
        setState(State.OFFERING);
        meet(player);
        playSound(SoundEvents.WOOL_PLACE, 1.0f, 0.7f);
        player.displayClientMessage(Component.translatable("message.mitofus.lavandeira_offer"), true);
    }

    private void holdWith(@Nullable ServerPlayer player) {
        partner = player;
        entityData.set(HOLDER, Optional.ofNullable(player).map(Entity::getUUID));
    }

    private void lean(Player player) {
        int side = random.nextBoolean() ? 1 : -1;
        // The right answer is on the other side: never lean so that a wall stands in its way when the other side is free.
        if (blocked(player, -side) && !blocked(player, side)) {
            side = -side;
        }
        leanTo(side, player);
    }

    /** Starts the lean to {@code side} (tests choose it). */
    public void leanTo(int side, Player player) {
        entityData.set(SIDE, side);
        anchor = player.position();
        setState(State.LEANING);
        playSound(SoundEvents.LEASH_KNOT_PLACE, 1.0f, 0.6f);
    }

    private boolean blocked(Player player, int side) {
        return !level().noCollision(player, player.getBoundingBox().move(left().scale(side)));
    }

    /** Her left, flat. */
    private Vec3 left() {
        float yaw = getYRot() * Mth.DEG_TO_RAD;
        return new Vec3(Mth.cos(yaw), 0, Mth.sin(yaw));
    }

    private void tickWringing(RegionMobBalance.Lavandeira numbers) {
        ServerPlayer player = partner;
        if (player == null || !player.isAlive() || player.isRemoved() || player.isSpectator() || player.level() != level()
                || distanceToSqr(player) > numbers.holdDistance() * numbers.holdDistance()) {
            washAgain();
            return;
        }
        if (state() == State.OFFERING) {
            faceTo(player);
            if (stateTicks >= ticks(numbers.offerSeconds())) {
                lean(player);
            }
            return;
        }
        if (stateTicks < ticks(numbers.readSeconds()) || !canAnswer(player)) {
            anchor = player.position();
        } else {
            int answer = LavandeiraRules.answer(player.position().subtract(anchor), left(), numbers.stepBlocks());
            if (answer == -leanSide()) {
                nod();
                return;
            }
            if (answer == leanSide()) {
                provoke(player);
                return;
            }
        }
        if (stateTicks >= ticks(numbers.leanSeconds() + numbers.answerSeconds())) {
            washAgain();
        }
    }

    /** A player who is slowed, stunned, riding or just pushed by a hit does not choose where they step. */
    private static boolean canAnswer(Player player) {
        return !player.isPassenger() && player.hurtTime == 0 && !player.hasEffect(ModEffects.SLOWED) && !player.hasEffect(ModEffects.STUNNED)
                && !player.hasEffect(MobEffects.MOVEMENT_SLOWDOWN);
    }

    private void washAgain() {
        holdWith(null);
        face(homeYaw);
        setState(State.WASHING);
    }

    private void nod() {
        setState(State.NODDING);
        playSound(SoundEvents.VILLAGER_YES, 1.0f, 0.6f);
    }

    private void bless(RegionMobBalance.Lavandeira numbers) {
        ServerPlayer player = partner;
        if (player != null && player.isAlive() && !player.isRemoved()) {
            player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, ticks(numbers.blessingSeconds()), numbers.blessingLevel() - 1), this);
            player.displayClientMessage(Component.translatable("message.mitofus.lavandeira_blessing"), true);
            player.serverLevel().sendParticles(ParticleTypes.HEART, player.getX(), player.getY() + 1.6, player.getZ(), 4, 0.4, 0.3, 0.4, 0.0);
        }
        fade((ServerLevel) level());
    }

    /** She washes no more tonight: she screams and goes for {@code culprit}. */
    private void provoke(LivingEntity culprit) {
        holdWith(null);
        ticksAlone = 0;
        setTarget(culprit);
        if (!state().fighting()) {
            setState(State.CHASING);
            playSound(SoundEvents.FOX_SCREECH, 1.6f, 0.6f);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && !level().isClientSide && isAlive() && source.getEntity() instanceof Player player
                && (!state().fighting() || !(getTarget() instanceof Player))) {
            provoke(player);
        }
        return hurt;
    }

    // ---- The fight

    private void tickFight(RegionMobBalance.Lavandeira numbers) {
        RegionMobBalance.Whip whip = numbers.whip();
        if (hasEffect(ModEffects.STUNNED)) {
            setState(State.CHASING);
            return;
        }
        LivingEntity target = getTarget();
        switch (state()) {
            case WARNING -> {
                holdStill();
                if (stateTicks % 4 == 0) {
                    drip(whip);
                }
                if (stateTicks >= ticks(whip.warningSeconds())) {
                    crack(whip);
                    setState(State.RECOVERING);
                }
            }
            case RECOVERING -> {
                holdStill();
                if (stateTicks >= ticks(whip.recoverySeconds())) {
                    setState(State.CHASING);
                }
            }
            default -> {
                if (target == null || !target.isAlive() || !canAttack(target) || distanceToSqr(target) > Mth.square(getAttributeValue(Attributes.FOLLOW_RANGE))) {
                    setTarget(null);
                    getNavigation().stop();
                    if (++ticksAlone >= ticks(numbers.aloneSeconds())) {
                        fade((ServerLevel) level());
                    }
                    return;
                }
                ticksAlone = 0;
                getLookControl().setLookAt(target, 30.0f, 30.0f);
                double start = Math.max(1.0, whip.reach() - START_MARGIN);
                if (distanceToSqr(target) <= start * start && hasLineOfSight(target)) {
                    faceTo(target);
                    setState(State.WARNING);
                    playSound(SoundEvents.PLAYER_SPLASH, 0.8f, 1.4f);
                } else if (stateTicks % 5 == 0) {
                    getNavigation().moveTo(target, 1.0);
                }
            }
        }
    }

    private void holdStill() {
        setDeltaMovement(getDeltaMovement().multiply(0.5, 1.0, 0.5));
    }

    /** Drops along the line where the sheet will land. */
    private void drip(RegionMobBalance.Whip whip) {
        Vec3 ahead = Vec3.directionFromRotation(0, getYRot());
        for (double along = 0.8; along <= whip.reach(); along += 0.6) {
            Vec3 at = position().add(ahead.scale(along));
            ((ServerLevel) level()).sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.1, at.z, 3, 0.15, 0.0, 0.15, 0.0);
        }
    }

    /** The crack: everyone in front of her, and in sight, is hurt and slowed. */
    private void crack(RegionMobBalance.Whip whip) {
        playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.6f);
        playSound(SoundEvents.GENERIC_SPLASH, 0.7f, 1.3f);
        Vec3 ahead = Vec3.directionFromRotation(0, getYRot());
        for (LivingEntity victim : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(whip.reach()))) {
            if (victim != this && canAttack(victim) && !(victim instanceof Enemy)
                    && LavandeiraRules.inFront(victim.position().subtract(position()), ahead, whip.reach() + victim.getBbWidth() / 2, whip.halfAngle())
                    && hasLineOfSight(victim) && doHurtTarget(victim) && whip.slowSeconds() > 0) {
                victim.addEffect(new MobEffectInstance(ModEffects.SLOWED, ticks(whip.slowSeconds()), 0), this);
            }
        }
        Vec3 tip = position().add(ahead.scale(whip.reach() * 0.8));
        ((ServerLevel) level()).sendParticles(ParticleTypes.SPLASH, tip.x, tip.y + 0.3, tip.z, 25, 0.5, 0.2, 0.5, 0.1);
    }

    // ---- Every tick

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        stateTicks++;
        if (tickCount % 20 == 0) {
            for (Player player : level().players()) {
                if (player instanceof ServerPlayer server && !player.isSpectator() && distanceToSqr(player) <= MEET_RANGE * MEET_RANGE) {
                    meet(server);
                }
            }
        }
        RegionMobBalance.Lavandeira numbers = numbers();
        State state = state();
        if (state.fighting()) {
            tickFight(numbers);
        } else if (state.wringing()) {
            tickWringing(numbers);
        } else if (state == State.NODDING) {
            if (partner != null && partner.level() == level()) {
                faceTo(partner);
            }
            if (stateTicks >= ticks(numbers.nodSeconds())) {
                bless(numbers);
            }
        } else {
            face(homeYaw);
            if (stateTicks % SPLASH_TICKS == SPLASH_TICKS / 2) {
                playSound(SoundEvents.PLAYER_SPLASH, 0.3f, 1.2f + random.nextFloat() * 0.3f);
                Vec3 at = position().add(Vec3.directionFromRotation(0, getYRot()).scale(1.6));
                ((ServerLevel) level()).sendParticles(ParticleTypes.SPLASH, at.x, at.y + 0.1, at.z, 6, 0.2, 0.0, 0.2, 0.0);
            }
        }
        if (isAlive() && level() instanceof ServerLevel server) {
            boolean here = MitofusWorld.is(server);
            fadeAtDawn(BossRising.isNight(server.getDayTime()), here ? MitofusNights.of(server).count() : night);
        }
    }

    /** She fades when the night she saw is over, also when she was not loaded at dawn. A nod already given is still blessed. */
    public void fadeAtDawn(boolean isNight, int nightNow) {
        seenNight |= isNight;
        if (state() != State.NODDING && seenNight && (!isNight || night >= 0 && night != nightNow)) {
            fade((ServerLevel) level());
        }
    }

    private static void meet(ServerPlayer player) {
        if (GoalTracker.milestones(player, MET) == 0) {
            GoalTracker.milestone(player, MET);
        }
    }

    /** She goes, leaving nothing behind. */
    private void fade(ServerLevel level) {
        holdWith(null);
        level.sendParticles(ParticleTypes.CLOUD, getX(), getY() + 0.9, getZ(), 20, 0.3, 0.6, 0.3, 0.01);
        level.playSound(null, blockPosition(), SoundEvents.SOUL_ESCAPE.value(), getSoundSource(), 1.0f, 0.8f);
        discard();
    }

    private void face(float yaw) {
        setYRot(yaw);
        setYHeadRot(yaw);
    }

    private void faceTo(Entity other) {
        face((float) (Mth.atan2(other.getZ() - getZ(), other.getX() - getX()) * Mth.RAD_TO_DEG) - 90.0f);
    }

    static int ticks(double seconds) {
        return (int) Math.round(seconds * 20);
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            State state = state();
            shownTicks = state == shownState ? shownTicks + 1 : 0;
            shownState = state;
        }
    }

    /** For her model: seconds in the state it shows. */
    public float shownSeconds(float partialTick) {
        return (shownTicks + partialTick) / 20.0f;
    }

    // ---- What ordinary mobs do and she does not

    @Override
    public boolean isPushable() {
        return state().fighting() && super.isPushable();
    }

    @Override
    protected boolean canRide(Entity vehicle) {
        return false;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return SoundEvents.WITCH_HURT;
    }

    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return SoundEvents.WITCH_DEATH;
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * 0.8f;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat(HOME_YAW, homeYaw);
        tag.putInt(NIGHT, night);
        tag.putBoolean(SEEN_NIGHT, seenNight);
        tag.putBoolean(ANGRY, state().fighting());
    }

    /** A wringing cut by a restart is over: she washes. A fight goes on, and with nobody left she fades. */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        homeYaw = tag.contains(HOME_YAW) ? tag.getFloat(HOME_YAW) : getYRot();
        night = tag.contains(NIGHT) ? tag.getInt(NIGHT) : -1;
        seenNight = tag.getBoolean(SEEN_NIGHT);
        setState(tag.getBoolean(ANGRY) ? State.CHASING : State.WASHING);
    }
}
