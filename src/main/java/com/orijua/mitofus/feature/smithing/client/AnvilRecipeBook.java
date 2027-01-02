package com.orijua.mitofus.feature.smithing.client;

import com.orijua.mitofus.core.registry.ModRecipes;
import com.orijua.mitofus.feature.equipment.EquipLevelRules;
import com.orijua.mitofus.feature.smithing.AnvilBookRules;
import com.orijua.mitofus.feature.smithing.BlueprintItem;
import com.orijua.mitofus.feature.smithing.ForgingRecipe;
import com.orijua.mitofus.feature.smithing.SmithingAnvilMenu;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

/**
 * What the smithing anvil's recipe book lists and counts. It only reads the recipes the client already has and the slots of
 * the open menu. Like {@link ForgingRecipeText} it uses no client-only class, so the game tests can run it.
 */
public final class AnvilRecipeBook {
    /** One line of the book: an ordinary recipe and the levels its result may ask for. */
    public record Entry(ResourceLocation id, ForgingRecipe recipe, EquipLevelRules.Range levels) {
    }

    /** The items the book counts: the two inputs, and the 36 slots of the inventory and the hotbar. */
    public record Stock(ItemStack top, ItemStack bottom, List<ItemStack> carried) {
        public static Stock of(AbstractContainerMenu menu) {
            List<ItemStack> carried = new ArrayList<>();
            for (int slot = SmithingAnvilMenu.INVENTORY_START; slot < SmithingAnvilMenu.INVENTORY_END; slot++) {
                carried.add(menu.getSlot(slot).getItem());
            }
            return new Stock(menu.getSlot(SmithingAnvilMenu.TOP_SLOT).getItem(), menu.getSlot(SmithingAnvilMenu.BOTTOM_SLOT).getItem(), carried);
        }
    }

    /**
     * A recipe against a stock.
     *
     * @param exact        false when the client can't be sure of the amounts; the amounts then mean nothing
     * @param materialItem the item the material is counted with, empty when the player has none
     * @param handleItem   the same for the handle
     * @param wrongTop     what must leave the upper slot to make this recipe, or empty
     * @param wrongBottom  what must leave the lower slot, or empty
     */
    public record Check(boolean exact, AnvilBookRules.Amounts amounts, ItemStack materialItem, ItemStack handleItem,
                        ItemStack wrongTop, ItemStack wrongBottom) {
        /** Whether there is enough for one piece, for sure. */
        public boolean available() {
            return exact && amounts.complete();
        }
    }

    private AnvilRecipeBook() {
    }

    /** A recipe with a blueprint or a required class: it stays out of the book. */
    public static boolean isSpecial(ForgingRecipe recipe) {
        return recipe.extras().requiredJob().isPresent() || takesBlueprint(recipe.material()) || takesBlueprint(recipe.handle());
    }

    private static boolean takesBlueprint(Ingredient ingredient) {
        return Arrays.stream(ingredient.getItems()).anyMatch(stack -> stack.getItem() instanceof BlueprintItem);
    }

    /** Every ordinary recipe, from the lowest level up and then by id, so the order never jumps. */
    public static List<Entry> ordinary(RecipeManager recipes) {
        return recipes.getAllRecipesFor(ModRecipes.FORGING.get()).stream()
                .filter(holder -> !isSpecial(holder.value()))
                .map(holder -> new Entry(holder.id(), holder.value(), ForgingRecipeText.levelRange(holder.value())))
                .sorted(Comparator.comparingInt((Entry entry) -> entry.levels().low()).thenComparing(entry -> entry.id().toString()))
                .toList();
    }

    public static List<Entry> atLevel(List<Entry> entries, int playerLevel) {
        return entries.stream().filter(entry -> AnvilBookRules.suits(playerLevel, entry.levels().low())).toList();
    }

    public static List<Entry> withMaterials(List<Entry> entries, Stock stock) {
        return entries.stream().filter(entry -> check(entry.recipe(), stock).available()).toList();
    }

    public static Check check(ForgingRecipe recipe, Stock stock) {
        List<ItemStack> kinds = new ArrayList<>();
        List<int[]> units = new ArrayList<>();
        count(kinds, units, stock.top(), 0);
        count(kinds, units, stock.bottom(), 1);
        for (ItemStack stack : stock.carried()) {
            count(kinds, units, stack, 2);
        }
        boolean needsHandle = !recipe.handle().isEmpty();
        List<AnvilBookRules.Variant> variants = new ArrayList<>();
        for (int i = 0; i < kinds.size(); i++) {
            ItemStack kind = kinds.get(i);
            int[] where = units.get(i);
            variants.add(new AnvilBookRules.Variant(recipe.material().test(kind), needsHandle && recipe.handle().test(kind),
                    kind.getMaxStackSize(), where[0], where[1], where[2]));
        }
        boolean exact = countable(recipe.material()) && (!needsHandle || countable(recipe.handle()));
        AnvilBookRules.Amounts amounts = AnvilBookRules.allocate(variants, recipe.materialCount(), needsHandle);
        ItemStack material = kind(kinds, amounts.material());
        ItemStack handle = kind(kinds, amounts.handle());
        boolean topFits = exact ? ItemStack.isSameItemSameComponents(stock.top(), material) : recipe.material().test(stock.top());
        boolean bottomFits = exact ? ItemStack.isSameItemSameComponents(stock.bottom(), handle) : recipe.handle().test(stock.bottom());
        return new Check(exact, amounts, material, handle,
                topFits ? ItemStack.EMPTY : stock.top(), bottomFits ? ItemStack.EMPTY : stock.bottom());
    }

    /**
     * Whether the client can count this ingredient: it lists real items and only asks for the item itself. An empty tag, or an
     * ingredient of another mod with its own conditions, is for the anvil to judge.
     */
    private static boolean countable(Ingredient ingredient) {
        return ingredient.isSimple() && !ingredient.hasNoItems();
    }

    private static ItemStack kind(List<ItemStack> kinds, AnvilBookRules.Amount amount) {
        return amount.variant() < 0 ? ItemStack.EMPTY : kinds.get(amount.variant());
    }

    private static void count(List<ItemStack> kinds, List<int[]> units, ItemStack stack, int place) {
        if (stack.isEmpty()) {
            return;
        }
        int index = 0;
        while (index < kinds.size() && !ItemStack.isSameItemSameComponents(kinds.get(index), stack)) {
            index++;
        }
        if (index == kinds.size()) {
            kinds.add(stack);
            units.add(new int[3]);
        }
        units.get(index)[place] += stack.getCount();
    }
}
