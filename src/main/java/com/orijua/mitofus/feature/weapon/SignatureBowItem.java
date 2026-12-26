package com.orijua.mitofus.feature.weapon;

import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.feature.equipment.SignatureDefinition;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.Optional;

/**
 * A bow tuned by the {@code bow} block of its signature JSON: a faster draw, every Nth arrow carrying an effect (Green
 * Wicker Bow) and fully drawn arrows that steer toward the creature aimed at (Falconer's Bow, see {@link HomingArrows}).
 */
public class SignatureBowItem extends BowItem {
    public SignatureBowItem(Properties properties) {
        super(properties);
    }

    public static Optional<SignatureDefinition.Bow> bowOf(ItemStack stack) {
        return SignatureDefinition.of(stack.getItem()).flatMap(SignatureDefinition::bow);
    }

    public static float drawSpeed(ItemStack stack) {
        return bowOf(stack).map(SignatureDefinition.Bow::drawSpeed).orElse(1f);
    }

    /** Vanilla reads the draw from the ticks held; this bow counts them faster (or slower) by its draw speed. */
    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        int held = getUseDuration(stack, entity) - timeLeft;
        int counted = Math.round(held * drawSpeed(stack));
        super.releaseUsing(stack, level, entity, getUseDuration(stack, entity) - counted);
    }

    @Override
    public AbstractArrow customArrow(AbstractArrow arrow, ItemStack projectileStack, ItemStack weaponStack) {
        AbstractArrow shot = super.customArrow(arrow, projectileStack, weaponStack);
        ArrowLooks.mark(shot, weaponStack, projectileStack);
        bowOf(weaponStack).ifPresent(bow -> {
            if (bow.markEvery() > 0 && bow.markEffect().isPresent()) {
                int count = (weaponStack.getOrDefault(ModDataComponents.SHOT_COUNT, 0) + 1) % bow.markEvery();
                weaponStack.set(ModDataComponents.SHOT_COUNT, count);
                if (count == 0 && shot instanceof Arrow tipped) {
                    tipped.addEffect(new MobEffectInstance(bow.markEffect().get(), bow.markDuration()));
                }
            }
            if (bow.homingTurn() > 0 && shot.isCritArrow() && shot.getOwner() instanceof LivingEntity archer) {
                HomingArrows.aim(shot, archer, bow.homingRange(), bow.homingTurn());
            }
        });
        return shot;
    }
}
