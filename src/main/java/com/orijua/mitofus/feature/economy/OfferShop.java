package com.orijua.mitofus.feature.economy;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.OfferBalance;
import com.orijua.mitofus.core.config.TradeBalance;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.equipment.AppraisalService;
import com.orijua.mitofus.feature.equipment.EquipmentService;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.equipment.option.ItemOptionDefinition;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The daily offer of rated equipment in the shop tab, paid with the coins of the purse. The piece goes straight into the
 * inventory of the world the player is in. Everything is decided here, in the server: the client says what it saw and the
 * checks come before anything moves. The coins are charged first and the piece delivered after, so a failure can lose
 * money but never duplicate value. All of it is the mod's own design.
 *
 * <p>The offer is a pure function of (game day, rating, position): every player sees the same pieces and nothing is
 * saved; what a player already bought today is the {@code offer_bought} attachment, outside the vault.
 */
public final class OfferShop {
    /** Item ids already warned about (unknown or not equipment): the warning is logged once, not at every state. */
    private static final Set<String> WARNED_ITEMS = ConcurrentHashMap.newKeySet();

    private OfferShop() {
    }

    public enum Result { OK, STALE, NOT_ENOUGH, NO_ROOM, SOLD_OUT }

    /** The {@code price} charged (in iron) and the piece {@code bought}. */
    public record Outcome(Result result, long price, ItemStack bought) {
        static Outcome of(Result result) {
            return new Outcome(result, 0L, ItemStack.EMPTY);
        }
    }

    /** The message for the player after an attempt; empty when there is nothing to say. */
    public static Optional<Component> message(Outcome outcome) {
        return switch (outcome.result()) {
            case OK -> Optional.of(Component.translatable("message.mitofus.shop.bought_piece", outcome.bought().getHoverName(),
                    MoneyText.iron(outcome.price())));
            case STALE -> Optional.of(Component.translatable("message.mitofus.shop.stale"));
            case NOT_ENOUGH -> Optional.of(Component.translatable("message.mitofus.shop.not_enough"));
            case NO_ROOM -> Optional.of(Component.translatable("message.mitofus.shop.no_room"));
            case SOLD_OUT -> Optional.of(Component.translatable("message.mitofus.shop.sold_out"));
        };
    }

    // ---- The offer ----

    /**
     * Today's offer, in position order: the first {@code offerPerRank} pieces are normal, the next ones rare, and so on up to
     * {@code offerMaxRating}. Each piece takes its type, rating options and price from its own seed, so the same day gives the
     * same offer to everyone. Types that are unknown or not equipment are left out (warned once); with none left, or with
     * {@code offerPerRank} 0, the offer is empty.
     */
    public static List<OfferEntry> offer(Level level, long day, OfferBalance balance, TradeBalance trade) {
        List<Item> items = offerTypes(balance);
        int perRank = balance.offerPerRank();
        if (items.isEmpty() || perRank == 0) {
            return List.of();
        }
        int size = OfferRules.size(perRank, balance.offerMaxRating());
        List<Definitions.Entry<ItemOptionDefinition>> all = EquipmentService.itemOptions(level);
        List<OfferEntry> offer = new ArrayList<>(size);
        for (int position = 0; position < size; position++) {
            offerEntry(position, items, balance, trade, day, all).ifPresent(offer::add);
        }
        return List.copyOf(offer);
    }

    /**
     * The piece at {@code position} of today's offer, built alone: same seed as in the whole offer, so it is the same piece.
     * Empty when there are no valid types, {@code offerPerRank} is 0 or the position is outside the offer.
     */
    public static Optional<OfferEntry> offerEntry(Level level, long day, int position, OfferBalance balance, TradeBalance trade) {
        return offerEntry(position, offerTypes(balance), balance, trade, day, EquipmentService.itemOptions(level));
    }

