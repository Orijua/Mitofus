package com.orijua.mitofus.feature.economy;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.config.TradeBalance;
import com.orijua.mitofus.core.registry.ModDataComponents;
import com.orijua.mitofus.core.registry.ModItems;
import com.orijua.mitofus.feature.equipment.AppraisalService;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.equipment.Makers;
import com.orijua.mitofus.feature.equipment.SignatureDefinition;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * "Select by quality" in the Trade tab: which pieces it marks and whether an order prepared with it may still be sent.
 * It only chooses; what can be sold, at what price and the sale itself stay in {@link TradeGoods} and {@link TradeService}.
 * It touches no client class.
 */
public final class SaleSelection {
    /** Why a piece is left out unless the player ticks the box of each one it has. */
    public enum Protection {
        NAMED("named"),
        ENCHANTED("enchanted"),
        ENHANCED("enhanced"),
        HELD("held");

        private final String key;

        Protection(String key) {
            this.key = key;
        }

        /** The text of its box. */
        public String langKey() {
            return "screen.mitofus.trade.quality.include." + key;
        }

        /** Its line in the confirmation, with the number of pieces. */
        public String countLangKey() {
            return "screen.mitofus.trade.quality.count." + key;
        }
    }

    private SaleSelection() {
    }

    /** The rule: a known rating up to {@code max}, and every protection of the piece among the ticked ones. */
    public static boolean marks(Optional<ItemRating> known, Set<Protection> protections, ItemRating max, Set<Protection> included) {
        return known.isPresent() && known.get().ordinal() <= max.ordinal() && included.containsAll(protections);
    }

    /** The rating of a piece that can be sold and is appraised in full; empty for any other, whatever it hides. */
    public static Optional<ItemRating> knownRating(ItemStack stack) {
        if (stack.isEmpty() || TradeGoods.refusal(stack).isPresent() || stack.has(ModDataComponents.APPRAISAL)) {
            return Optional.empty();
        }
        return AppraisalService.visibleRating(stack);
    }

    /** What protects {@code stack}; {@code held}: it is the one in the main hand. Rolled options protect nothing. */
    public static Set<Protection> protections(ItemStack stack, boolean held) {
        Set<Protection> found = EnumSet.noneOf(Protection.class);
        if (isNamed(stack)) {
            found.add(Protection.NAMED);
        }
        if (stack.isEnchanted()) {
            found.add(Protection.ENCHANTED);
        }
        if (stack.getOrDefault(ModDataComponents.ENHANCEMENT, 0) > 0) {
            found.add(Protection.ENHANCED);
        }
        if (held) {
            found.add(Protection.HELD);
        }
        return found;
    }

    /**
     * A named piece: renamed by a player (the name the mod writes is ITEM_NAME, so it does not count), with a signature, signed
     * by a known maker, or any piece of this mod that is not plain smith or tailor work. So a named piece with no
     * signature of its own (the Leather Adarga, Durandarte), or one added later, is protected without being listed.
     */
    private static boolean isNamed(ItemStack stack) {
        ResourceLocation maker = stack.get(ModDataComponents.MAKER);
        return stack.has(DataComponents.CUSTOM_NAME)
                || SignatureDefinition.of(stack.getItem()).isPresent()
                || (maker != null && !maker.equals(Makers.COMMON_SMITH))
                || (BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace().equals(Mitofus.MODID) && !isPlainWork(stack.getItem()));
    }

    private static boolean isPlainWork(Item item) {
        return item == ModItems.WOLFRAM_SWORD.get() || item == ModItems.CLOTH_TUNIC.get()
                || item == ModItems.IRON_SMITHING_HAMMER.get() || item == ModItems.WOLFRAM_SMITHING_HAMMER.get()
                || item == ModItems.MITHRIL_SMITHING_HAMMER.get();
    }

    /** Copies of the pieces the rule marks, by slot. Reads the inventory and changes nothing. */
    public static TreeMap<Integer, ItemStack> select(Inventory inventory, ItemRating max, Set<Protection> included) {
        TreeMap<Integer, ItemStack> marked = new TreeMap<>();
        for (int slot : TradeGoods.sellableSlots(inventory)) {
            ItemStack stack = inventory.getItem(slot);
            if (marks(knownRating(stack), protections(stack, slot == inventory.selected), max, included)) {
                marked.put(slot, stack.copy());
            }
        }
        return marked;
    }

    /**
     * An order as the confirmation shows it: the pieces with their prices, and how many have each protection (a piece with two
     * counts in both). {@code held}: the slot of the marked piece in the main hand, -1 if none of them is.
     */
    public record Order(List<TradeSellPayload.Entry> entries, Map<Protection, Integer> protectedPieces, int held, TradeBalance balance) {
        public Order {
            entries = List.copyOf(entries);
            protectedPieces = Map.copyOf(protectedPieces);
        }

        /** The order of the {@code marked} pieces at today's prices; every one must be sellable. */
        public static Order of(SortedMap<Integer, ItemStack> marked, Inventory inventory, TradeSaturation saturation, long today,
                               TradeBalance balance) {
            long[] prices = TradeGoods.salePrices(new ArrayList<>(marked.values()), saturation, today, balance);
            List<TradeSellPayload.Entry> entries = new ArrayList<>();
            Map<Protection, Integer> counts = new EnumMap<>(Protection.class);
            for (Map.Entry<Integer, ItemStack> piece : marked.entrySet()) {
                entries.add(new TradeSellPayload.Entry(piece.getKey(), piece.getValue().copy(), prices[entries.size()]));
                for (Protection protection : protections(piece.getValue(), piece.getKey() == inventory.selected)) {
                    counts.merge(protection, 1, Integer::sum);
                }
            }
            return new Order(entries, counts, marked.containsKey(inventory.selected) ? inventory.selected : -1, balance);
        }

        public long total() {
            return entries.stream().mapToLong(TradeSellPayload.Entry::expectedPrice).sum();
        }

        /** Whether some piece is counted under more than one protection. */
        public boolean countsOverlap() {
            return entries.stream().anyMatch(entry -> protections(entry.expected(), entry.slot() == held).size() > 1);
        }

        /**
         * Whether everything the player read is still so: each piece in its slot and sellable, each price, the trade numbers and
         * the protected pieces. If not, nothing may be sent.
         */
        public boolean stillTrue(Inventory inventory, TradeSaturation saturation, long today, TradeBalance now) {
            TreeMap<Integer, ItemStack> pieces = new TreeMap<>();
            for (TradeSellPayload.Entry entry : entries) {
                ItemStack stack = inventory.getItem(entry.slot());
                if (stack.isEmpty() || TradeGoods.refusal(stack).isPresent() || !ItemStack.matches(stack, entry.expected())) {
                    return false;
                }
                pieces.put(entry.slot(), stack);
            }
            Order current = of(pieces, inventory, saturation, today, now);
            if (!balance.equals(now) || held != current.held || !protectedPieces.equals(current.protectedPieces)) {
                return false;
            }
            for (int i = 0; i < entries.size(); i++) {
                if (entries.get(i).expectedPrice() != current.entries.get(i).expectedPrice()) {
                    return false;
                }
            }
            return true;
        }
    }
}
