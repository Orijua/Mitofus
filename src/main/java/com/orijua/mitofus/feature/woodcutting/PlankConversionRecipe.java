package com.orijua.mitofus.feature.woodcutting;

import com.orijua.mitofus.core.registry.ModRecipes;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** Graded planks alone in the grid: one of them becomes one ordinary plank of its wood. There is no way back. */
public final class PlankConversionRecipe extends CustomRecipe {
    public PlankConversionRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !result(input).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return result(input);
    }

    private static ItemStack result(CraftingInput input) {
        if (input.ingredientCount() != 1) {
            return ItemStack.EMPTY;
        }
        return input.items().stream().filter(stack -> !stack.isEmpty()).findFirst()
                .flatMap(GradedPlanks::of).flatMap(GradedPlanks::ordinary).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 1;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.PLANK_CONVERSION.get();
    }
}