    private static Optional<OfferEntry> offerEntry(int position, List<Item> items, OfferBalance balance, TradeBalance trade,
                                                   long day, List<Definitions.Entry<ItemOptionDefinition>> all) {
        int perRank = balance.offerPerRank();
        if (items.isEmpty() || perRank == 0 || position < 0 || position >= OfferRules.size(perRank, balance.offerMaxRating())) {
            return Optional.empty();
        }
        ItemRating rating = OfferRules.ratingAt(position, perRank);
        RandomSource random = new XoroshiroRandomSource(OfferRules.seed(day, rating, position));
        ItemStack stack = new ItemStack(items.get(random.nextInt(items.size())));
        EquipmentService.rateAs(stack, rating, random, all);
        // The price is the real one; the piece is then marked unappraised with the next number of the same seeded random, so the
        // piece rebuilt at purchase is identical.
        long price = OfferRules.price(TradeGoods.trueReferenceValue(stack, trade), balance.buyMultiplier(), Money.IRON_PER_GOLD);
        AppraisalService.markUnappraised(stack, random);
        return Optional.of(new OfferEntry(position, stack, price));
    }

    /** The configured offer types that exist and are equipment, in config order (the others are warned once). */
    private static List<Item> offerTypes(OfferBalance balance) {
        List<Item> items = new ArrayList<>();
        for (ResourceLocation id : balance.offerItems()) {
            Optional<Item> item = BuiltInRegistries.ITEM.getOptional(id);
            if (item.isEmpty() || !EquipmentService.isEquipment(new ItemStack(item.get()))) {
                if (WARNED_ITEMS.add(id.toString())) {
                    Mitofus.LOGGER.warn("The offer item {} is unknown or is not equipment; it is left out of the offer", id);
                }
                continue;
            }
            items.add(item.get());
        }
        return items;
    }

    // ---- Buying a piece of the offer ----

    /** How many of the main slots (0 to 35) of the inventory are free. */
    public static int freeSlots(Inventory inventory) {
        int free = 0;
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            if (inventory.items.get(slot).isEmpty()) {
                free++;
            }
        }
        return free;
    }

    /** The order of the shop tab: what the player saw, checked against the offer the server rebuilds. */
    public static Outcome buyOffer(ServerPlayer player, OfferBuyPayload payload) {
        Outcome outcome = buyOffer(player, payload.position(), payload.seen(), payload.seenPrice(), OfferService.today(player),
                OfferBalance.current(), TradeBalance.current());
        TradeFeedback.play(player, outcome.result() == Result.OK);
        return outcome;
    }

    /**
     * Buys the piece at {@code position} of the offer of {@code today}. The server regenerates the offer: the position must
     * exist and the piece and price must be the ones the player saw (else STALE).
     */
    public static Outcome buyOffer(ServerPlayer player, int position, ItemStack seen, long seenPrice, long today,
                                   OfferBalance balance, TradeBalance trade) {
        Optional<OfferEntry> found = offerEntry(player.level(), today, position, balance, trade);
        if (found.isEmpty()) {
            return Outcome.of(Result.STALE);
        }
        OfferEntry entry = found.get();
        if (seen.isEmpty() || !ItemStack.matches(entry.stack(), seen) || entry.price() != seenPrice) {
            return Outcome.of(Result.STALE);
        }
        if (player.getData(ModAttachments.OFFER_BOUGHT.get()).has(position, today)) {
            return Outcome.of(Result.SOLD_OUT);
        }
        if (freeSlots(player.getInventory()) == 0) {
            return Outcome.of(Result.NO_ROOM);
        }
        if (Wallet.frozen(player) || !Wallet.canAfford(player, entry.price())) {
            return Outcome.of(Result.NOT_ENOUGH);
        }
        // The coins, the mark and then the piece, in that order.
        if (!Wallet.pay(player, entry.price())) {
            return Outcome.of(Result.NOT_ENOUGH);
        }
        player.setData(ModAttachments.OFFER_BOUGHT.get(), player.getData(ModAttachments.OFFER_BOUGHT.get()).with(position, today));
        ItemStack piece = entry.stack().copy();
        if (!player.getInventory().add(piece)) {
            player.drop(piece, false);
        }
        player.containerMenu.broadcastChanges();
        return new Outcome(Result.OK, entry.price(), entry.stack().copy());
    }
}
