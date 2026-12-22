package com.orijua.mitofus.feature.farming;

import com.orijua.mitofus.core.config.FarmingBalance;
import com.orijua.mitofus.feature.equipment.ItemRating;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Locale;

/**
 * A potato above Common, raw or baked. Each grade is an item of its own: that is what keeps grades apart in every stack, slot, hopper and
 * furnace, and lets the game's own cooking recipes keep the grade. Common ones are the game's potatoes. It uses the names of the ratings
 * but is not equipment, and it cannot be planted.
 */
public final class GradedPotatoItem extends Item {
    private final ItemRating grade;
    private final boolean baked;

    public GradedPotatoItem(ItemRating grade, boolean baked) {
        super(new Properties().food(ordinaryFood(baked)));
        this.grade = grade;
        this.baked = baked;
    }

    public ItemRating grade() {
        return grade;
    }

    public boolean baked() {
        return baked;
    }

    /** The game's own potato that this one is a better version of. */
    public Item ordinary() {
        return ordinary(baked);
    }

    private static Item ordinary(boolean baked) {
        return baked ? Items.BAKED_POTATO : Items.POTATO;
    }

    private static FoodProperties ordinaryFood(boolean baked) {
        return java.util.Objects.requireNonNull(ordinary(baked).components().get(DataComponents.FOOD), "potatoes are food");
    }

    /** As the ordinary one, with more saturation when baked. Read when it is eaten, so a reload changes the ones that already exist. */
    @Override
    public @Nullable FoodProperties getFoodProperties(ItemStack stack, @Nullable LivingEntity entity) {
        FoodProperties food = stack.get(DataComponents.FOOD);
        if (food == null || !baked) {
            return food;
        }
        return new FoodProperties(food.nutrition(), (float) (food.saturation() * (1 + extraSaturation())), food.canAlwaysEat(), food.eatSeconds(),
                food.usingConvertsTo(), food.effects());
    }

    private double extraSaturation() {
        return FarmingBalance.current().potato().bakedExtraSaturation().of(grade);
    }

    @Override
    public Component getName(ItemStack stack) {
        return Component.translatable("item.mitofus.graded_potato.of", ordinary().getDescription(), grade.displayName());
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        if (baked) {
            lines.add(line("saturation", percent(extraSaturation())));
        } else {
            lines.add(line("cook", percent(extraSaturation())));
            lines.add(line("plant"));
        }
        lines.add(line("convert"));
    }

    private static Component line(String key, Object... args) {
        return Component.translatable("tooltip.mitofus.graded_potato." + key, args).withStyle(ChatFormatting.GRAY);
    }

    /** 0.1 as "10", 0.125 as "12.5". */
    private static String percent(double share) {
        double points = Math.round(share * 1000) / 10.0;
        return points == Math.rint(points) ? String.valueOf((long) points) : String.format(Locale.ROOT, "%.1f", points);
    }
}
