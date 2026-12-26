package com.orijua.mitofus.feature.fishing;

import com.orijua.mitofus.core.config.FishingBalance;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.function.Function;

/** Food whose values are read from {@link FishingBalance} when it is eaten, so a reload changes them; the rest is ordinary food. */
public final class TroutItem extends Item {
    private final Function<FishingBalance, FishingBalance.Food> food;

    public TroutItem(Function<FishingBalance, FishingBalance.Food> food) {
        super(new Properties().food(food.apply(FishingBalance.DEFAULT).properties()));
        this.food = food;
    }

    @Override
    public @Nullable FoodProperties getFoodProperties(ItemStack stack, @Nullable LivingEntity entity) {
        return stack.has(DataComponents.FOOD) ? food.apply(FishingBalance.current()).properties() : null;
    }
}
