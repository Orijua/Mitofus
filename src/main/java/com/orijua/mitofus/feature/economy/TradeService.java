package com.orijua.mitofus.feature.economy;

import com.orijua.mitofus.core.config.ApprenticeBalance;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.TradeBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.notification.NotificationEvents;
import com.orijua.mitofus.feature.notification.SystemNotification.Kind;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;

/**
 * Selling equipment for gold: the only place that writes the trade saturation and takes the pieces. Everything
 * is decided here, in the server: the client only says which slots, and which piece at which price it saw. Checks come
 * before anything moves (including that the piece and the price are the ones the player saw, and that the price can be
 * paid). The piece goes first and the payment is ONE credit, all or nothing: if it fails before crediting anything the
 * piece goes back without overwriting anything; if it fails after the money reached the player (the real balance says so)
 * the piece is NOT returned, giving it back would duplicate value, and the sale is counted. Each order carries an id the
 * server validates and remembers ({@link SaleRequests}), so a replayed packet, however old, sells nothing twice. Only {@link RuntimeException} is caught, as before: an {@link Error} brings the server thread
 * down anyway.
 */
public final class TradeService {
    private TradeService() {
    }

    public enum Result { SOLD, INVALID_SLOT, EMPTY, REFUSED, STALE, FAILED, DUPLICATE }

    public record Outcome(Result result, Optional<TradeRules.Refusal> refusal, long paid) {
        static Outcome of(Result result) {
            return new Outcome(result, Optional.empty(), 0L);
        }
    }

    /** The piece and the price the player saw when he decided; the sale only goes through if both still hold. */
    public record Expected(ItemStack stack, long price) {
    }

    /**
     * What a batch did: {@code sold} = pieces that left the inventory (including a piece whose payment failed halfway),
     * {@code paid} = iron really delivered, {@code skipped} = pieces that stay (stale, refused, empty slot),
     * {@code failed} = pieces whose payment failed (total or partial), and the first result that was not a plain sale
     * (SOLD if every piece sold).
     */
    public record Batch(int sold, long paid, int skipped, int failed, Result first) {
    }

    /**
     * How the payment of one piece reaches the player; a seam so a test can make it fail. It is called once per piece:
     * it delivers the whole amount or throws (the caller checks what really arrived).
     */
    @FunctionalInterface
    public interface Payout {
        void give(ServerPlayer player, long amount);
    }

    public static TradeSaturation saturation(Player player) {
        return player.getData(ModAttachments.TRADE_SATURATION.get());
    }

    /** The message for the player after a sale attempt; empty when the notification already says it. */
    public static Optional<Component> message(Outcome outcome) {
        return switch (outcome.result()) {
            case SOLD, DUPLICATE -> Optional.empty();
            case REFUSED -> outcome.refusal().map(refusal ->
                    (Component) Component.translatable("message.mitofus.trade_refused", refusal.message()));
            case EMPTY, INVALID_SLOT, STALE -> Optional.of(Component.translatable("message.mitofus.trade_stale"));
            case FAILED -> Optional.of(Component.translatable("message.mitofus.trade_failed"));
        };
    }

    /** The message for the player after a batch; empty when the notification already says it. */
    public static Optional<Component> message(Batch batch) {
        if (batch.first() == Result.DUPLICATE) {
            return Optional.empty();
        }
        if (batch.first() == Result.INVALID_SLOT && batch.sold() == 0) {
            return Optional.of(Component.translatable("message.mitofus.trade_stale"));
        }
        if (batch.failed() > 0) {
            return Optional.of(Component.translatable("message.mitofus.trade_failed"));
        }
        if (batch.skipped() > 0) {
            return Optional.of(Component.translatable("message.mitofus.trade_skipped", batch.skipped()));
        }
        return Optional.empty();
    }

    /** The order of the Trade tab: one batch. Today is the server clock; each piece and price must be the ones the player saw. */
    public static Batch sell(ServerPlayer player, TradeSellPayload payload) {
        if (!SaleRequests.accept(player, payload.saleId())) {
            // A zero id or one already seen: a replayed or forged order. Nothing moves and nothing is said (the first one did).
            return new Batch(0, 0L, payload.entries().size(), 0, Result.DUPLICATE);
        }
        Batch batch = sellAll(player, payload.entries(), TradeRules.day(player.serverLevel().getGameTime()), TradeService::give);
        TradeFeedback.play(player, batch.sold() > 0);
        return batch;
    }

