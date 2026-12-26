package com.orijua.mitofus.feature.bag;

import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.core.registry.ModRecipes;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** A materials bag and a dye of another color: the same item, name included, in that color. Only the item changes, never any contents. */
public final class BagDyeingRecipe extends CustomRecipe {
    public BagDyeingRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !dyed(input).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        return dyed(input);
    }

    private static ItemStack dyed(CraftingInput input) {
        ItemStack bag = ItemStack.EMPTY;
        DyeColor color = null;
        for (ItemStack stack : input.items()) {
            if (stack.isEmpty()) {
                continue;
            }
            if (bag.isEmpty() && stack.is(ModItems.MATERIALS_BAG.get())) {
                bag = stack;
            } else if (color == null && DyeColor.getColor(stack) != null) {
                color = DyeColor.getColor(stack);
            } else {
                return ItemStack.EMPTY;
            }
        }
        if (bag.isEmpty() || color == null || color == MaterialsBagItem.color(bag)) {
            return ItemStack.EMPTY;
        }
        ItemStack result = bag.copyWithCount(1);
        result.set(DataComponents.BASE_COLOR, color);
        return result;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.BAG_DYEING_SERIALIZER.get();
    }
}
