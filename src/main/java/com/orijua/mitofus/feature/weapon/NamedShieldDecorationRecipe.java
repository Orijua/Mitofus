package com.orijua.mitofus.feature.weapon;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModRecipes;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BannerPatternLayers;

/**
 * Vanilla's banner-on-shield crafting for the named shields in {@link #DECORATABLE}: a plain shield of that tag plus a
 * patterned banner gives the shield the banner's pattern layers. Unlike vanilla it keeps the shield's own colours: no
 * base colour is copied (that would also rename the shield), so the renderer draws only the layers over the shield art.
 */
public class NamedShieldDecorationRecipe extends CustomRecipe {
    /** The named shields that take banner patterns. */
    public static final TagKey<Item> DECORATABLE = TagKey.create(Registries.ITEM, Mitofus.id("decoratable_shields"));

    public NamedShieldDecorationRecipe(CraftingBookCategory category) {
        super(category);
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return find(input) != null;
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack[] found = find(input);
        if (found == null) {
            return ItemStack.EMPTY;
        }
        ItemStack shield = found[0].copyWithCount(1);
        shield.set(DataComponents.BANNER_PATTERNS, found[1].get(DataComponents.BANNER_PATTERNS));
        return shield;
    }

    /** {shield, banner} when the grid holds exactly one plain decoratable shield and one banner with patterns. */
    private static ItemStack[] find(CraftingInput input) {
        ItemStack shield = ItemStack.EMPTY;
        ItemStack banner = ItemStack.EMPTY;
        for (int i = 0; i < input.size(); i++) {
            ItemStack stack = input.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            if (stack.getItem() instanceof BannerItem && banner.isEmpty()) {
                banner = stack;
            } else if (stack.is(DECORATABLE) && shield.isEmpty() && layers(stack).layers().isEmpty()) {
                shield = stack;
            } else {
                return null;
            }
        }
        if (shield.isEmpty() || banner.isEmpty() || layers(banner).layers().isEmpty()) {
            return null;
        }
        return new ItemStack[] {shield, banner};
    }

    private static BannerPatternLayers layers(ItemStack stack) {
        return stack.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY);
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.NAMED_SHIELD_DECORATION.get();
    }
}
