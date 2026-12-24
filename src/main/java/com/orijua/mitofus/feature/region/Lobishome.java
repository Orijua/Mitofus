package com.orijua.mitofus.feature.region;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.RegionMobBalance;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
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
import org.jetbrains.annotations.Nullable;

/**
 * Lobishome (#403): the man-wolf of the folklore of León, a region mob of the northern plateau. A wolf 1.3 times the size
 * that hunts players, cannot be tamed or bred, and under a bright moon gains speed and damage
 * ({@link RegionMobBalance#lobishomeMoonBonus()}). As an {@link Enemy} it gets a level and an element like any hostile mob.
 */
public class Lobishome extends Wolf implements Enemy {
    private static final ResourceLocation MOON = Mitofus.id("lobishome_moon");

    // Client only: how far it is into its leap and its hunting stance, from 0 to 1, now and one tick ago.
    private float leap;
    private float oldLeap;
    private float hunt;
    private float oldHunt;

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
            oldLeap = leap;
            oldHunt = hunt;
            leap = Mth.clamp(leap + (onGround() || isInWater() || isNoAi() ? -0.34f : 0.34f), 0.0f, 1.0f);
            hunt = Mth.clamp(hunt + (isAggressive() ? 0.2f : -0.2f), 0.0f, 1.0f);
        }
    }

    /** For its model: 0 on the ground, 1 in the middle of a leap. */
    public float leapAmount(float partialTick) {
        return Mth.lerp(partialTick, oldLeap, leap);
    }

    /** For its model: 0 calm, 1 after a prey. */
    public float huntAmount(float partialTick) {
        return Mth.lerp(partialTick, oldHunt, hunt);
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
