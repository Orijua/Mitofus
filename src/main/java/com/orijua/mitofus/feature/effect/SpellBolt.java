package com.orijua.mitofus.feature.effect;

import com.orijua.mitofus.core.registry.ModEntities;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Fireball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A spell's bolt that is not fire (Water from the Alchemist's Staff): it flies and hits as hard as the vanilla small fireball,
 * but it does not burn, sets no creature or block on fire, and its damage is not fire damage, so fire-proof creatures take it.
 */
public class SpellBolt extends Fireball {
    /** The damage of the vanilla small fireball. */
    private static final float DAMAGE = 5.0f;

    public SpellBolt(EntityType<? extends SpellBolt> type, Level level) {
        super(type, level);
    }

    public SpellBolt(Level level, LivingEntity owner, Vec3 movement) {
        super(ModEntities.SPELL_BOLT.get(), owner, movement, level);
        setItem(new ItemStack(Items.HEART_OF_THE_SEA)); // its look: a blue ball
    }

    @Override
    protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (level() instanceof ServerLevel level) {
            DamageSource source = damageSources().thrown(this, getOwner());
            if (result.getEntity().hurt(source, DAMAGE)) {
                EnchantmentHelper.doPostAttackEffects(level, result.getEntity(), source);
            }
        }
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!level().isClientSide) {
            discard();
        }
    }

    @Override
    protected boolean shouldBurn() {
        return false;
    }

    @Nullable
    @Override
    protected ParticleOptions getTrailParticle() {
        return null; // its launch cue draws the trail
    }
}
