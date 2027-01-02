package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.TradeBalance;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.economy.SaleSelection;
import com.orijua.mitofus.feature.economy.SaleSelection.Protection;
import com.orijua.mitofus.feature.economy.TradeCategory;
import com.orijua.mitofus.feature.economy.TradeKey;
import com.orijua.mitofus.feature.economy.TradeRules;
import com.orijua.mitofus.feature.economy.TradeSaturation;
import com.orijua.mitofus.feature.economy.TradeSellPayload;
import com.orijua.mitofus.feature.economy.TradeService;
import com.orijua.mitofus.feature.economy.Wallet;
import com.orijua.mitofus.feature.equipment.AppraisalService;
import com.orijua.mitofus.feature.equipment.EquipmentService;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.equipment.Makers;
import com.orijua.mitofus.feature.equipment.option.RolledOption;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/** "Select by quality" in the Trade tab: what it marks with real pieces, and when a prepared order may still be sent. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class SaleSelectionTests {
    private static final Set<Protection> NONE = EnumSet.noneOf(Protection.class);
    private static final Set<Protection> ALL = EnumSet.allOf(Protection.class);
    /** A hotbar slot no test puts a piece in, so nothing is held unless the test wants it. */
    private static final int EMPTY_HAND = 8;

    private SaleSelectionTests() {
    }

    private static ItemStack rated(Item item, ItemRating rating) {
        ItemStack stack = new ItemStack(item);
        stack.set(ModDataComponents.ITEM_RATING, rating);
        EquipmentService.refreshName(stack);
        return stack;
    }

    private static ItemStack sword() {
        return rated(Items.IRON_SWORD, ItemRating.COMMON);
    }

    private static ItemStack enhanced() {
        ItemStack stack = sword();
        stack.set(ModDataComponents.ENHANCEMENT, 3);
        EquipmentService.refreshName(stack);
        return stack;
    }

    private static ItemStack enchanted(GameTestHelper helper) {
        ItemStack stack = sword();
        stack.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.UNBREAKING), 1);
        return stack;
    }

    private static ItemStack renamed() {
        ItemStack stack = sword();
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Mine"));
        return stack;
    }

    private static ServerPlayer seller(GameTestHelper helper, ItemStack... pieces) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.getInventory().selected = EMPTY_HAND;
        for (int i = 0; i < pieces.length; i++) {
            player.getInventory().setItem(i < EMPTY_HAND ? i : i + 1, pieces[i]);
        }
        return player;
    }

    private static Set<Integer> marked(ServerPlayer player, ItemRating max, Set<Protection> included) {
        return SaleSelection.select(player.getInventory(), max, included).keySet();
    }

    private static void assertProtected(GameTestHelper helper, ItemStack stack, Set<Protection> expected, String what) {
        helper.assertValueEqual(SaleSelection.protections(stack, false), expected, what);
        ServerPlayer player = seller(helper, stack);
        helper.assertTrue(marked(player, ItemRating.HIGHEST, NONE).isEmpty() == !expected.isEmpty(), what + ": marked only without a protection");
        for (Protection missing : expected) {
            Set<Protection> others = EnumSet.complementOf(EnumSet.of(missing));
            helper.assertTrue(marked(player, ItemRating.HIGHEST, others).isEmpty(), what + ": stays out without the box " + missing);
        }
        helper.assertTrue(marked(player, ItemRating.HIGHEST, ALL).size() == 1, what + ": marked with every box");
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void eachMaximumMarksTheRealPiecesUpToIt(GameTestHelper helper) {
        ServerPlayer player = seller(helper);
        for (ItemRating rating : ItemRating.values()) {
            player.getInventory().setItem(10 + rating.ordinal(), rated(Items.IRON_SWORD, rating));
        }
        for (ItemRating max : ItemRating.values()) {
            Set<Integer> slots = marked(player, max, NONE);
            helper.assertTrue(slots.size() == max.ordinal() + 1 && slots.contains(10 + max.ordinal()) && !slots.contains(11 + max.ordinal()),
                    "up to " + max + ": " + slots);
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void eachProtectionWorksAloneAndTogether(GameTestHelper helper) {
        assertProtected(helper, renamed(), EnumSet.of(Protection.NAMED), "renamed by a player");
        assertProtected(helper, enchanted(helper), EnumSet.of(Protection.ENCHANTED), "enchanted");
        assertProtected(helper, enhanced(), EnumSet.of(Protection.ENHANCED), "enhanced");
        ItemStack several = enhanced();
        several.set(DataComponents.CUSTOM_NAME, Component.literal("Mine"));
        several.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.UNBREAKING), 1);
        assertProtected(helper, several, EnumSet.of(Protection.NAMED, Protection.ENCHANTED, Protection.ENHANCED), "all three");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void namedPiecesAreKnownWithAndWithoutASignature(GameTestHelper helper) {
        for (Item item : List.of(ModItems.DRY_AMBER_SWORD.get(), ModItems.MESNADERO_GREATSWORD.get(), ModItems.ALCHEMISTS_STAFF.get(),
                ModItems.LEATHER_ADARGA.get(), ModItems.PILGRIMS_GAMBESON_HELMET.get(), ModItems.DURANDARTE.get(),
                ModItems.GUADALETE_SWORD.get(), ModItems.RULERS_SWORD.get())) {
            assertProtected(helper, rated(item, ItemRating.COMMON), EnumSet.of(Protection.NAMED), item.toString());
        }
        ItemStack signed = sword();
        helper.assertTrue(Makers.sign(helper.getLevel(), signed, Makers.FERRAN), "signed");
        assertProtected(helper, signed, EnumSet.of(Protection.NAMED), "signed by a known maker");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void ordinaryPiecesAreNotProtected(GameTestHelper helper) {
        for (Item item : List.of(ModItems.WOLFRAM_SWORD.get(), ModItems.CLOTH_TUNIC.get(), ModItems.IRON_SMITHING_HAMMER.get())) {
            assertProtected(helper, rated(item, ItemRating.COMMON), NONE, item.toString());
        }
        // The generated name, rolled options, wear and the unknown smith do not make a piece special.
        ItemStack rolled = rated(Items.IRON_SWORD, ItemRating.EPIC);
        helper.assertTrue(rolled.has(DataComponents.ITEM_NAME), "the mod wrote its name");
        rolled.set(ModDataComponents.ITEM_OPTIONS, List.of(new RolledOption(Mitofus.id("sharpness"), 2)));
        rolled.setDamageValue(50);
        assertProtected(helper, rolled, NONE, "rolled options and wear");
        ItemStack common = sword();
        helper.assertTrue(Makers.sign(helper.getLevel(), common, Makers.COMMON_SMITH), "signed by the unknown smith");
        assertProtected(helper, common, NONE, "the unknown smith");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theHeldPieceNeedsItsBox(GameTestHelper helper) {
        ServerPlayer player = seller(helper, sword(), sword());
        player.getInventory().selected = 1;
        helper.assertValueEqual(marked(player, ItemRating.COMMON, NONE), Set.of(0), "the held one stays out");
        helper.assertValueEqual(marked(player, ItemRating.COMMON, EnumSet.of(Protection.HELD)), Set.of(0, 1), "with its box");
        player.getInventory().setItem(1, enhanced());
        helper.assertValueEqual(marked(player, ItemRating.COMMON, EnumSet.of(Protection.HELD)), Set.of(0), "held and enhanced needs both");
        helper.assertValueEqual(marked(player, ItemRating.COMMON, EnumSet.of(Protection.HELD, Protection.ENHANCED)), Set.of(0, 1), "with both");
        helper.succeed();
    }

    /** Whatever it hides, a piece that is not appraised in full stays out, so the list tells nothing about it. */
    @GameTest(template = TestSupport.EMPTY)
    public static void unappraisedPiecesAreNeverMarked(GameTestHelper helper) {
        for (ItemRating rating : ItemRating.values()) {
            ItemStack hidden = rated(Items.IRON_SWORD, rating);
            hidden.set(ModDataComponents.ITEM_OPTIONS, List.of(new RolledOption(Mitofus.id("sharpness"), 2)));
            AppraisalService.markUnappraised(hidden, RandomSource.create(rating.ordinal()));
            ServerPlayer player = seller(helper, hidden);
            int steps = AppraisalService.keys(hidden).size();
            for (int known = 0; known < steps; known++) {
                helper.assertTrue(AppraisalService.isUnappraised(hidden), rating + " with " + known + " known");
                for (ItemRating max : ItemRating.values()) {
                    helper.assertTrue(marked(player, max, ALL).isEmpty(), rating + " with " + known + " known, up to " + max);
                }
                AppraisalService.revealNext(hidden, 1);
            }
            helper.assertFalse(AppraisalService.isUnappraised(hidden), rating + " is appraised now");
            helper.assertValueEqual(marked(player, rating, NONE), Set.of(0), rating + " appraised in full");
        }
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void whatCannotBeSoldIsNotMarked(GameTestHelper helper) {
        ItemStack loaned = sword();
        loaned.set(ModDataComponents.LOANED_FOR, Mitofus.id("some_quest"));
        ServerPlayer player = seller(helper, loaned, new ItemStack(Items.IRON_SWORD), new ItemStack(Items.STICK));
        Inventory inventory = player.getInventory();
        inventory.armor.set(3, rated(Items.IRON_HELMET, ItemRating.COMMON));
        inventory.offhand.set(0, rated(Items.SHIELD, ItemRating.COMMON));
        helper.assertTrue(marked(player, ItemRating.HIGHEST, ALL).isEmpty(), "a loan, an unrated piece, a stick, worn and off hand");
        helper.succeed();
    }

    /** Marking changes nothing in the inventory, and its copies do not follow it. */
    @GameTest(template = TestSupport.EMPTY)
    public static void markingOnlyReads(GameTestHelper helper) {
        ServerPlayer player = seller(helper, sword());
        ItemStack before = player.getInventory().getItem(0).copy();
        TreeMap<Integer, ItemStack> marked = SaleSelection.select(player.getInventory(), ItemRating.COMMON, NONE);
        helper.assertTrue(ItemStack.matches(before, player.getInventory().getItem(0)), "the piece is as it was");
        player.getInventory().getItem(0).setDamageValue(9);
        helper.assertTrue(ItemStack.matches(before, marked.get(0)), "the copy is the piece that was marked");
        helper.succeed();
    }

    private static SaleSelection.Order order(ServerPlayer player, Set<Protection> included) {
        Inventory inventory = player.getInventory();
        return SaleSelection.Order.of(SaleSelection.select(inventory, ItemRating.HIGHEST, included), inventory,
                TradeService.saturation(player), 0, TradeBalance.current());
    }

    private static boolean stillTrue(SaleSelection.Order order, ServerPlayer player) {
        return order.stillTrue(player.getInventory(), TradeService.saturation(player), 0, TradeBalance.current());
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theConfirmationCountsWhatIsProtected(GameTestHelper helper) {
        ServerPlayer player = seller(helper, sword(), enhanced(), renamed(), enchanted(helper));
        SaleSelection.Order plain = order(player, NONE);
        helper.assertTrue(plain.entries().size() == 1 && plain.protectedPieces().isEmpty() && !plain.countsOverlap(), "only the plain one: " + plain);
        player.getInventory().selected = 1;
        SaleSelection.Order all = order(player, ALL);
        helper.assertValueEqual(all.protectedPieces(), Map.of(Protection.NAMED, 1, Protection.ENCHANTED, 1, Protection.ENHANCED, 1, Protection.HELD, 1), "one of each");
        helper.assertTrue(all.entries().size() == 4 && all.countsOverlap(), "the held one is also enhanced");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aChangedPieceStopsTheOrder(GameTestHelper helper) {
        ServerPlayer player = seller(helper, sword(), rated(Items.IRON_HELMET, ItemRating.RARE));
        Inventory inventory = player.getInventory();
        SaleSelection.Order order = order(player, NONE);
        helper.assertTrue(order.entries().size() == 2 && stillTrue(order, player), "nothing changed");
        ItemStack piece = inventory.getItem(0);
        inventory.setItem(0, ItemStack.EMPTY);
        helper.assertFalse(stillTrue(order, player), "gone");
        inventory.setItem(5, piece);
        helper.assertFalse(stillTrue(order, player), "moved");
        ItemStack other = piece.copy();
        other.setDamageValue(1);
        inventory.setItem(0, other);
        helper.assertFalse(stillTrue(order, player), "another piece in its slot");
        inventory.setItem(0, piece);
        helper.assertTrue(stillTrue(order, player), "back as it was");
        inventory.selected = 0;
        helper.assertFalse(stillTrue(order, player), "now it is in the hand, which the confirmation did not say");
        SaleSelection.Order holding = order(player, ALL);
        helper.assertTrue(stillTrue(holding, player), "the held one was confirmed");
        inventory.selected = 1;
        helper.assertFalse(stillTrue(holding, player), "another listed piece is in the hand now");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aChangedPriceStopsTheOrder(GameTestHelper helper) {
        ServerPlayer player = seller(helper, rated(Items.IRON_SWORD, ItemRating.MYTHIC));
        SaleSelection.Order order = order(player, NONE);
        TradeSaturation pressed = TradeService.saturation(player);
        for (int i = 0; i < 5; i++) {
            pressed = pressed.recordSale(new TradeKey(TradeCategory.SWORD, ItemRating.MYTHIC), 0, TradeBalance.current());
        }
        helper.assertFalse(order.stillTrue(player.getInventory(), pressed, 0, TradeBalance.current()), "the price fell");
        TradeBalance other = TradeBalances.preGold();
        helper.assertFalse(other.equals(TradeBalance.current()), "other trade numbers");
        helper.assertFalse(order.stillTrue(player.getInventory(), TradeService.saturation(player), 0, other), "the trade numbers changed");
        helper.succeed();
    }

    /** The order goes through the sale that already exists: exactly the marked pieces, at the total that was shown. */
    @GameTest(template = TestSupport.EMPTY)
    public static void aPreparedOrderSellsExactlyWhatItShows(GameTestHelper helper) {
        ServerPlayer player = seller(helper, sword(), sword(), enhanced());
        long today = TradeRules.day(player.level().getGameTime());
        Inventory inventory = player.getInventory();
        SaleSelection.Order order = SaleSelection.Order.of(SaleSelection.select(inventory, ItemRating.COMMON, NONE), inventory,
                TradeService.saturation(player), today, TradeBalance.current());
        long before = Wallet.balance(player);
        TradeService.Batch batch = TradeService.sell(player, new TradeSellPayload(order.entries()));
        helper.assertTrue(batch.sold() == 2, "two sold: " + batch);
        helper.assertValueEqual(Wallet.balance(player) - before, order.total(), "the total shown is the total paid");
        helper.assertTrue(inventory.getItem(0).isEmpty() && inventory.getItem(1).isEmpty() && !inventory.getItem(2).isEmpty(), "the enhanced one stays");
        helper.succeed();
    }
}
