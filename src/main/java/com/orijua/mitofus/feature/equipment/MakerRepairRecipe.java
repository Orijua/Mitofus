package com.orijua.mitofus.feature.equipment;

import com.orijua.mitofus.core.registry.ModRecipes;
import net.minecraft.core.HolderLookup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RepairItemRecipe;

/** The vanilla crafting-grid repair, which it replaces ({@code minecraft:repair_item}), keeping the maker of a signed piece. */
public class MakerRepairRecipe extends RepairItemRecipe {
    public MakerRepairRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack result = super.assemble(input, registries);
        Makers.keepMaker(input.items(), result);
        return result;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.MAKER_REPAIR_SERIALIZER.get();
    }
}
