package com.orijua.mitofus.feature.weapon;

import com.orijua.mitofus.Mitofus;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.level.Level;

/**
 * The Wall Pavise: a tall shield planted on the ground. While raised its holder cannot walk (a -100% speed modifier on
 * both sides, so the client does not predict movement); its all-sides block is an option in its signature JSON.
 */
public class PaviseItem extends ShieldItem {
    static final ResourceLocation ROOTED = Mitofus.id("pavise_rooted");

    public PaviseItem(Properties properties) {
        super(properties);
    }

    @Override
    public void onUseTick(Level level, LivingEntity holder, ItemStack stack, int remaining) {
        super.onUseTick(level, holder, stack, remaining);
        AttributeInstance speed = holder.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null && !speed.hasModifier(ROOTED)) {
            speed.addTransientModifier(new AttributeModifier(ROOTED, -1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    @Override
    public void onStopUsing(ItemStack stack, LivingEntity holder, int count) {
        unroot(holder);
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity holder, int timeLeft) {
        super.releaseUsing(stack, level, holder, timeLeft);
        unroot(holder);
    }

    public static void unroot(LivingEntity holder) {
        AttributeInstance speed = holder.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed != null) {
            speed.removeModifier(ROOTED);
        }
    }
}
