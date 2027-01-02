package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.core.registry.ModRecipes;
import com.orijua.mitofus.feature.smithing.ForgingExtras;
import com.orijua.mitofus.feature.smithing.ForgingRecipe;
import com.orijua.mitofus.feature.smithing.ForgingRecipeInput;
import com.orijua.mitofus.feature.smithing.SmithingAnvilMenu;
import com.orijua.mitofus.feature.smithing.client.AnvilRecipeBook;
import com.orijua.mitofus.feature.smithing.client.AnvilRecipeBook.Check;
import com.orijua.mitofus.feature.smithing.client.AnvilRecipeBook.Entry;
import com.orijua.mitofus.feature.smithing.client.AnvilRecipeBook.Stock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;
import java.util.Optional;

/** The anvil recipe book with the real recipes, items and menu. The counting itself is in AnvilBookRulesTest. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class AnvilBookTests {
    private AnvilBookTests() {
    }

    private static List<Entry> book(GameTestHelper helper) {
        return AnvilRecipeBook.ordinary(helper.getLevel().getRecipeManager());
    }

    private static Entry entry(GameTestHelper helper, String name) {
        return book(helper).stream().filter(entry -> entry.id().equals(Mitofus.id("forging/" + name))).findFirst().orElseThrow();
    }

    private static boolean lists(List<Entry> entries, String name) {
        return entries.stream().anyMatch(entry -> entry.id().equals(Mitofus.id("forging/" + name)));
    }

    private static Stock carrying(ItemStack... stacks) {
        return new Stock(ItemStack.EMPTY, ItemStack.EMPTY, List.of(stacks));
    }

    private static SmithingAnvilMenu menu(GameTestHelper helper, ServerPlayer smith) {
        return new SmithingAnvilMenu(1, smith.getInventory(),
                ContainerLevelAccess.create(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 1))));
    }

    private static ForgingRecipe recipe(Ingredient material, Ingredient handle) {
        return new ForgingRecipe(material, 1, handle, new ItemStack(Items.IRON_SWORD), 1, Optional.empty(), ForgingExtras.NONE);
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theBookListsEveryRecipeButTheSpecialOnes(GameTestHelper helper) {
        int all = helper.getLevel().getRecipeManager().getAllRecipesFor(ModRecipes.FORGING.get()).size();
        helper.assertFalse(lists(book(helper), "guadalete_sword"), "Guadalete's recipe is special");
        helper.assertTrue(lists(book(helper), "durandarte") && lists(book(helper), "iron_sword"), "ordinary recipes are listed");
        helper.assertTrue(book(helper).size() == all - 1, "only Guadalete's is left out, got " + book(helper).size() + " of " + all);

        Ingredient iron = Ingredient.of(Items.IRON_INGOT);
        helper.assertTrue(AnvilRecipeBook.isSpecial(recipe(iron, Ingredient.of(ModItems.GUADALETE_BLUEPRINT.get()))),
                "a blueprint alone makes a recipe special");
        helper.assertFalse(AnvilRecipeBook.isSpecial(recipe(iron, Ingredient.EMPTY)), "a plain one is not");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theLevelViewStartsAtTheLowestLevelOfTheResult(GameTestHelper helper) {
        Entry durandarte = entry(helper, "durandarte");
        int low = durandarte.levels().low();
        helper.assertTrue(low >= 10, "its recipe asks for level 10");
        helper.assertFalse(lists(AnvilRecipeBook.atLevel(book(helper), low - 1), "durandarte"), "not one level below");
        helper.assertTrue(lists(AnvilRecipeBook.atLevel(book(helper), low), "durandarte"), "from its lowest level on");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theMaterialsViewAgreesWithWhatTheAnvilForges(GameTestHelper helper) {
        for (Entry entry : book(helper)) {
            ForgingRecipe recipe = entry.recipe();
            ItemStack material = recipe.material().getItems()[0].copyWithCount(recipe.materialCount());
            ItemStack handle = recipe.handle().isEmpty() ? ItemStack.EMPTY : recipe.handle().getItems()[0].copyWithCount(1);
            helper.assertTrue(AnvilRecipeBook.check(recipe, carrying(material, handle)).available(), entry.id() + " with exactly enough");
            helper.assertTrue(recipe.matches(new ForgingRecipeInput(material, handle), helper.getLevel()), entry.id() + " is what the anvil takes");
            ItemStack short1 = material.copyWithCount(material.getCount() - 1);
            helper.assertFalse(AnvilRecipeBook.check(recipe, carrying(short1, handle)).available(), entry.id() + " one unit short");
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void splitStacksAddUpOnlyWhenTheyCanStack(GameTestHelper helper) {
        ForgingRecipe shield = entry(helper, "shield").recipe();
        ItemStack iron = new ItemStack(Items.IRON_INGOT);
        helper.assertTrue(AnvilRecipeBook.check(shield, carrying(new ItemStack(Items.OAK_PLANKS, 3), new ItemStack(Items.OAK_PLANKS, 3), iron)).available(),
                "two stacks of oak make one of 6");
        helper.assertFalse(AnvilRecipeBook.check(shield, carrying(new ItemStack(Items.OAK_PLANKS, 3), new ItemStack(Items.BIRCH_PLANKS, 3), iron)).available(),
                "oak and birch don't stack");
        ItemStack named = new ItemStack(Items.OAK_PLANKS, 3);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Mine"));
        helper.assertFalse(AnvilRecipeBook.check(shield, carrying(new ItemStack(Items.OAK_PLANKS, 3), named, iron)).available(),
                "nor do planks with other components");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void wrongItemsInTheAnvilAreShownApart(GameTestHelper helper) {
        ForgingRecipe boots = entry(helper, "iron_boots").recipe();
        Check check = AnvilRecipeBook.check(boots, new Stock(new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.STICK),
                List.of(new ItemStack(Items.IRON_INGOT, 4))));
        helper.assertTrue(check.available(), "there is enough iron");
        helper.assertTrue(check.wrongTop().is(Items.GOLD_INGOT) && check.wrongBottom().is(Items.STICK), "both slots hold something else");
        Check right = AnvilRecipeBook.check(boots, new Stock(new ItemStack(Items.IRON_INGOT, 4), ItemStack.EMPTY, List.of()));
        helper.assertTrue(right.wrongTop().isEmpty() && right.wrongBottom().isEmpty(), "nothing to take out");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void ingredientsTheClientCantCountAreNeverAvailable(GameTestHelper helper) {
        Ingredient iron = Ingredient.of(Items.IRON_INGOT);
        ItemStack ingot = new ItemStack(Items.IRON_INGOT, 8);
        Ingredient withComponents = DataComponentIngredient.of(false, new ItemStack(Items.IRON_INGOT));
        helper.assertFalse(AnvilRecipeBook.check(recipe(withComponents, Ingredient.EMPTY), carrying(ingot)).exact(), "an ingredient with its own conditions");
        Ingredient emptyTag = Ingredient.of(TagKey.create(Registries.ITEM, Mitofus.id("test_empty")));
        Check check = AnvilRecipeBook.check(recipe(iron, emptyTag), carrying(ingot));
        helper.assertFalse(check.exact() || check.available(), "an empty tag");
        helper.assertTrue(AnvilRecipeBook.check(recipe(iron, Ingredient.EMPTY), carrying(ingot)).available(), "a plain ingredient is counted");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void onlyTheInputsAndTheInventoryCountAndNothingMoves(GameTestHelper helper) {
        ServerPlayer smith = TestSupport.fakePlayer(helper);
        smith.getInventory().clearContent();
        smith.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.IRON_INGOT, 64));
        SmithingAnvilMenu menu = menu(helper, smith);
        ForgingRecipe sword = entry(helper, "iron_sword").recipe();
        helper.assertTrue(AnvilRecipeBook.check(sword, Stock.of(menu)).amounts().material().missing() == 2, "the offhand does not count");

        menu.getSlot(SmithingAnvilMenu.TOP_SLOT).set(new ItemStack(Items.IRON_INGOT, 3));
        menu.getSlot(SmithingAnvilMenu.BOTTOM_SLOT).set(new ItemStack(Items.STICK));
        smith.getInventory().setItem(0, new ItemStack(Items.IRON_INGOT, 5)); // hotbar
        smith.getInventory().setItem(35, new ItemStack(Items.IRON_INGOT, 7)); // the last slot of the inventory
        List<ItemStack> before = menu.slots.stream().map(slot -> slot.getItem().copy()).toList();
        ItemStack preview = before.get(SmithingAnvilMenu.RESULT_SLOT);
        helper.assertTrue(preview.is(Items.IRON_PICKAXE), "the anvil previews the pickaxe");

        Stock stock = Stock.of(menu);
        Check check = AnvilRecipeBook.check(sword, stock);
        helper.assertTrue(check.amounts().material().placed() == 3 && check.amounts().material().carried() == 12, "3 placed, 12 carried");
        helper.assertTrue(lists(AnvilRecipeBook.withMaterials(book(helper), stock), "iron_sword"), "the sword can be made");
        for (int slot = 0; slot < before.size(); slot++) {
            helper.assertTrue(ItemStack.matches(before.get(slot), menu.getSlot(slot).getItem()), "slot " + slot + " changed");
        }
        helper.assertTrue(menu.recipeChoice() == 0, "the anvil's own choice is untouched");
        helper.succeed();
    }
}
