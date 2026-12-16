package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModItems;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.item.BannerPatternItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.level.block.entity.BannerPatterns;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Map;

/** The four frontier banner patterns (#237 batch 9): registry and tags, recipes, the loom and the shields. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class FrontierBannerTests {
    private static Map<String, Item> items() {
        return Map.of("frontier_castle", ModItems.FRONTIER_CASTLE_BANNER_PATTERN.get(),
                "frontier_tower", ModItems.FRONTIER_TOWER_BANNER_PATTERN.get(),
                "frontier_moon", ModItems.FRONTIER_MOON_BANNER_PATTERN.get(),
                "frontier_wheat", ModItems.FRONTIER_WHEAT_BANNER_PATTERN.get());
    }

    private static Registry<BannerPattern> patterns(GameTestHelper helper) {
        return helper.getLevel().registryAccess().registryOrThrow(Registries.BANNER_PATTERN);
    }

    private static Holder<BannerPattern> pattern(GameTestHelper helper, String id) {
        return patterns(helper).getHolderOrThrow(ResourceKey.create(Registries.BANNER_PATTERN, Mitofus.id(id)));
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void eachPatternItemUnlocksExactlyItsOwnPattern(GameTestHelper helper) {
        Registry<BannerPattern> registry = patterns(helper);
        long own = registry.keySet().stream().filter(id -> id.getNamespace().equals(Mitofus.MODID)).count();
        helper.assertTrue(own == 4, "exactly four Mitofus banner patterns, got " + own);
        helper.assertTrue(registry.containsKey(BannerPatterns.CREEPER) && registry.containsKey(BannerPatterns.FLOW),
                "the vanilla patterns are still registered");
        items().forEach((id, item) -> {
            BannerPatternItem patternItem = (BannerPatternItem) item;
            HolderSet.Named<BannerPattern> tag = registry.getTag(patternItem.getBannerPattern()).orElseThrow();
            helper.assertTrue(tag.size() == 1 && tag.get(0).is(Mitofus.id(id)), id + " item unlocks only its pattern");
            BannerPattern value = tag.get(0).value();
            helper.assertTrue(value.assetId().equals(Mitofus.id(id)), id + " asset id");
            helper.assertTrue(value.translationKey().equals("block.mitofus.banner." + id), id + " translation key");
            helper.assertTrue(item.getDefaultMaxStackSize() == 1, id + " stacks to one like vanilla's");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void eachPatternIsCraftedFromPaperAndItsMotif(GameTestHelper helper) {
        Map<String, Item> motifs = Map.of("frontier_castle", Items.BRICK, "frontier_tower", Items.STONE_BRICKS,
                "frontier_moon", Items.AMETHYST_SHARD, "frontier_wheat", Items.WHEAT);
        items().forEach((id, item) -> {
            CraftingRecipe recipe = recipe(helper, id + "_banner_pattern");
            CraftingInput grid = CraftingInput.of(2, 1, List.of(new ItemStack(Items.PAPER), new ItemStack(motifs.get(id))));
            helper.assertTrue(recipe.matches(grid, helper.getLevel()), id + " recipe matches paper and its motif");
            helper.assertTrue(recipe.assemble(grid, helper.getLevel().registryAccess()).is(item), id + " recipe gives its pattern");
            CraftingInput paperOnly = CraftingInput.of(1, 1, List.of(new ItemStack(Items.PAPER)));
            helper.assertFalse(recipe.matches(paperOnly, helper.getLevel()), id + " needs the motif");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theLoomPaintsAFrontierPatternOnABanner(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        items().forEach((id, item) -> {
            LoomMenu loom = new LoomMenu(0, player.getInventory());
            loom.getBannerSlot().set(new ItemStack(Items.WHITE_BANNER));
            loom.getDyeSlot().set(new ItemStack(Items.RED_DYE));
            loom.getPatternSlot().set(new ItemStack(item));
            helper.assertTrue(loom.getSelectablePatterns().size() == 1 && loom.getSelectablePatterns().get(0).is(Mitofus.id(id)),
                    id + " is offered in the loom");
            BannerPatternLayers layers = loom.getResultSlot().getItem().getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY);
            helper.assertTrue(layers.layers().size() == 1 && layers.layers().get(0).pattern().is(Mitofus.id(id))
                    && layers.layers().get(0).color() == DyeColor.RED, id + " is woven in red, got " + layers.layers());
        });
        helper.succeed();
    }

    private static ItemStack banner(GameTestHelper helper) {
        ItemStack banner = new ItemStack(Items.BLUE_BANNER);
        banner.set(DataComponents.BANNER_PATTERNS, new BannerPatternLayers.Builder()
                .add(pattern(helper, "frontier_moon"), DyeColor.YELLOW)
                .add(patterns(helper).getHolderOrThrow(BannerPatterns.BORDER), DyeColor.BLACK).build());
        return banner;
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theVanillaShieldTakesAFrontierBanner(GameTestHelper helper) {
        CraftingRecipe recipe = (CraftingRecipe) helper.getLevel().getRecipeManager()
                .byKey(ResourceLocation.withDefaultNamespace("shield_decoration")).orElseThrow().value();
        ItemStack banner = banner(helper);
        CraftingInput grid = CraftingInput.of(2, 1, List.of(new ItemStack(Items.SHIELD), banner));
        helper.assertTrue(recipe.matches(grid, helper.getLevel()), "vanilla shield decoration matches");
        ItemStack shield = recipe.assemble(grid, helper.getLevel().registryAccess());
        helper.assertTrue(banner.get(DataComponents.BANNER_PATTERNS).equals(shield.get(DataComponents.BANNER_PATTERNS)),
                "the vanilla shield keeps the frontier and vanilla layers");
        helper.assertTrue(shield.get(DataComponents.BASE_COLOR) == DyeColor.BLUE, "and the banner colour, as vanilla does");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void namedShieldsTakeBannerLayersAndKeepTheRest(GameTestHelper helper) {
        CraftingRecipe recipe = recipe(helper, "named_shield_decoration");
        ItemStack banner = banner(helper);
        for (Item item : List.of(ModItems.TAIFA_RODELA.get(), ModItems.LEATHER_ADARGA.get(), ModItems.WALL_PAVISE.get())) {
            ItemStack plain = new ItemStack(item);
            plain.setDamageValue(40);
            CraftingInput grid = CraftingInput.of(3, 1, List.of(banner, ItemStack.EMPTY, plain));
            helper.assertTrue(recipe.matches(grid, helper.getLevel()), item + " takes a banner");
            ItemStack shield = recipe.assemble(grid, helper.getLevel().registryAccess());
            helper.assertTrue(shield.is(item) && shield.getCount() == 1, item + " stays the same shield");
            helper.assertTrue(banner.get(DataComponents.BANNER_PATTERNS).equals(shield.get(DataComponents.BANNER_PATTERNS)),
                    item + " gets every layer");
            helper.assertTrue(shield.getDamageValue() == 40, item + " keeps its damage");
            helper.assertTrue(!shield.has(DataComponents.BASE_COLOR), item + " keeps its own colours and name");
            helper.assertTrue(shield.getAttributeModifiers().equals(plain.getAttributeModifiers()), item + " keeps its attributes");
            CraftingInput again = CraftingInput.of(2, 1, List.of(shield, banner));
            helper.assertFalse(recipe.matches(again, helper.getLevel()), item + " is not patterned twice, like vanilla");
        }
        helper.assertFalse(recipe.matches(CraftingInput.of(2, 1, List.of(new ItemStack(ModItems.TARASCA_SHELL.get()), banner)),
                helper.getLevel()), "the Tarasca shell is not decoratable");
        helper.assertFalse(recipe.matches(CraftingInput.of(2, 1, List.of(new ItemStack(Items.SHIELD), banner)), helper.getLevel()),
                "the vanilla shield stays with vanilla's recipe");
        helper.assertFalse(recipe.matches(CraftingInput.of(2, 1, List.of(new ItemStack(ModItems.TAIFA_RODELA.get()),
                new ItemStack(Items.BLUE_BANNER))), helper.getLevel()), "a plain banner adds nothing");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void combiningTwoShieldsKeepsThePatternedOnesLayers(GameTestHelper helper) {
        CraftingRecipe repair = (CraftingRecipe) helper.getLevel().getRecipeManager()
                .byKey(ResourceLocation.withDefaultNamespace("repair_item")).orElseThrow().value();
        BannerPatternLayers layers = banner(helper).get(DataComponents.BANNER_PATTERNS);
        for (Item item : List.of(ModItems.WALL_PAVISE.get(), ModItems.TAIFA_RODELA.get(), Items.SHIELD)) {
            ItemStack patterned = new ItemStack(item);
            patterned.setDamageValue(200);
            patterned.set(DataComponents.BANNER_PATTERNS, layers);
            if (item == Items.SHIELD) {
                patterned.set(DataComponents.BASE_COLOR, DyeColor.BLUE);
            }
            ItemStack plain = new ItemStack(item);
            plain.setDamageValue(200);
            for (List<ItemStack> order : List.of(List.of(patterned, plain), List.of(plain, patterned))) {
                CraftingInput grid = CraftingInput.of(2, 1, order);
                helper.assertTrue(repair.matches(grid, helper.getLevel()), item + " pair combines");
                ItemStack result = repair.assemble(grid, helper.getLevel().registryAccess());
                helper.assertTrue(result.is(item) && result.getDamageValue() < 200, item + " is repaired");
                helper.assertTrue(layers.equals(result.get(DataComponents.BANNER_PATTERNS)), item + " keeps the banner layers");
                helper.assertTrue(result.get(DataComponents.BASE_COLOR) == patterned.get(DataComponents.BASE_COLOR),
                        item + " keeps its base colour, or none");
            }
        }
        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        sword.setDamageValue(100);
        ItemStack repaired = repair.assemble(CraftingInput.of(2, 1, List.of(sword, sword.copy())), helper.getLevel().registryAccess());
        helper.assertTrue(repaired.is(Items.IRON_SWORD) && !repaired.has(DataComponents.BANNER_PATTERNS), "other repairs are vanilla's");
        helper.succeed();
    }

    private static CraftingRecipe recipe(GameTestHelper helper, String path) {
        RecipeHolder<?> holder = helper.getLevel().getRecipeManager().byKey(Mitofus.id(path)).orElseThrow();
        return (CraftingRecipe) holder.value();
    }
}
