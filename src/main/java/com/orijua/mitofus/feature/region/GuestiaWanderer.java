package com.orijua.mitofus.feature.region;

import com.orijua.mitofus.core.config.RegionMobBalance;
import com.orijua.mitofus.core.registry.ModEffects;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import org.jetbrains.annotations.Nullable;

/**
 * Ánima de la Güestia (#403): a dead pilgrim of the procession of the dead of León, a region mob of the northern plateau.
 * A zombie that carries a candle, never as a baby or a jockey and never calling others; it does not burn by day but fades
 * at dawn, leaving nothing. Its hit slows ({@link RegionMobBalance#guestiaSlowSeconds()}).
 */
public class GuestiaWanderer extends Zombie {
    // Client only: how far it is into its hunting stance, from 0 to 1, now and one tick ago.
    private float hunt;
    private float oldHunt;

    public GuestiaWanderer(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Zombie.createAttributes().add(Attributes.SPAWN_REINFORCEMENTS_CHANCE, 0.0);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType spawnType,
                                        @Nullable SpawnGroupData groupData) {
        // Always a grown pilgrim, never a jockey.
        return super.finalizeSpawn(level, difficulty, spawnType, new ZombieGroupData(false, false));
    }

    @Override
    protected void populateDefaultEquipmentSlots(RandomSource random, DifficultyInstance difficulty) {
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CANDLE));
        setDropChance(EquipmentSlot.MAINHAND, 0.0f);
    }

    @Override
    protected void randomizeReinforcementsChance() {
        // It walks with its procession; it calls no one.
    }

    @Override
    protected boolean isSunSensitive() {
        return false;
    }

    @Override
    protected boolean convertsInWater() {
        return false;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            oldHunt = hunt;
            hunt = Mth.clamp(hunt + (isAggressive() ? 0.12f : -0.12f), 0.0f, 1.0f);
        }
    }

    /** For its model: 0 calm, 1 after a prey. */
    public float huntAmount(float partialTick) {
        return Mth.lerp(partialTick, oldHunt, hunt);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (level() instanceof ServerLevel server && isAlive() && isSunBurnTick()) {
            fade(server);
        }
    }

    /** Dawn: it fades into the light, leaving no drops. */
    public void fade(ServerLevel level) {
        level.sendParticles(ParticleTypes.SOUL, getX(), getY() + 1.0, getZ(), 12, 0.3, 0.6, 0.3, 0.02);
        discard();
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        boolean hit = super.doHurtTarget(target);
        int seconds = RegionMobBalance.current().guestiaSlowSeconds();
        if (hit && seconds > 0 && target instanceof LivingEntity living) {
            living.addEffect(new MobEffectInstance(ModEffects.SLOWED, seconds * 20, 0), this);
        }
        return hit;
    }
}
