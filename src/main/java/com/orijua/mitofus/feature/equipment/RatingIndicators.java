package com.orijua.mitofus.feature.equipment;

import com.orijua.mitofus.Mitofus;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * Which slot frame, aura and light show the rating of a piece of equipment. Only a rating the player may see counts, so an
 * unappraised piece gives nothing away. It touches no client class, so a test can ask on the server; the drawing is in
 * {@code equipment.client}.
 */
public final class RatingIndicators {
    /** The lowest rating with a slot frame, and the lowest one with its own aura, which replaces the enchantment glint. */
    public static final ItemRating FIRST_FRAME = ItemRating.RARE;
    public static final ItemRating FIRST_AURA = ItemRating.EPIC;
    /** The lowest rating whose pieces also gleam without being enchanted. */
    public static final ItemRating FIRST_GLEAM = ItemRating.LEGENDARY;

    private RatingIndicators() {
    }

    /** The GUI sprite of the frame around this piece's slot, or empty for no frame. */
    public static Optional<ResourceLocation> frame(ItemStack stack) {
        return shownRating(stack).flatMap(RatingIndicators::frame);
    }

    /** The rating whose aura this piece shows, or empty when it keeps the vanilla look, enchantment glint included. */
    public static Optional<ItemRating> aura(ItemStack stack) {
        return shownRating(stack).filter(RatingIndicators::hasAura);
    }

    static Optional<ResourceLocation> frame(ItemRating rating) {
        return rating.compareTo(FIRST_FRAME) < 0 ? Optional.empty()
                : Optional.of(Mitofus.id("rating/" + rating.getSerializedName()));
    }

    public static boolean hasAura(ItemRating rating) {
        return rating.compareTo(FIRST_AURA) >= 0;
    }

    /**
     * The band of light that crosses an item now and then. An enchanted piece has two that cross each other at any rating with
     * an aura, so it still reads as enchanted; the others gleam only from {@link #FIRST_GLEAM}.
     */
    public static Optional<ResourceLocation> gleam(ItemRating rating, boolean enchanted) {
        return hasAura(rating) && (enchanted || rating.compareTo(FIRST_GLEAM) >= 0) ? light("gleam", rating, enchanted) : Optional.empty();
    }

    /** The thin line of light that runs over worn armor, which has no aura; two lines when it is enchanted. */
    public static Optional<ResourceLocation> wave(ItemRating rating, boolean enchanted) {
        return hasAura(rating) ? light("wave", rating, enchanted) : Optional.empty();
    }

    private static Optional<ResourceLocation> light(String kind, ItemRating rating, boolean enchanted) {
        return Optional.of(Mitofus.id("textures/misc/" + kind + "_" + rating.getSerializedName() + (enchanted ? "_enchanted" : "") + ".png"));
    }

    private static Optional<ItemRating> shownRating(ItemStack stack) {
        return EquipmentService.isEquipment(stack) ? AppraisalService.visibleRating(stack) : Optional.empty();
    }
}
