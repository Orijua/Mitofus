package com.orijua.mitofus.feature.region;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.RegionMobBalance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * Lobishome (#403): the man-wolf of the folklore of León, a region mob of the northern plateau. A wolf 1.3 times the size
 * that hunts players, cannot be tamed or bred, and under a bright moon gains speed and damage
 * ({@link RegionMobBalance#lobishomeMoonBonus()}). As an {@link Enemy} it gets a level and an element like any hostile mob.
 */
public class Lobishome extends Wolf implements Enemy {
    private static final ResourceLocation MOON = Mitofus.id("lobishome_moon");

    /** Entity events for the gestures that have a sound, so that both start together. */
    private static final byte ROAR_EVENT = 90;
    private static final byte HOWL_EVENT = 91;
    /** It does not roar again at a prey it loses and finds within this time. */
    private static final int ROAR_COOLDOWN = 100;
    /** A calm Lobishome howls in one of this many of its night calls. */
    private static final int HOWL_CHANCE = 3;

    /** Client only. */
    private final LobishomeMotion motion = new LobishomeMotion();
    // Server only: what its voice last answered to.
    private boolean hadPrey;
    private boolean leaping;
    private int lastRoar = -ROAR_COOLDOWN;

    public Lobishome(EntityType<? extends Wolf> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Wolf.createAttributes()
                .add(Attributes.MAX_HEALTH, 24.0)
                .add(Attributes.ATTACK_DAMAGE, 5.0)
                .add(Attributes.SCALE, 1.3);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            boolean hunting = isAggressive();
            motion.tick(onGround() || isInWater() || isNoAi(), (float) (getY() - yo), hunting, hunting && hasPreyInReach());
        } else if (isAlive()) {
            roarAtNewPrey();
            shoutOnLeap();
        }
    }

    private boolean hasPreyInReach() {
        return !level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.9), other -> other != this && !(other instanceof Lobishome))
                .isEmpty();
    }

    private void roarAtNewPrey() {
        boolean hasPrey = getTarget() != null;
        if (hasPrey && !hadPrey && tickCount - lastRoar >= ROAR_COOLDOWN) {
            lastRoar = tickCount;
            level().broadcastEntityEvent(this, ROAR_EVENT);
            shout(SoundEvents.RAVAGER_ROAR, 0.55f, 1.3f);
            shout(SoundEvents.WOLF_GROWL, 1.0f, 0.55f);
        }
        hadPrey = hasPrey;
    }

    private void shoutOnLeap() {
        boolean rising = getTarget() != null && hurtTime == 0 && !onGround() && getDeltaMovement().y > 0.2;
        if (rising && !leaping) {
            shout(SoundEvents.POLAR_BEAR_WARNING, 0.7f, 1.15f);
            shout(SoundEvents.HORSE_JUMP, 0.4f, 0.7f);
        }
        leaping = rising;
    }

    /** One of the vanilla sounds that make up its voice, always a little different. */
    private void shout(SoundEvent sound, float volume, float pitch) {
        playSound(sound, volume, pitch + (random.nextFloat() - 0.5f) * 0.08f);
    }

    /** What its body is doing, for its model and its particles. Client only. */
    public LobishomeMotion motion() {
        return motion;
    }

    @Override
    public void handleEntityEvent(byte id) {
        switch (id) {
            case ROAR_EVENT -> motion.roar();
            case HOWL_EVENT -> motion.howl();
            default -> super.handleEntityEvent(id);
        }
    }

    /** A wolf never advances its attack animation, so the blow is animated from here. */
    @Override
    public void swing(InteractionHand hand) {
        super.swing(hand);
        if (level().isClientSide) {
            motion.claw();
        } else {
            shout(SoundEvents.PLAYER_ATTACK_SWEEP, 0.6f, 0.7f);
            shout(SoundEvents.RAVAGER_ATTACK, 0.5f, 1.45f);
        }
    }

    @Override
    public void playAmbientSound() {
        if (!level().isClientSide && getTarget() == null && level().isNight() && random.nextInt(HOWL_CHANCE) == 0) {
            level().broadcastEntityEvent(this, HOWL_EVENT);
            makeSound(SoundEvents.WOLF_HOWL);
        } else {
            super.playAmbientSound();
        }
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return getTarget() != null ? SoundEvents.WOLF_GROWL : SoundEvents.WOLF_WHINE;
    }

    /** A bigger throat than a wolf's. */
    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * 0.66f;
    }

    @Override
    protected float getSoundVolume() {
        return 1.0f;
    }

    @Override
    protected void playStepSound(BlockPos pos, BlockState block) {
        playSound(SoundEvents.POLAR_BEAR_STEP, 0.35f, 0.9f + random.nextFloat() * 0.15f);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level() instanceof ServerLevel server && tickCount % 20 == 0) {
            RegionMobBalance balance = RegionMobBalance.current();
            double bonus = balance.moonBonusActive(server.isNight(), server.getMoonBrightness()) ? balance.lobishomeMoonBonus() : 0.0;
            setMoonBonus(Attributes.MOVEMENT_SPEED, bonus);
            setMoonBonus(Attributes.ATTACK_DAMAGE, bonus);
        }
    }

    /** Whether the moon bonus is on now. */
    public boolean hasMoonBonus() {
        AttributeInstance speed = getAttribute(Attributes.MOVEMENT_SPEED);
        return speed != null && speed.hasModifier(MOON);
    }

    private void setMoonBonus(Holder<Attribute> attribute, double bonus) {
        AttributeInstance instance = getAttribute(attribute);
        if (instance == null) {
            return;
        }
        instance.removeModifier(MOON);
        if (bonus > 0) {
            instance.addTransientModifier(new AttributeModifier(MOON, bonus, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        }
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        return InteractionResult.PASS; // no taming, no feeding
    }

    @Override
    public boolean isFood(ItemStack stack) {
        return false;
    }

    @Override
    public boolean canMate(Animal other) {
        return false;
    }

    @Override
    @Nullable
    public Wolf getBreedOffspring(ServerLevel level, AgeableMob other) {
        return null;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return true;
    }

    @Override
    protected boolean shouldDespawnInPeaceful() {
        return true;
    }
}
