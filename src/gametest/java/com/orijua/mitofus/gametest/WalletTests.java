package com.orijua.mitofus.gametest;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.economy.Purse;
import com.orijua.mitofus.feature.economy.Wallet;
import com.orijua.mitofus.feature.economy.WalletLimit;
import com.orijua.mitofus.feature.economy.WalletLimits;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** E1: the wallet's checked arithmetic, its limit and the safe delivery of what the purse cannot hold. */
@GameTestHolder(Mitofus.MODID)
@PrefixGameTestTemplate(false)
public final class WalletTests {
    /** A limit of 100 iron (1 gold): small enough to reach it in a test. */
    private static final WalletLimit ONE_GOLD = new WalletLimit(1L);

    private WalletTests() {
    }

    private static ServerPlayer player(GameTestHelper helper, Purse purse) {
        ServerPlayer player = TestSupport.fakePlayer(helper);
        player.getInventory().clearContent();
        player.setData(ModAttachments.PURSE.get(), purse);
        return player;
    }

    private static int coins(ServerPlayer player, Item coin) {
        return player.getInventory().countItem(coin);
    }

    private static void fillInventory(ServerPlayer player) {
        for (int slot = 0; slot < 36; slot++) {
            player.getInventory().setItem(slot, new ItemStack(Items.DIRT, 64));
        }
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void theCopperCarryAgreesInTheQuoteAndThePayment(GameTestHelper helper) {
        ServerPlayer player = player(helper, new Purse(0L, 99));
        player.getInventory().setItem(0, new ItemStack(ModItems.COPPER_COIN.get(), 1));
        helper.assertValueEqual(Wallet.balance(player), 1L, "99 purse copper and 1 carried copper quote one iron");
        helper.assertValueEqual(Wallet.totalCopper(player), 100L, "in copper");
        helper.assertTrue(Wallet.canAfford(player, 1L), "and can be afforded");
        helper.assertTrue(Wallet.pay(player, 1L), "and paid");
        helper.assertValueEqual(Wallet.totalCopper(player), 0L, "with exact change: nothing left");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void coinsThatDoNotFitThePurseStayInTheInventory(GameTestHelper helper) {
        WalletLimits.withOverride(ONE_GOLD, () -> {
            ServerPlayer player = player(helper, new Purse(100L));
            player.getInventory().setItem(0, new ItemStack(ModItems.IRON_COIN.get(), 5));
            helper.assertValueEqual(Wallet.absorb(player), 0L, "nothing is absorbed over the limit");
            helper.assertValueEqual(coins(player, ModItems.IRON_COIN.get()), 5, "the coins stay");
            helper.assertValueEqual(Wallet.purse(player), new Purse(100L), "the purse is as it was");
            helper.assertValueEqual(Wallet.balance(player), 105L, "and the balance counts both");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aCreditOverTheLimitDeliversTheSurplusAsCoins(GameTestHelper helper) {
        WalletLimits.withOverride(ONE_GOLD, () -> {
            ServerPlayer player = player(helper, new Purse(100L));
            helper.assertTrue(Wallet.add(player, 250L), "the credit is accepted");
            helper.assertValueEqual(Wallet.purse(player), new Purse(100L), "the purse stays at its limit");
            helper.assertValueEqual(coins(player, ModItems.GOLD_COIN.get()), 2, "two gold coins");
            helper.assertValueEqual(coins(player, ModItems.IRON_COIN.get()), 50, "and fifty iron coins");
            helper.assertValueEqual(Wallet.balance(player), 350L, "no value lost");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aCreditWithNoRoomAnywhereIsRefusedAndChangesNothing(GameTestHelper helper) {
        WalletLimits.withOverride(ONE_GOLD, () -> {
            ServerPlayer player = player(helper, new Purse(100L));
            fillInventory(player);
            helper.assertTrue(!Wallet.canAdd(player, 250L), "the check says no");
            helper.assertTrue(!Wallet.add(player, 250L), "the credit is refused");
            helper.assertValueEqual(Wallet.purse(player), new Purse(100L), "the purse is untouched");
            helper.assertValueEqual(coins(player, ModItems.GOLD_COIN.get()), 0, "no coin was made");
            helper.assertTrue(Wallet.add(player, 0L), "adding nothing is fine");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aLoweredLimitNeverCutsTheBalance(GameTestHelper helper) {
        WalletLimits.withOverride(ONE_GOLD, () -> {
            ServerPlayer player = player(helper, new Purse(500L));
            helper.assertValueEqual(Wallet.balance(player), 500L, "the balance is above the limit and kept");
            helper.assertTrue(Wallet.add(player, 10L), "a new credit still works");
            helper.assertValueEqual(Wallet.purse(player), new Purse(500L), "it does not enter the purse");
            helper.assertValueEqual(coins(player, ModItems.IRON_COIN.get()), 10, "it arrives as coins");
            helper.assertTrue(Wallet.pay(player, 510L), "everything can be spent: the purse and the coins");
            helper.assertValueEqual(Wallet.balance(player), 0L, "exactly");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void payingWithAFullPurseAndCoinsGivesBackTheChange(GameTestHelper helper) {
        WalletLimits.withOverride(ONE_GOLD, () -> {
            ServerPlayer player = player(helper, new Purse(100L));
            player.getInventory().setItem(0, new ItemStack(ModItems.GOLD_COIN.get(), 1));
            helper.assertTrue(Wallet.pay(player, 150L), "the price is paid");
            helper.assertValueEqual(Wallet.balance(player), 50L, "the change is kept");
            helper.assertValueEqual(coins(player, ModItems.GOLD_COIN.get()), 0, "the coin was cashed in");
            helper.assertValueEqual(Wallet.purse(player), new Purse(50L), "and the change is in the purse");
            helper.assertTrue(!Wallet.pay(player, 51L), "a price above the balance is refused");
            helper.assertValueEqual(Wallet.purse(player), new Purse(50L), "touching nothing");
        });
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void aPurseTooBigToCountDoesNotWrap(GameTestHelper helper) {
        ServerPlayer player = player(helper, new Purse(Long.MAX_VALUE));
        helper.assertTrue(Wallet.balance(player) > 0L, "the balance does not wrap negative");
        helper.assertTrue(Wallet.canAfford(player, 100L), "an ordinary price can be afforded");
        helper.assertTrue(Wallet.pay(player, 100L), "and is paid in whole irons");
        helper.assertValueEqual(Wallet.purse(player).iron(), Long.MAX_VALUE - 100L, "exactly");
        helper.assertTrue(Wallet.add(player, 5L), "a credit goes to the inventory as coins");
        helper.assertValueEqual(Wallet.purse(player).iron(), Long.MAX_VALUE - 100L, "the purse is not added to");
        helper.assertValueEqual(coins(player, ModItems.IRON_COIN.get()), 5, "the value is not lost");
        helper.succeed();
    }

    @GameTest(template = TestSupport.EMPTY)
    public static void absorbingEveryCoinTypeKeepsTheExactValue(GameTestHelper helper) {
        ServerPlayer player = player(helper, Purse.EMPTY);
        player.getInventory().setItem(0, new ItemStack(ModItems.DIAMOND_COIN.get(), 1));
        player.getInventory().setItem(1, new ItemStack(ModItems.GOLD_COIN.get(), 2));
        player.getInventory().setItem(2, new ItemStack(ModItems.IRON_COIN.get(), 3));
        player.getInventory().setItem(3, new ItemStack(ModItems.COPPER_COIN.get(), 150));
        long before = Wallet.totalCopper(player);
        helper.assertValueEqual(Wallet.absorb(player), 10_000L + 200L + 3L + 1L, "iron absorbed");
        helper.assertValueEqual(Wallet.totalCopper(player), before, "the same value, now in the purse");
        helper.assertValueEqual(Wallet.purse(player).copper(), 50, "with the copper left over");
        helper.succeed();
    }
}
