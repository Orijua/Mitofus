package com.orijua.mitofus.feature.weapon;

import com.orijua.mitofus.feature.equipment.SignatureDefinition;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * A crossbow whose signature JSON sets how many enemies a bolt passes through ({@code piercing}, added to any Piercing
 * enchantment) and how much longer it takes to load ({@code extra_charge_ticks}), e.g. the Watchtower Crossbow.
 */
public class SignatureCrossbowItem extends CrossbowItem {
    public SignatureCrossbowItem(Properties properties) {
        super(properties);
    }

    /** Ticks to load this crossbow: the vanilla time (with Quick Charge) plus the signature's extra ticks, at least one. */
    public static int chargeDuration(ItemStack stack, LivingEntity shooter) {
        int extra = SignatureDefinition.of(stack.getItem()).map(SignatureDefinition::extraChargeTicks).orElse(0);
        return Math.max(1, CrossbowItem.getChargeDuration(stack, shooter) + extra);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return chargeDuration(stack, entity) + 3;
    }

    /**
     * Vanilla loads when the held time reaches its own charge time. This crossbow loads only at its own time: before
     * that the release does nothing; after it, vanilla is told the bow was held at least its full vanilla time.
     */
    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        int held = getUseDuration(stack, entity) - timeLeft;
        if (held < chargeDuration(stack, entity)) {
            return;
        }
        int vanillaHeld = Math.max(held, CrossbowItem.getChargeDuration(stack, entity));
        super.releaseUsing(stack, level, entity, getUseDuration(stack, entity) - vanillaHeld);
    }

    @Override
    protected Projectile createProjectile(Level level, LivingEntity shooter, ItemStack weapon, ItemStack ammo, boolean isCrit) {
        Projectile projectile = super.createProjectile(level, shooter, weapon, ammo, isCrit);
        if (projectile instanceof AbstractArrow arrow) {
            ArrowLooks.mark(arrow, weapon, ammo);
            int piercing = SignatureDefinition.of(weapon.getItem()).map(SignatureDefinition::piercing).orElse(0);
            if (piercing > 0) {
                arrow.setPierceLevel((byte) Math.min(Byte.MAX_VALUE, arrow.getPierceLevel() + piercing));
            }
        }
        return projectile;
    }
}