    /**
     * Sells the pieces of the batch in order, each as {@link #sellOne}. A bad batch (a repeated or out of
     * range slot, too many entries) is refused whole before anything moves; later a piece that went stale or cannot be paid
     * is just skipped. One notification and one inventory update for the whole batch.
     */
    public static Batch sellAll(ServerPlayer player, List<TradeSellPayload.Entry> entries, long today, Payout payout) {
        if (!TradeRules.validBatch(entries.stream().map(TradeSellPayload.Entry::slot).toList(), Inventory.INVENTORY_SIZE)) {
            return new Batch(0, 0L, entries.size(), 0, Result.INVALID_SLOT);
        }
        int sold = 0;
        int skipped = 0;
        int failed = 0;
        long paid = 0L;
        Result first = null;
        Component lastName = Component.empty();
        for (TradeSellPayload.Entry entry : entries) {
            Component name = player.getInventory().getItem(entry.slot()).getHoverName();
            Outcome outcome = sellOne(player, entry.slot(), today, new Expected(entry.expected(), entry.expectedPrice()), payout);
            if (outcome.result() == Result.SOLD) {
                sold++;
                paid += outcome.paid();
                lastName = name;
            } else {
                if (outcome.result() == Result.FAILED) {
                    failed++;
                    if (outcome.paid() > 0L) {
                        sold++;
                        paid += outcome.paid();
                        lastName = name;
                    }
                } else {
                    skipped++;
                }
                if (first == null) {
                    first = outcome.result();
                }
            }
        }
        if (sold == 1) {
            NotificationEvents.send(player, Kind.TRADE, List.of(Component.translatable("notification.mitofus.trade.sold", lastName, MoneyText.iron(paid))));
        } else if (sold > 1) {
            NotificationEvents.send(player, Kind.TRADE, List.of(Component.translatable("notification.mitofus.trade.sold_many", sold, MoneyText.iron(paid))));
        }
        player.containerMenu.broadcastChanges();
        return new Batch(sold, paid, skipped, failed, first == null ? Result.SOLD : first);
    }

    public static Outcome sell(ServerPlayer player, int slot) {
        return sell(player, slot, TradeRules.day(player.serverLevel().getGameTime()));
    }

    public static Outcome sell(ServerPlayer player, int slot, long today) {
        return sell(player, slot, today, TradeService::give);
    }

    /** Without the piece and price the player saw: only for tests and commands. */
    public static Outcome sell(ServerPlayer player, int slot, long today, Payout payout) {
        return sell(player, slot, today, null, payout);
    }

    /** With the piece and price the player saw and the real payment. */
    public static Outcome sell(ServerPlayer player, int slot, long today, Expected expected) {
        return sell(player, slot, today, expected, TradeService::give);
    }

    /** One piece with its own notification and inventory update. */
    public static Outcome sell(ServerPlayer player, int slot, long today, @Nullable Expected expected, Payout payout) {
        Component name = slot >= 0 && slot < Inventory.INVENTORY_SIZE ? player.getInventory().getItem(slot).getHoverName() : Component.empty();
        Outcome outcome = sellOne(player, slot, today, expected, payout);
        if (outcome.result() == Result.SOLD || (outcome.result() == Result.FAILED && outcome.paid() > 0L)) {
            NotificationEvents.send(player, Kind.TRADE, List.of(Component.translatable("notification.mitofus.trade.sold", name, MoneyText.iron(outcome.paid()))));
        }
        player.containerMenu.broadcastChanges();
        return outcome;
    }

