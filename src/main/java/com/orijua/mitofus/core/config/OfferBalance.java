package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import net.minecraft.util.ExtraCodecs;
import com.orijua.mitofus.feature.equipment.ItemRating;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * The tunable numbers of the daily offer, apart from {@link Balance}. Rules take it as a parameter so they stay pure;
 * the game passes {@link #current()} (the data, see {@link BalanceData}), tests pass {@link #DEFAULT}. Every number is the mod's own
 * design.
 *
 * @param buyMultiplier    how many times its reference a piece of the daily offer costs
 * @param offerPerRank     pieces of the daily offer for each rating, from normal up to {@code offerMaxRating}
 * @param offerMaxRating   the highest rating the daily offer reaches
 * @param offerItems       the item types the daily offer draws from (equipment only; the data does not accept an empty list: to turn the offer off use {@code offerPerRank} 0; the
 *                         record itself tolerates an empty list, which gives an empty offer)
 */
public record OfferBalance(double buyMultiplier, int offerPerRank, ItemRating offerMaxRating, List<ResourceLocation> offerItems) {
    /** The most pieces per rating the offer can have (the bought-today set is sized for it). */
    public static final int MAX_OFFER_PER_RANK = 12;

    private static final List<ResourceLocation> DEFAULT_OFFER_ITEMS = defaultOfferItems();

    public static final OfferBalance DEFAULT = new OfferBalance(4.0, 6, ItemRating.RARE, DEFAULT_OFFER_ITEMS);

    private static List<ResourceLocation> defaultOfferItems() {
        List<ResourceLocation> items = new ArrayList<>();
        for (String material : List.of("wooden", "stone", "iron", "golden")) {
            for (String tool : List.of("sword", "pickaxe", "axe", "shovel")) {
                items.add(ResourceLocation.withDefaultNamespace(material + "_" + tool));
            }
        }
        for (String material : List.of("leather", "chainmail", "iron", "golden")) {
            for (String piece : List.of("helmet", "chestplate", "leggings", "boots")) {
                items.add(ResourceLocation.withDefaultNamespace(material + "_" + piece));
            }
        }
        return List.copyOf(items);
    }

    public OfferBalance {
        if (!Double.isFinite(buyMultiplier) || buyMultiplier < 1.0) {
            throw new IllegalArgumentException("buyMultiplier must be a finite number of at least 1: " + buyMultiplier);
        }
        if (offerPerRank < 0 || offerPerRank > MAX_OFFER_PER_RANK) {
            throw new IllegalArgumentException("offerPerRank must be between 0 and " + MAX_OFFER_PER_RANK + ": " + offerPerRank);
        }
        Objects.requireNonNull(offerMaxRating, "offerMaxRating");
        offerItems = List.copyOf(offerItems);
    }

    /** This balance with another daily offer (for tests). */
    public OfferBalance withOffer(int offerPerRank, ItemRating offerMaxRating, List<ResourceLocation> offerItems) {
        return new OfferBalance(buyMultiplier, offerPerRank, offerMaxRating, offerItems);
    }

    /** The shape of {@code data/mitofus/mitofus/offer/default.json}. */
    public static final Codec<OfferBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            Codec.doubleRange(1.0, 1000.0).fieldOf("buy_multiplier").forGetter(OfferBalance::buyMultiplier),
            BalanceData.whole(0, MAX_OFFER_PER_RANK).fieldOf("offer_per_rank").forGetter(OfferBalance::offerPerRank),
            ItemRating.CODEC.fieldOf("offer_max_rating").forGetter(OfferBalance::offerMaxRating),
            ExtraCodecs.nonEmptyList(ResourceLocation.CODEC.listOf()).fieldOf("offer_items").forGetter(OfferBalance::offerItems)
    ).apply(instance, OfferBalance::new)));

    /** Set only inside {@link #withOverride}; read by {@link #current()} before the data. */
    private static volatile OfferBalance override;

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded (e.g. on the title screen). */
    public static OfferBalance current() {
        if (override != null) {
            return override;
        }
        return BalanceData.current(ModDatapackRegistries.OFFER, DEFAULT);
    }

    /** For game tests: {@link #current()} returns {@code balance} while {@code action} runs, then the data again. */
    public static void withOverride(OfferBalance balance, Runnable action) {
        OfferBalance previous = override;
        override = balance;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }
}
