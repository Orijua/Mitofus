package com.orijua.mitofus.feature.economy;

import com.orijua.mitofus.feature.economy.SaleSelection.Protection;
import com.orijua.mitofus.feature.equipment.ItemRating;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class SaleSelectionTest {
    private static final Set<Protection> NONE = EnumSet.noneOf(Protection.class);

    /** Every set of protections, the empty one included. */
    private static Iterable<Set<Protection>> everySet() {
        Protection[] all = Protection.values();
        return () -> java.util.stream.IntStream.range(0, 1 << all.length).mapToObj(bits -> {
            Set<Protection> set = EnumSet.noneOf(Protection.class);
            for (Protection protection : all) {
                if ((bits & 1 << protection.ordinal()) != 0) {
                    set.add(protection);
                }
            }
            return set;
        }).iterator();
    }

    @Test
    void eachMaximumMarksItsRatingAndTheOnesBelow() {
        assertEquals(8, ItemRating.values().length);
        for (ItemRating max : ItemRating.values()) {
            for (ItemRating rating : ItemRating.values()) {
                assertEquals(rating.ordinal() <= max.ordinal(), SaleSelection.marks(Optional.of(rating), NONE, max, NONE), rating + " up to " + max);
            }
        }
    }

    @Test
    void anUnknownRatingIsNeverMarked() {
        for (ItemRating max : ItemRating.values()) {
            assertFalse(SaleSelection.marks(Optional.empty(), NONE, max, EnumSet.allOf(Protection.class)));
        }
    }

    @Test
    void everyProtectionOfThePieceNeedsItsBox() {
        for (Set<Protection> piece : everySet()) {
            for (Set<Protection> ticked : everySet()) {
                boolean allTicked = piece.stream().allMatch(ticked::contains);
                assertEquals(allTicked, SaleSelection.marks(Optional.of(ItemRating.COMMON), piece, ItemRating.COMMON, ticked), piece + " with " + ticked);
            }
        }
    }

    @Test
    void theBoxesDoNotRaiseTheMaximum() {
        assertFalse(SaleSelection.marks(Optional.of(ItemRating.RARE), NONE, ItemRating.COMMON, EnumSet.allOf(Protection.class)));
    }
}
