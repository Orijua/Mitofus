package com.orijua.mitofus.datagen;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.MaterialRank;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.bag.MaterialsBagItem;
import com.orijua.mitofus.feature.equipment.EquipRequirements;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.equipment.option.FixedOption;
import com.orijua.mitofus.feature.progression.StatType;
import com.orijua.mitofus.feature.smelting.MeltingRecipe;
import com.orijua.mitofus.feature.smelting.SmelterRules;
import com.orijua.mitofus.feature.smithing.ForgingExtras;
import com.orijua.mitofus.feature.smithing.ForgingRecipe;
import com.orijua.mitofus.feature.weapon.NamedShieldDecorationRecipe;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.data.recipes.SimpleCookingRecipeBuilder;
import net.minecraft.data.recipes.SmithingTransformRecipeBuilder;
import net.minecraft.data.recipes.SpecialRecipeBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;

/** Crafting, furnace, smelter (melting) and smithing-anvil (forging) recipes. */
final class ModRecipeProvider extends RecipeProvider {
    ModRecipeProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup) {
        super(output, lookup);
    }

    @Override
    protected void buildRecipes(RecipeOutput output) {
        crafting(output);
        smelting(output);
        for (MaterialRank rank : MaterialRank.values()) {
            potatoes(output, rank);
        }
        melting(output);
        forging(output);
    }

    private void crafting(RecipeOutput output) {
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.SMELTER.get())
                .pattern("BBB").pattern("BFB").pattern("iii")
                .define('B', Items.BRICKS).define('F', Items.BLAST_FURNACE).define('i', Items.IRON_INGOT)
                .unlockedBy("has_blast_furnace", has(Items.BLAST_FURNACE))
                .save(output, Mitofus.id("smelter"));
        // Ordinary wood of any kind, so the first cutting block is within a new player's reach.
        ShapedRecipeBuilder.shaped(RecipeCategory.DECORATIONS, ModItems.CUTTING_BLOCK.get())
                .pattern(" L ").pattern("PPP")
                .define('L', ItemTags.LOGS).define('P', ItemTags.PLANKS)
                .unlockedBy("has_log", has(ItemTags.LOGS))
                .save(output, Mitofus.id("cutting_block"));
        // Wool of any color: the first garment is within a new player's reach.
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModItems.CLOTH_TUNIC.get())
                .pattern("W W").pattern("SWS").pattern("W W")
                .define('W', ItemTags.WOOL).define('S', Items.STRING)
                .unlockedBy("has_wool", has(ItemTags.WOOL))
                .save(output, Mitofus.id("cloth_tunic"));
        // The wool gives the color, and one group makes them a single entry of the recipe book. One more wool than the tunic, so making bags is
        // no cheaper way to earn the same tailor XP.
        for (DyeColor color : DyeColor.values()) {
            Item wool = BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(color.getName() + "_wool"));
            ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, MaterialsBagItem.of(color))
                    .pattern("SWS").pattern("W W").pattern("WWW")
                    .define('W', wool).define('S', Items.STRING)
                    .group("materials_bag")
                    .unlockedBy("has_wool", has(wool))
                    .save(output, Mitofus.id(color.getName() + "_materials_bag"));
        }
        // The basic helmet (own design): glass for the visor, a bed to lie on, iron and redstone for the circuits.
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.HELMET.get())
                .pattern("GGG").pattern("IBI").pattern("IRI")
                .define('G', Items.GLASS).define('B', ItemTags.BEDS).define('I', Items.IRON_INGOT).define('R', Items.REDSTONE)
                .unlockedBy("has_redstone", has(Items.REDSTONE))
                .save(output, Mitofus.id("helmet"));
        // The training dummy: a wooden frame stuffed with a hay bale and bound in leather.
        ShapedRecipeBuilder.shaped(RecipeCategory.COMBAT, ModItems.TRAINING_DUMMY.get())
                .pattern(" L ").pattern("SHS").pattern(" S ")
                .define('L', Items.LEATHER).define('H', Items.HAY_BLOCK).define('S', Items.STICK)
                .unlockedBy("has_hay_block", has(Items.HAY_BLOCK))
                .save(output, Mitofus.id("training_dummy"));
        // The attuned helmet: the Ender Lens from an End City as the template, the helmet and an ender pearl.
        SmithingTransformRecipeBuilder.smithing(Ingredient.of(ModItems.ENDER_LENS.get()), Ingredient.of(ModItems.HELMET.get()),
                        Ingredient.of(Items.ENDER_PEARL), RecipeCategory.MISC, ModItems.ATTUNED_HELMET.get())
                .unlocks("has_ender_lens", has(ModItems.ENDER_LENS.get()))
                .save(output, Mitofus.id("attuned_helmet"));
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.SMITHING_ANVIL.get())
                .pattern("III").pattern(" i ").pattern("iii")
                .define('I', Items.IRON_BLOCK).define('i', ModItems.MITHRIL_INGOT.get())
                .unlockedBy("has_mithril_ingot", has(ModItems.MITHRIL_INGOT.get()))
                .save(output, Mitofus.id("smithing_anvil"));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.WORKSHOP_LEDGER.get())
                .requires(Items.BOOK).requires(Items.IRON_INGOT)
                .unlockedBy("has_apprentice_contract", has(ModItems.APPRENTICE_CONTRACT.get()))
                .save(output, Mitofus.id("workshop_ledger"));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.FIELD_BOOK.get())
                .requires(Items.BOOK).requires(ModItems.RAW_WOLFRAM.get())
                .unlockedBy("has_raw_wolfram", has(ModItems.RAW_WOLFRAM.get()))
                .save(output, Mitofus.id("field_book"));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.ENHANCEMENT_STONE.get(), 2)
                .requires(ModItems.MITHRIL_INGOT.get()).requires(Items.AMETHYST_SHARD)
                .unlockedBy("has_mithril_ingot", has(ModItems.MITHRIL_INGOT.get()))
                .save(output, Mitofus.id("enhancement_stone"));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.RESPEC_SCROLL.get())
                .requires(Items.PAPER).requires(Items.LAPIS_LAZULI).requires(ModItems.MITHRIL_INGOT.get())
                .unlockedBy("has_mithril_ingot", has(ModItems.MITHRIL_INGOT.get()))
                .save(output, Mitofus.id("respec_scroll"));
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.TALENT_SCROLL.get())
                .requires(Items.PAPER).requires(Items.LAPIS_LAZULI).requires(Items.AMETHYST_SHARD)
                .unlockedBy("has_amethyst_shard", has(Items.AMETHYST_SHARD))
                .save(output, Mitofus.id("talent_scroll"));
        // Every potion is the same item, so the ingredient looks at the contents: only plain water will do.
        ShapelessRecipeBuilder.shapeless(RecipeCategory.FOOD, ModItems.MOUNTAIN_THYME_INFUSION.get())
                .requires(ModItems.MOUNTAIN_THYME_LEAVES.get())
                .requires(DataComponentIngredient.of(false, DataComponents.POTION_CONTENTS, new PotionContents(Potions.WATER), Items.POTION))
                .unlockedBy("has_mountain_thyme_leaves", has(ModItems.MOUNTAIN_THYME_LEAVES.get()))
                .save(output, Mitofus.id("mountain_thyme_infusion"));
        // The frontier banner patterns (#237): paper and one themed ingredient each; the loom applies them as vanilla does.
        bannerPattern(output, ModItems.FRONTIER_CASTLE_BANNER_PATTERN.get(), Items.BRICK);
        bannerPattern(output, ModItems.FRONTIER_TOWER_BANNER_PATTERN.get(), Items.STONE_BRICKS);
        bannerPattern(output, ModItems.FRONTIER_MOON_BANNER_PATTERN.get(), Items.AMETHYST_SHARD);
        bannerPattern(output, ModItems.FRONTIER_WHEAT_BANNER_PATTERN.get(), Items.WHEAT);
        // A banner's patterns on a named shield of #mitofus:decoratable_shields, like vanilla's shield decoration.
        SpecialRecipeBuilder.special(NamedShieldDecorationRecipe::new).save(output, Mitofus.id("named_shield_decoration"));
    }

    private static void bannerPattern(RecipeOutput output, Item pattern, Item motif) {
        ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, pattern)
                .requires(Items.PAPER).requires(motif)
                .unlockedBy(getHasName(motif), has(motif))
                .save(output, Mitofus.id(getItemName(pattern)));
    }

    /**
     * Furnace recipes. Mithril and blue azurite have none: they are advanced metals and only melt in the smelter
     * ({@link #melting}).
     */
    private void smelting(RecipeOutput output) {
        ingot(output, ModItems.WOLFRAM_INGOT.get(), 0.7f, ModItems.RAW_WOLFRAM.get(), ModItems.WOLFRAM_ORE.get(), ModItems.DEEPSLATE_WOLFRAM_ORE.get());
        // Like vanilla's cooked salmon.
        SimpleCookingRecipeBuilder.smelting(Ingredient.of(ModItems.SPOTTED_TROUT.get()), RecipeCategory.FOOD, ModItems.COOKED_SPOTTED_TROUT.get(), 0.35f, 200)
                .unlockedBy("has_spotted_trout", has(ModItems.SPOTTED_TROUT.get()))
                .save(output, Mitofus.id("cooked_spotted_trout"));
    }

    /** The potatoes of a rank cook like vanilla's (same times and XP) into those of the same rank, and each one can be made ordinary again. */
    private static void potatoes(RecipeOutput output, MaterialRank rank) {
        Item raw = ModItems.RANKED_POTATOES.get(rank).get();
        Item baked = ModItems.RANKED_BAKED_POTATOES.get(rank).get();
        String name = getItemName(baked);
        SimpleCookingRecipeBuilder.smelting(Ingredient.of(raw), RecipeCategory.FOOD, baked, 0.35f, 200)
                .unlockedBy(getHasName(raw), has(raw)).save(output, Mitofus.id(name));
        SimpleCookingRecipeBuilder.smoking(Ingredient.of(raw), RecipeCategory.FOOD, baked, 0.35f, 100)
                .unlockedBy(getHasName(raw), has(raw)).save(output, Mitofus.id(name + "_from_smoking"));
        SimpleCookingRecipeBuilder.campfireCooking(Ingredient.of(raw), RecipeCategory.FOOD, baked, 0.35f, 600)
                .unlockedBy(getHasName(raw), has(raw)).save(output, Mitofus.id(name + "_from_campfire_cooking"));
        ordinary(output, raw, Items.POTATO);
        ordinary(output, baked, Items.BAKED_POTATO);
    }

    private static void ordinary(RecipeOutput output, Item ranked, Item ordinary) {
        ShapelessRecipeBuilder.shapeless(RecipeCategory.FOOD, ordinary).requires(ranked).group(getItemName(ordinary))
                .unlockedBy(getHasName(ranked), has(ranked))
                .save(output, Mitofus.id(getItemName(ordinary) + "_from_" + getItemName(ranked)));
    }

    /** Smelting (10 s) and blasting (5 s) recipes from each source into the ingot, like vanilla's iron. */
    private static void ingot(RecipeOutput output, ItemLike ingot, float xp, ItemLike... sources) {
        String ingotName = getItemName(ingot);
        for (ItemLike source : sources) {
            String name = ingotName + "_from_%s_" + getItemName(source);
            SimpleCookingRecipeBuilder.smelting(Ingredient.of(source), RecipeCategory.MISC, ingot, xp, 200)
                    .group(ingotName).unlockedBy(getHasName(source), has(source))
                    .save(output, Mitofus.id(name.formatted("smelting")));
            SimpleCookingRecipeBuilder.blasting(Ingredient.of(source), RecipeCategory.MISC, ingot, xp, 100)
                    .group(ingotName).unlockedBy(getHasName(source), has(source))
                    .save(output, Mitofus.id(name.formatted("blasting")));
        }
    }

    private void forging(RecipeOutput output) {
        vanillaGear(output);
        forge(output, "iron_sword", Items.IRON_INGOT, 2, Items.STICK, Items.IRON_SWORD, 20, Optional.empty());
        forge(output, "iron_chestplate", Items.IRON_INGOT, 8, null, Items.IRON_CHESTPLATE, 40, Optional.empty());
        forge(output, "iron_smithing_hammer", Items.IRON_INGOT, 4, Items.LEATHER, ModItems.IRON_SMITHING_HAMMER.get(), 30, Optional.empty());
        forge(output, "wolfram_smithing_hammer", ModItems.WOLFRAM_INGOT.get(), 4, Items.LEATHER, ModItems.WOLFRAM_SMITHING_HAMMER.get(), 50, Optional.empty());
        forge(output, "mithril_smithing_hammer", ModItems.MITHRIL_INGOT.get(), 4, Items.LEATHER, ModItems.MITHRIL_SMITHING_HAMMER.get(), 60,
                Optional.empty());
        forge(output, "wolfram_sword", ModItems.WOLFRAM_INGOT.get(), 2, Items.STICK, ModItems.WOLFRAM_SWORD.get(), 30,
                Optional.of(new EquipRequirements(2, Map.of(StatType.STRENGTH, 2))));
        forge(output, "durandarte", Items.DIAMOND, 4, Items.BLAZE_ROD, ModItems.DURANDARTE.get(), 120,
                Optional.of(new EquipRequirements(10, Map.of(StatType.STRENGTH, 8))));
        // Guadalete: 15 blue azurite on its blueprint, only for the Legendary Blacksmith. It comes out
        // Unique or Legendary with the fixed effects, and asks for what nobody has (level 300, 5000 STR).
        forge(output, "guadalete_sword", ModItems.AZURITE_INGOT.get(), 15, ModItems.GUADALETE_BLUEPRINT.get(),
                ModItems.GUADALETE_SWORD.get(), 500, Optional.of(new EquipRequirements(300, Map.of(StatType.STRENGTH, 5000))),
                new ForgingExtras(Optional.of(Mitofus.id("legendary_blacksmith")), ItemRating.UNIQUE, ItemRating.LEGENDARY,
                        List.of(new FixedOption(Mitofus.id("guadalete_agility"), 30, ItemRating.COMMON, ItemRating.UNIQUE),
                                new FixedOption(Mitofus.id("guadalete_agility"), 50, ItemRating.LEGENDARY),
                                new FixedOption(Mitofus.id("guadalete_block"), 0.15f),
                                new FixedOption(Mitofus.id("guadalete_darkness"), 0.2f),
                                new FixedOption(Mitofus.id("guadalete_fear"), 20),
                                new FixedOption(Mitofus.id("guadalete_bisection"), 1, ItemRating.LEGENDARY))));
    }

    /** Piece of vanilla equipment: name, ingots per piece, whether it takes a stick, XP factor and whether it is armor. */
    private record GearPiece(String name, int count, boolean stick, double xpFactor, boolean armor) {
    }

    private static final List<GearPiece> GEAR_PIECES = List.of(
            new GearPiece("sword", 2, true, 1, false), new GearPiece("pickaxe", 3, true, 1.5, false),
            new GearPiece("axe", 3, true, 1.5, false), new GearPiece("shovel", 1, true, 0.5, false),
            new GearPiece("hoe", 2, true, 1, false), new GearPiece("helmet", 5, false, 2, true),
            new GearPiece("chestplate", 8, false, 3, true), new GearPiece("leggings", 7, false, 2.5, true),
            new GearPiece("boots", 4, false, 1.5, true));

    /**
     * The anvil also forges vanilla equipment (the crafting table still makes it): tools, weapons and armor from wood
     * (planks, no armor), stone (no armor), iron, gold and diamond, plus the shield. Same counts as vanilla. Netherite,
     * the bow, shears and flint and steel are left out on purpose. Diamond asks for level 5 and 4 STR (weapons and
     * tools) or 4 STA (armor): design. Wood and stone cost almost nothing to get, so they give little XP (rounded down) and
     * are not the quickest way to level. The iron sword and chestplate keep their own lines below.
     */
    private void vanillaGear(RecipeOutput output) {
        vanillaTier(output, "wooden", Ingredient.of(ItemTags.PLANKS), 2, null);
        vanillaTier(output, "stone", Ingredient.of(ItemTags.STONE_TOOL_MATERIALS), 3, null);
        vanillaTier(output, "iron", Ingredient.of(Items.IRON_INGOT), 20, null);
        vanillaTier(output, "golden", Ingredient.of(Items.GOLD_INGOT), 24, null);
        vanillaTier(output, "diamond", Ingredient.of(Items.DIAMOND), 50, 5);
        ForgingRecipe shield = new ForgingRecipe(Ingredient.of(ItemTags.PLANKS), 6, Ingredient.of(Items.IRON_INGOT),
                new ItemStack(Items.SHIELD), 15, Optional.empty(), ForgingExtras.NONE);
        output.accept(Mitofus.id("forging/shield"), shield, null);
    }

    private static void vanillaTier(RecipeOutput output, String tier, Ingredient material, int baseXp, Integer requiredLevel) {
        for (GearPiece piece : GEAR_PIECES) {
            if (piece.armor() && (tier.equals("wooden") || tier.equals("stone"))) {
                continue;
            }
            String name = tier + "_" + piece.name();
            if (name.equals("iron_sword") || name.equals("iron_chestplate")) {
                continue;
            }
            Item result = BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(name));
            Optional<EquipRequirements> requirements = requiredLevel == null ? Optional.empty()
                    : Optional.of(new EquipRequirements(requiredLevel, Map.of(piece.armor() ? StatType.STAMINA : StatType.STRENGTH, 4)));
            ForgingRecipe recipe = new ForgingRecipe(material, piece.count(), piece.stick() ? Ingredient.of(Items.STICK) : Ingredient.EMPTY,
                    new ItemStack(result), (int) (baseXp * piece.xpFactor()), requirements,
                    ForgingExtras.NONE);
            output.accept(Mitofus.id("forging/" + name), recipe, null);
        }
    }

    /**
     * Smelter recipes. Iron and wolfram also melt in the furnace (the smelter is better: a chance of an extra ingot);
     * mithril and blue azurite only here. Coal reaches about 1180 degrees, coal blocks 1300, blaze rods 1500 and lava 1600.
     * Iron (1150-1250) and wolfram (950-1000) follow the temperatures; the rest keep the default zone width.
     */
    private void melting(RecipeOutput output) {
        melt(output, "iron_ingot", Items.IRON_INGOT, 1150, 1250, 0, 160, 6, Items.RAW_IRON, Items.IRON_ORE, Items.DEEPSLATE_IRON_ORE);
        melt(output, "wolfram_ingot", ModItems.WOLFRAM_INGOT.get(), 950, 1000, 0, 160, 8,
                ModItems.RAW_WOLFRAM.get(), ModItems.WOLFRAM_ORE.get(), ModItems.DEEPSLATE_WOLFRAM_ORE.get());
        melt(output, "mithril_ingot", ModItems.MITHRIL_INGOT.get(), 1200, 3, 240, 8,
                ModItems.RAW_MITHRIL.get(), ModItems.MITHRIL_ORE.get(), ModItems.DEEPSLATE_MITHRIL_ORE.get());
        melt(output, "azurite_ingot", ModItems.AZURITE_INGOT.get(), 1450, 8, 400, 20,
                ModItems.RAW_AZURITE.get(), ModItems.AZURITE_ORE.get(), ModItems.DEEPSLATE_AZURITE_ORE.get());
    }

    /** A smelter recipe per source at data/mitofus/recipe/melting/&lt;result&gt;_from_&lt;source&gt;.json. */
    private static void melt(RecipeOutput output, String result, ItemLike ingot, int minTemperature, int smithingLevel, int time,
                             int smithingXp, ItemLike... sources) {
        melt(output, result, ingot, minTemperature, minTemperature + SmelterRules.ZONE_WIDTH, smithingLevel, time, smithingXp, sources);
    }

    private static void melt(RecipeOutput output, String result, ItemLike ingot, int minTemperature, int maxTemperature,
                             int smithingLevel, int time, int smithingXp, ItemLike... sources) {
        for (ItemLike source : sources) {
            MeltingRecipe recipe = new MeltingRecipe(Ingredient.of(source), new ItemStack(ingot), minTemperature, maxTemperature,
                    smithingLevel, time, smithingXp);
            output.accept(Mitofus.id("melting/" + result + "_from_" + getItemName(source)), recipe, null);
        }
    }

    /** A smithing anvil recipe at data/mitofus/recipe/forging/<name>.json. {@code handle} may be null. */
    private static void forge(RecipeOutput output, String name, ItemLike material, int materialCount, ItemLike handle,
                              ItemLike result, int smithingXp, Optional<EquipRequirements> requirements) {
        forge(output, name, material, materialCount, handle, result, smithingXp, requirements, ForgingExtras.NONE);
    }

    private static void forge(RecipeOutput output, String name, ItemLike material, int materialCount, ItemLike handle,
                              ItemLike result, int smithingXp, Optional<EquipRequirements> requirements, ForgingExtras extras) {
        ForgingRecipe recipe = new ForgingRecipe(Ingredient.of(material), materialCount,
                handle == null ? Ingredient.EMPTY : Ingredient.of(handle), new ItemStack(result), smithingXp, requirements, extras);
        output.accept(Mitofus.id("forging/" + name), recipe, null);
    }
}