    /** One piece, no notification and no inventory update: the caller does them once. */
    private static Outcome sellOne(ServerPlayer player, int slot, long today, @Nullable Expected expected, Payout payout) {
        Inventory inventory = player.getInventory();
        if (slot < 0 || slot >= Inventory.INVENTORY_SIZE) {
            return Outcome.of(Result.INVALID_SLOT);
        }
        ItemStack stack = inventory.getItem(slot);
        if (stack.isEmpty()) {
            return Outcome.of(Result.EMPTY);
        }
        if (expected != null && !ItemStack.matches(stack, expected.stack())) {
            return Outcome.of(Result.STALE);
        }
        if (Wallet.frozen(player)) {
            // Before anything moves: the piece is not taken for a payment that cannot be credited.
            return Outcome.of(Result.FAILED);
        }
        Optional<TradeRules.Refusal> refusal = TradeGoods.refusal(stack);
        if (refusal.isPresent()) {
            return new Outcome(Result.REFUSED, refusal, 0L);
        }
        TradeBalance balance = TradeBalance.current();
        TradeKey key = TradeGoods.key(stack);
        TradeSaturation saturation = saturation(player);
        long price = TradeGoods.price(stack, saturation, today, balance);
        if (expected != null && price != expected.price()) {
            return Outcome.of(Result.STALE);
        }
        // Checked before anything moves: a price must be at least 1 and a sale cannot pay above the cap.
        if (!TradeRules.payableIron(price, balance)) {
            return Outcome.of(Result.FAILED);
        }
        if (!Wallet.canAdd(player, price)) {
            // The purse is full and the surplus has nowhere to go: refused before the piece is taken.
            return Outcome.of(Result.FAILED);
        }
        boolean apprentice = TradeGoods.apprenticeMade(stack);
        if (apprentice && !player.getData(ModAttachments.APPRENTICE_SALES).fits(today, price, apprenticeCapIron(player))) {
            // His master's daily limit for apprentice pieces (#113): refused before anything moves.
            return new Outcome(Result.REFUSED, Optional.of(TradeRules.Refusal.APPRENTICE_LIMIT), 0L);
        }
        java.math.BigInteger before = Wallet.exactCopper(player);
        ItemStack removed = stack.copy();
        inventory.setItem(slot, ItemStack.EMPTY);
        try {
            payout.give(player, price);
        } catch (RuntimeException e) {
            // What the player really has decides, not the exception: the credit may have landed before the failure.
            long delivered = deliveredIron(before, Wallet.exactCopper(player));
            if (delivered <= 0L) {
                giveBack(player, slot, removed);
                Mitofus.LOGGER.error("The sale of {} failed before paying anything; the piece goes back", player.getGameProfile().getName(), e);
                return Outcome.of(Result.FAILED);
            }
            player.setData(ModAttachments.TRADE_SATURATION.get(), saturation.recordSale(key, today, balance));
            recordApprenticeSale(player, apprentice, today, Math.min(delivered, price));
            if (delivered >= price) {
                Mitofus.LOGGER.error("The sale of {} failed after the credit ({} paid); the sale stands and the piece is not returned",
                        player.getGameProfile().getName(), price, e);
                return new Outcome(Result.SOLD, Optional.empty(), price);
            }
            Mitofus.LOGGER.error("The sale of {} failed halfway: {} of {} paid, {} missing; the piece is not returned",
                    player.getGameProfile().getName(), delivered, price, price - delivered, e);
            return new Outcome(Result.FAILED, Optional.empty(), delivered);
        }
        player.setData(ModAttachments.TRADE_SATURATION.get(), saturation.recordSale(key, today, balance));
        recordApprenticeSale(player, apprentice, today, price);
        return new Outcome(Result.SOLD, Optional.empty(), price);
    }

    /** The limit in iron for today's apprentice pieces: the daily cap per apprentice, times the apprentices hired (at least one). */
    public static long apprenticeCapIron(Player player) {
        return ApprenticeBalance.current().saleCapGold(player.getData(ModAttachments.APPRENTICES).size()) * Money.IRON_PER_GOLD;
    }

    private static void recordApprenticeSale(ServerPlayer player, boolean apprentice, long today, long paid) {
        if (apprentice && paid > 0) {
            player.setData(ModAttachments.APPRENTICE_SALES, player.getData(ModAttachments.APPRENTICE_SALES).add(today, paid));
        }
    }

    /** Whole iron the player gained between two exact readings of their copper (0 if it did not grow; no range limit). */
    private static long deliveredIron(java.math.BigInteger before, java.math.BigInteger after) {
        java.math.BigInteger gained = after.subtract(before);
        if (gained.signum() <= 0) {
            return 0L;
        }
        java.math.BigInteger iron = gained.divide(java.math.BigInteger.valueOf(WalletMath.COPPER_PER_IRON));
        return iron.bitLength() < 64 ? iron.longValue() : Long.MAX_VALUE;
    }

    /** Puts the piece back in its slot only if empty; otherwise in the inventory, and what does not fit on the ground. Never overwrites. */
    private static void giveBack(ServerPlayer player, int slot, ItemStack piece) {
        Inventory inventory = player.getInventory();
        if (inventory.getItem(slot).isEmpty()) {
            inventory.setItem(slot, piece);
            return;
        }
        inventory.add(piece);
        if (!piece.isEmpty()) {
            player.drop(piece, false);
        }
    }

    /** The whole payment of a piece, an amount in iron: goes into the player's purse (a balance; no coin items, nothing to drop). */
    public static void give(ServerPlayer player, long amount) {
        if (!Wallet.add(player, amount)) {
            // The sale's failure path returns the piece (nothing was paid yet) or reports what was paid.
            throw new IllegalStateException("The purse is frozen: the payment cannot be credited");
        }
    }
}
