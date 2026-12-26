package com.orijua.mitofus.feature.equipment;

import com.orijua.mitofus.core.config.BowRarityBalance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Optional;

/** What its rating gives the ordinary bow (numbers in {@link BowRarityBalance}). The named bows and the crossbows are not included. */
public final class BowRarity {
    private BowRarity() {
    }

    public static boolean appliesTo(ItemStack stack) {
        return stack.is(Items.BOW);
    }

    /** Damage points the arrows of {@code stack} add to each hit: 0 for any other item, an unrated bow or an unappraised one. */
    public static double arrowDamage(ItemStack stack) {
        ItemRating rating = AppraisalService.activeRating(stack);
        return rating == null || !appliesTo(stack) ? 0 : BowRarityBalance.current().arrowDamage().get(rating);
    }

    /**
     * The ordinary bow that shot the arrow of this hit, as it was when it was shot, whatever the archer holds now. Empty for any
     * other hit, such as an arrow from another weapon or from a skill.
     */
    public static Optional<ItemStack> shooting(DamageSource source) {
        return source.getDirectEntity() instanceof AbstractArrow arrow
                ? Optional.ofNullable(arrow.getWeaponItem()).filter(BowRarity::appliesTo) : Optional.empty();
    }
}
