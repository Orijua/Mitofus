package com.orijua.mitofus.core.registry;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.smelting.MeltingRecipe;
import com.orijua.mitofus.feature.smithing.ForgingRecipe;
import com.orijua.mitofus.feature.weapon.NamedShieldDecorationRecipe;
import com.orijua.mitofus.feature.weapon.PatternKeepingRepairRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** A recipe needs two registrations: its type (to look recipes up) and its serializer (to read the JSON). */
public final class ModRecipes {
    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES =
            DeferredRegister.create(Registries.RECIPE_TYPE, Mitofus.MODID);
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, Mitofus.MODID);

    public static final DeferredHolder<RecipeType<?>, RecipeType<ForgingRecipe>> FORGING =
            RECIPE_TYPES.register("forging", () -> RecipeType.simple(Mitofus.id("forging")));

    public static final DeferredHolder<RecipeType<?>, RecipeType<MeltingRecipe>> MELTING =
            RECIPE_TYPES.register("melting", () -> RecipeType.simple(Mitofus.id("melting")));

    public static final DeferredHolder<RecipeSerializer<?>, ForgingRecipe.Serializer> FORGING_SERIALIZER =
            RECIPE_SERIALIZERS.register("forging", ForgingRecipe.Serializer::new);

    public static final DeferredHolder<RecipeSerializer<?>, MeltingRecipe.Serializer> MELTING_SERIALIZER =
            RECIPE_SERIALIZERS.register("melting", MeltingRecipe.Serializer::new);

    /** Banner patterns on the named shields; a crafting recipe, so it needs only the serializer. */
    public static final DeferredHolder<RecipeSerializer<?>, SimpleCraftingRecipeSerializer<NamedShieldDecorationRecipe>> NAMED_SHIELD_DECORATION =
            RECIPE_SERIALIZERS.register("named_shield_decoration", () -> new SimpleCraftingRecipeSerializer<>(NamedShieldDecorationRecipe::new));

    /** Vanilla's item repair, saved over minecraft:repair_item, that keeps a shield's banner patterns. */
    public static final DeferredHolder<RecipeSerializer<?>, SimpleCraftingRecipeSerializer<PatternKeepingRepairRecipe>> PATTERN_KEEPING_REPAIR =
            RECIPE_SERIALIZERS.register("pattern_keeping_repair", () -> new SimpleCraftingRecipeSerializer<>(PatternKeepingRepairRecipe::new));

    private ModRecipes() {
    }
}
