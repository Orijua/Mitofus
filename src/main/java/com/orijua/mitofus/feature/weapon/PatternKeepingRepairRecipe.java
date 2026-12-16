package com.orijua.mitofus.feature.weapon;

import com.orijua.mitofus.core.registry.ModRecipes;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RepairItemRecipe;
import net.minecraft.world.level.block.entity.BannerPatternLayers;

/**
 * Vanilla's repair recipe (two damaged items of the same kind combine into one), saved over {@code minecraft:repair_item},
 * that also keeps the banner pattern layers and base colour of a patterned shield: vanilla rebuilds the item from scratch
 * and drops them. When both items are patterned, the first one in the grid wins.
 */
public class PatternKeepingRepairRecipe extends RepairItemRecipe {
    public PatternKeepingRepairRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack result = super.assemble(input, registries);
        if (result.isEmpty()) {
            return result;
        }
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (!stack.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY).layers().isEmpty()) {
                result.set(DataComponents.BANNER_PATTERNS, stack.get(DataComponents.BANNER_PATTERNS));
                result.set(DataComponents.BASE_COLOR, stack.get(DataComponents.BASE_COLOR));
                break;
            }
        }
        return result;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.PATTERN_KEEPING_REPAIR.get();
    }
}
