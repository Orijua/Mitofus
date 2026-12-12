package com.orijua.mitofus.feature.economy;

import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.save.PreservedAttachments;
import com.orijua.mitofus.core.registry.ModItems;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * The player's money in Mitofus, in iron: the {@link Purse} (a balance, no room in the inventory) plus any coin item still
 * carried (old saves, drops), which is {@link #absorb absorbed} into the purse as soon as the server
 * looks. Everything that is paid or earned in Mitofus goes through here, on both sides: the client reads the synced purse.
 *
 * <p>All the arithmetic is exact and in copper ({@link WalletMath}), under the purse limit ({@link WalletLimits}). Money is
 * never lost: what the purse cannot hold stays as coins in the inventory (or is handed over as coins), and a payment or a
 * credit that cannot complete changes nothing and returns false.
 */
public final class Wallet {
    private Wallet() {
    }

    /** Test seam: runs between handing out the coins and writing the purse, where a failure must undo the coins. */
    public static Runnable BETWEEN_WRITES = () -> {
    };

    public static Purse purse(Player player) {
        return player.getData(ModAttachments.PURSE.get());
    }

    /** The coins carried: [diamond, gold, iron, copper] counts. */
    private static long[] carriedCoins(Inventory inventory) {
        return new long[]{CarriedItems.diamond(inventory), CarriedItems.gold(inventory), CarriedItems.iron(inventory), CarriedItems.copper(inventory)};
    }

    /** Everything the player has in copper, the smallest coin: the purse and every coin carried. The same figure feeds every quote. */
    public static long totalCopper(Player player) {
        long purse;
        long carried;
        try {
            purse = WalletMath.copperOf(purse(player));
            carried = WalletMath.coinsCopper(carriedCoins(player.getInventory()));
        } catch (ArithmeticException e) {
            return Long.MAX_VALUE;
        }
        return WalletMath.saturatedSum(purse, carried);
    }

    /** Everything the player has in copper with no range limit (purse beyond the copper range, any number of coins). */
    public static java.math.BigInteger exactCopper(Player player) {
        return WalletMath.exactCopper(purse(player), carriedCoins(player.getInventory()));
    }

    /** Everything the player has, in whole iron (the copper left over, less than an iron, is not counted). */
    public static long balance(Player player) {
        return WalletMath.ironOf(totalCopper(player));
    }

    public static boolean canAfford(Player player, long iron) {
        try {
            return totalCopper(player) >= Math.multiplyExact(Math.max(0L, iron), WalletMath.COPPER_PER_IRON);
        } catch (ArithmeticException e) {
            return false;
        }
    }

    /**
     * The purse could not be read when the player's data was loaded, so its real contents are kept aside (see
     * save.PreservedAttachments). Whoever exchanges something for money asks this BEFORE taking anything: {@link #add}
     * and {@link #pay} refuse while it is true, and an exchange that already took its goods would lose them.
     */
    public static boolean frozen(ServerPlayer player) {
        return PreservedAttachments.blocked(player, "purse");
    }

    /** Puts {@code iron} in the purse; what does not fit goes to the inventory as coins. False, changing nothing, if neither can hold it. */
    public static boolean add(ServerPlayer player, long iron) {
        if (frozen(player)) {
            return false;
        }
        return deliver(player, safeCopper(iron), true);
    }

    /**
     * A small fee in copper taken only from the purse, as much as it holds: it never leaves a debt and never fails. Nothing is
     * taken while the purse is {@link #frozen}. Returns the copper taken.
     */
    public static long takeFee(ServerPlayer player, long copper) {
        if (frozen(player) || copper <= 0L) {
            return 0L;
        }
        Purse before = purse(player);
        Purse after = before.minusCopperUpTo(copper);
        long taken = (before.iron() - after.iron()) * Money.COPPER_PER_IRON + before.copper() - after.copper();
        if (taken > 0L) {
            player.setData(ModAttachments.PURSE.get(), after);
        }
        return taken;
    }

    /** Whether {@link #add} of {@code iron} would work now, with nothing changed. Ask it before taking anything for a payment. */
    public static boolean canAdd(ServerPlayer player, long iron) {
        return !PreservedAttachments.unresolved(player, "purse") && deliver(player, safeCopper(iron), false);
    }

    private static long safeCopper(long iron) {
        try {
            return Math.multiplyExact(Math.max(0L, iron), WalletMath.COPPER_PER_IRON);
        } catch (ArithmeticException e) {
            return -1L;
        }
    }

    /**
     * Credits {@code copper} to the purse up to its limit and delivers the rest as coins to the inventory, all or nothing.
     * With {@code apply} false it only answers whether it would work.
     */
    private static boolean deliver(ServerPlayer player, long copper, boolean apply) {
        if (copper < 0L) {
            return false;
        }
        Purse purse = purse(player);
        long limit = WalletLimits.current().iron();
        long toPurse = Math.min(copper, WalletMath.roomCopper(purse, limit));
        long surplus = copper - toPurse;
        long[] coins = WalletMath.coinsOf(surplus);
        if (surplus > 0L && !CarriedItems.canHold(player.getInventory(), coins, false)) {
            return false;
        }
        if (apply) {
            // The surplus goes out first and the purse is written last. If anything fails in between the coins are taken
            // back and the purse restored, so a credit is either whole or not there at all.
            // The same places the coins can land in: slots 0 to 35 and the offhand (Inventory#add merges into both).
            Inventory inventory = player.getInventory();
            NonNullList<ItemStack> snapshot = NonNullList.withSize(inventory.items.size(), ItemStack.EMPTY);
            for (int i = 0; i < snapshot.size(); i++) {
                snapshot.set(i, inventory.items.get(i).copy());
            }
            NonNullList<ItemStack> offhandSnapshot = NonNullList.withSize(inventory.offhand.size(), ItemStack.EMPTY);
            for (int i = 0; i < offhandSnapshot.size(); i++) {
                offhandSnapshot.set(i, inventory.offhand.get(i).copy());
            }
            try {
                giveCoins(player, coins, false);
                BETWEEN_WRITES.run();
                if (toPurse > 0L) {
                    player.setData(ModAttachments.PURSE.get(), WalletMath.purseOf(Math.addExact(WalletMath.copperOf(purse), toPurse)));
                }
            } catch (RuntimeException e) {
                for (int i = 0; i < snapshot.size(); i++) {
                    inventory.items.set(i, snapshot.get(i));
                }
                for (int i = 0; i < offhandSnapshot.size(); i++) {
                    inventory.offhand.set(i, offhandSnapshot.get(i));
                }
                player.setData(ModAttachments.PURSE.get(), purse);
                return false;
            }
        }
        return true;
    }

    private static void giveCoins(ServerPlayer player, long[] coins, boolean dropWhatDoesNotFit) {
        Item[] items = {ModItems.DIAMOND_COIN.get(), ModItems.GOLD_COIN.get(), ModItems.IRON_COIN.get(), ModItems.COPPER_COIN.get()};
        for (int i = 0; i < items.length; i++) {
            long left = coins[i];
            while (left > 0L) {
                ItemStack stack = new ItemStack(items[i], (int) Math.min(left, items[i].getDefaultMaxStackSize()));
                left -= stack.getCount();
                player.getInventory().add(stack);
                if (!stack.isEmpty()) {
                    if (!dropWhatDoesNotFit) {
                        // The caller undoes what it did: a credit never drops its money on the ground.
                        throw new IllegalStateException("the coins do not fit");
                    }
                    // The check said it fits; if the inventory changed meanwhile the money still must not vanish.
                    player.drop(stack, false);
                }
            }
        }
    }

    /**
     * Takes {@code iron} from the purse; a price the purse alone cannot cover is paid with the coins carried (nothing is
     * absorbed first, so a refused payment moves nothing), and the change goes back to the purse or the inventory. Returns false and touches
     * nothing if the balance is short or the change has nowhere to go.
     */
    public static boolean pay(ServerPlayer player, long iron) {
        if (frozen(player)) {
            return false;
        }
        long need = safeCopper(iron);
        if (need < 0L || totalCopper(player) < need) {
            return false;
        }
        Purse purse = purse(player);
        if (purse.iron() >= iron) {
            // Whole irons: no copper arithmetic, so even an imported purse beyond the copper range pays exactly.
            if (iron > 0L) {
                player.setData(ModAttachments.PURSE.get(), purse.minus(iron));
            }
            return true;
        }
        long held = WalletMath.copperOf(purse);
        if (held >= need) {
            player.setData(ModAttachments.PURSE.get(), WalletMath.purseOf(held - need));
            return true;
        }
        // The purse is full and the rest is in coins: the coins are cashed in, the price comes out of the lot, the change goes back.
        long[] coins = carriedCoins(player.getInventory());
        long change = Math.addExact(held, WalletMath.coinsCopper(coins)) - need;
        long limit = WalletLimits.current().iron();
        long toPurse = Math.min(change, WalletMath.capacityCopper(limit));
        long[] surplus = WalletMath.coinsOf(change - toPurse);
        if (!CarriedItems.canHoldAfterRemovingCoins(player.getInventory(), surplus)) {
            return false;
        }
        takeAll(player.getInventory(), ModItems.DIAMOND_COIN.get(), coins[0]);
        takeAll(player.getInventory(), ModItems.GOLD_COIN.get(), coins[1]);
        takeAll(player.getInventory(), ModItems.IRON_COIN.get(), coins[2]);
        takeAll(player.getInventory(), ModItems.COPPER_COIN.get(), coins[3]);
        player.setData(ModAttachments.PURSE.get(), WalletMath.purseOf(toPurse));
        giveCoins(player, surplus, true);
        player.inventoryMenu.sendAllDataToRemote();
        return true;
    }

    /**
     * Moves the coins carried into the purse, as many as fit under the limit (largest coins first); the rest stay where they
     * are. The copper that is less than an iron stays in the purse as copper until it makes one. Returns the iron absorbed.
     */
    public static long absorb(ServerPlayer player) {
        if (PreservedAttachments.unresolved(player, "purse")) {
            // Silent: this runs every second in Mitofus. The exchanges that matter tell the player.
            return 0L;
        }
        Inventory inventory = player.getInventory();
        long[] coins = carriedCoins(inventory);
        if (coins[0] == 0L && coins[1] == 0L && coins[2] == 0L && coins[3] == 0L) {
            return 0L;
        }
        Purse before = purse(player);
        long room = WalletMath.roomCopper(before, WalletLimits.current().iron());
        long[] values = {WalletMath.COPPER_PER_DIAMOND, WalletMath.COPPER_PER_GOLD, WalletMath.COPPER_PER_IRON, 1L};
        Item[] items = {ModItems.DIAMOND_COIN.get(), ModItems.GOLD_COIN.get(), ModItems.IRON_COIN.get(), ModItems.COPPER_COIN.get()};
        long moved = 0L;
        for (int i = 0; i < items.length; i++) {
            long take = Math.min(coins[i], room / values[i]);
            if (take > 0L) {
                takeAll(inventory, items[i], take);
                room -= take * values[i];
                moved += take * values[i];
            }
        }
        if (moved == 0L) {
            return 0L;
        }
        Purse after = WalletMath.purseOf(Math.addExact(WalletMath.copperOf(before), moved));
        player.setData(ModAttachments.PURSE.get(), after);
        player.inventoryMenu.sendAllDataToRemote();
        return after.iron() - before.iron();
    }

    private static void takeAll(Inventory inventory, Item coin, long amount) {
        long left = amount;
        while (left > 0L) {
            int part = (int) Math.min(Integer.MAX_VALUE, left);
            CarriedItems.take(inventory, stack -> stack.is(coin), part);
            left -= part;
        }
    }

    /** "Purse: 3 gold 11 iron", for the action bar. */
    public static Component text(Player player) {
        return Component.translatable("message.mitofus.purse", MoneyText.iron(balance(player)));
    }
}
