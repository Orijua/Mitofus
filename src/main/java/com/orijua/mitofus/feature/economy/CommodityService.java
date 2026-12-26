package com.orijua.mitofus.feature.economy;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.CommodityBalance;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.save.PreservedAttachments;
import com.orijua.mitofus.feature.notification.NotificationEvents;
import com.orijua.mitofus.feature.notification.SystemNotification.Kind;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.math.BigInteger;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Selling a plain good for exact copper, on the server: the one place that takes the units and writes {@link CommoditySales}.
 * Everything is checked before anything moves. Then the units, the money and the daily count change together: if any step fails,
 * all three go back to what they were. The three are saved in the same player file. Who may sell and where is the
 * merchant's business (npc.GeneralMerchant); the equipment has its own rules in {@link TradeService}.
 */
public final class CommodityService {
    private CommodityService() {
    }

    public enum Result { SOLD, DUPLICATE, INVALID, BLOCKED, STALE, LIMIT, NOT_ENOUGH, NO_ROOM, FAILED }

    /** What an order did; {@code units} and {@code copper} are 0 unless it sold. */
    public record Outcome(Result result, Item item, int units, long copper) {
    }

    /** The writes of a sale, in order. */
    public enum Step { TAKEN, CREDITED, COUNTED }

    /** Test seam: runs after each write, where a failure must undo the whole sale. */
    public static Consumer<Step> AFTER_STEP = step -> {
    };

    /** The quote for this player now. With an unreadable sales record nothing is left to sell. */
    public static CommodityQuote quote(ServerPlayer player) {
        CommodityBalance balance = CommodityBalance.current();
        long today = TradeRules.day(player.serverLevel().getGameTime());
        Item item = BuiltInRegistries.ITEM.getOptional(balance.item()).orElse(Items.AIR);
        boolean closed = item == Items.AIR || PreservedAttachments.unresolved(player, "commodity_sales");
        int sold = closed ? balance.dailyUnits() : player.getData(ModAttachments.COMMODITY_SALES.get()).soldOn(today);
        return new CommodityQuote(item, balance.unitCopper(), balance.dailyUnits(), sold, today);
    }

    /** Whether the stack is the plain item: a name, a loan mark or any other change to it is refused. */
    public static boolean accepts(ItemStack stack, Item item) {
        return !stack.isEmpty() && stack.is(item) && stack.getComponentsPatch().isEmpty();
    }

    /** How many units the player carries that would be accepted (see {@link CarriedItems}). */
    public static int carried(Player player, Item item) {
        return (int) CarriedItems.count(player.getInventory(), stack -> accepts(stack, item));
    }

    /** One order: {@code units} at the quote the player saw. A repeated order does nothing and stays silent. */
    public static Outcome sell(ServerPlayer player, long saleId, int units, CommodityQuote seen) {
        if (!SaleRequests.accept(player, saleId)) {
            return refused(Result.DUPLICATE, seen);
        }
        Outcome outcome = close(player, units, seen);
        if (outcome.result() == Result.SOLD) {
            NotificationEvents.send(player, Kind.TRADE, List.of(soldText(outcome)));
        }
        TradeFeedback.play(player, outcome.result() == Result.SOLD);
        return outcome;
    }

    private static Outcome close(ServerPlayer player, int units, CommodityQuote seen) {
        if (units < 1) {
            return refused(Result.INVALID, seen);
        }
        if (PreservedAttachments.blocked(player, "commodity_sales") || Wallet.frozen(player)) {
            return refused(Result.BLOCKED, seen);
        }
        CommodityQuote now = quote(player);
        if (!now.equals(seen)) {
            return refused(Result.STALE, seen);
        }
        if (units > now.remaining()) {
            return refused(Result.LIMIT, seen);
        }
        if (carried(player, now.item()) < units) {
            return refused(Result.NOT_ENOUGH, seen);
        }
        long copper = now.payout(units);
        // Asked with the units still in the bag: a slot that the sale itself would free is not counted as room.
        if (!Wallet.canAddCopper(player, copper)) {
            return refused(Result.NO_ROOM, seen);
        }
        return commit(player, now, units, copper) ? new Outcome(Result.SOLD, now.item(), units, copper) : refused(Result.FAILED, seen);
    }

    private static Outcome refused(Result result, CommodityQuote seen) {
        return new Outcome(result, seen.item(), 0, 0L);
    }

    /** Takes the units, credits the copper and counts them; all of it or none. */
    private static boolean commit(ServerPlayer player, CommodityQuote quote, int units, long copper) {
        Inventory inventory = player.getInventory();
        List<ItemStack> items = inventory.items.stream().map(ItemStack::copy).toList();
        List<ItemStack> offhand = inventory.offhand.stream().map(ItemStack::copy).toList();
        Purse purse = Wallet.purse(player);
        CommoditySales sales = player.getData(ModAttachments.COMMODITY_SALES.get());
        BigInteger owed = Wallet.exactCopper(player).add(BigInteger.valueOf(copper));
        try {
            CarriedItems.take(inventory, stack -> accepts(stack, quote.item()), units);
            AFTER_STEP.accept(Step.TAKEN);
            if (!Wallet.addCopper(player, copper) || !Wallet.exactCopper(player).equals(owed)) {
                throw new IllegalStateException("the copper was not credited in full");
            }
            AFTER_STEP.accept(Step.CREDITED);
            player.setData(ModAttachments.COMMODITY_SALES.get(), sales.add(quote.day(), units));
            AFTER_STEP.accept(Step.COUNTED);
            return true;
        } catch (RuntimeException e) {
            for (int i = 0; i < items.size(); i++) {
                inventory.items.set(i, items.get(i));
            }
            for (int i = 0; i < offhand.size(); i++) {
                inventory.offhand.set(i, offhand.get(i));
            }
            player.setData(ModAttachments.PURSE.get(), purse);
            player.setData(ModAttachments.COMMODITY_SALES.get(), sales);
            Mitofus.LOGGER.error("A sale of {} x {} by {} failed and was undone", units, quote.item(), player.getGameProfile().getName(), e);
            return false;
        }
    }

    private static Component soldText(Outcome outcome) {
        return Component.translatable("notification.mitofus.trade.sold_units", outcome.units(),
                outcome.item().getDescription(), MoneyText.copper(outcome.copper()));
    }

    /** What the merchant's window says after an order; empty for a repeated one. */
    public static Optional<Component> message(Outcome outcome) {
        return switch (outcome.result()) {
            case SOLD -> Optional.of(soldText(outcome));
            case DUPLICATE -> Optional.empty();
            case INVALID, STALE -> Optional.of(Component.translatable("message.mitofus.commodity.stale"));
            case BLOCKED -> Optional.of(Component.translatable("message.mitofus.save.blocked"));
            case LIMIT -> Optional.of(Component.translatable("message.mitofus.commodity.limit"));
            case NOT_ENOUGH -> Optional.of(Component.translatable("message.mitofus.commodity.not_enough"));
            case NO_ROOM -> Optional.of(Component.translatable("message.mitofus.commodity.no_room"));
            case FAILED -> Optional.of(Component.translatable("message.mitofus.trade_failed"));
        };
    }
}
