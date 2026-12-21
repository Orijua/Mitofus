package com.orijua.mitofus.feature.equipment;

import com.orijua.mitofus.Mitofus;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * Which slot frame and which glint show the rating of a piece of equipment. Only a rating the player may see counts, so an
 * unappraised piece gives nothing away. It touches no client class, so a test can ask on the server; the drawing is in
 * {@code equipment.client}.
 */
public final class RatingIndicators {
    /** The lowest rating with a slot frame, and the lowest one whose own glint replaces the enchantment glint. */
    public static final ItemRating FIRST_FRAME = ItemRating.RARE;
    public static final ItemRating FIRST_GLINT = ItemRating.EPIC;

    private RatingIndicators() {
    }

    /** The GUI sprite of the frame around this piece's slot, or empty for no frame. */
    public static Optional<ResourceLocation> frame(ItemStack stack) {
        return shownRating(stack).flatMap(RatingIndicators::frame);
    }

    /** The texture of this piece's own glint, or empty when the vanilla rule for the enchantment glint applies. */
    public static Optional<ResourceLocation> glint(ItemStack stack) {
        return shownRating(stack).flatMap(rating -> glint(rating, stack.hasFoil()));
    }

    static Optional<ResourceLocation> frame(ItemRating rating) {
        return rating.compareTo(FIRST_FRAME) < 0 ? Optional.empty()
                : Optional.of(Mitofus.id("rating/" + rating.getSerializedName()));
    }

    /** {@code enchanted}: whether vanilla would draw the enchantment glint; that version adds crossing streaks. */
    public static Optional<ResourceLocation> glint(ItemRating rating, boolean enchanted) {
        return rating.compareTo(FIRST_GLINT) < 0 ? Optional.empty()
                : Optional.of(Mitofus.id("textures/misc/glint_" + rating.getSerializedName() + (enchanted ? "_enchanted" : "") + ".png"));
    }

    private static Optional<ItemRating> shownRating(ItemStack stack) {
        return EquipmentService.isEquipment(stack) ? AppraisalService.visibleRating(stack) : Optional.empty();
    }
}
