package com.orijua.mitofus.feature.equipment;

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
 * The vanilla crafting-grid repair, which it replaces ({@code minecraft:repair_item}), keeping the maker of a signed piece and
 * the banner patterns and base colour of a shield: vanilla rebuilds the item from scratch and drops them. When both shields
 * are patterned, the first one in the grid wins.
 */
public class MakerRepairRecipe extends RepairItemRecipe {
    public MakerRepairRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack result = super.assemble(input, registries);
        Makers.keepMaker(input.items(), result);
        if (!result.isEmpty()) {
            keepPatterns(input, result);
        }
        return result;
    }

    private static void keepPatterns(CraftingInput input, ItemStack result) {
        for (ItemStack stack : input.items()) {
            if (!stack.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY).layers().isEmpty()) {
                result.set(DataComponents.BANNER_PATTERNS, stack.get(DataComponents.BANNER_PATTERNS));
                result.set(DataComponents.BASE_COLOR, stack.get(DataComponents.BASE_COLOR));
                return;
            }
        }
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.MAKER_REPAIR_SERIALIZER.get();
    }
}
