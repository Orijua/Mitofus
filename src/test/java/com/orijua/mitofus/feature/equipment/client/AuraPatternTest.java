package com.orijua.mitofus.feature.equipment.client;

import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.equipment.RatingIndicators;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Arrays;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuraPatternTest {
    private static final int SIZE = AuraPattern.SIZE;
    /** A square in the middle, and an item that fills its whole texture. */
    private static final int[] SQUARE = AuraPattern.rings((x, y) -> x >= 10 && x < 20 && y >= 10 && y < 20);
    private static final int[] WHOLE = AuraPattern.rings((x, y) -> true);

    @Test
    void ringsCountStepsFromTheItem() {
        int left = (15 + AuraPattern.BORDER) * SIZE + 10 + AuraPattern.BORDER;
        for (int step = 0; step <= 4; step++) {
            assertEquals(step, SQUARE[left - step]);
        }
        assertTrue(SQUARE[left - 5] > 4, "beyond the reach");
    }

    @ParameterizedTest
    @EnumSource(value = ItemRating.class, names = {"COMMON", "RARE"}, mode = EnumSource.Mode.EXCLUDE)
    void theAuraKeepsItsShapeAtAnyMoment(ItemRating rating) {
        for (int[] rings : new int[][]{SQUARE, WHOLE}) {
            for (int step = 0; step < 200; step++) {
                int[] picture = AuraPattern.paint(rings, rating, step);
                for (int i = 0; i < picture.length; i++) {
                    int alpha = picture[i] >>> 24;
                    assertTrue(Set.of(0, 0x40, 0x80, 0xC0, 0xFF).contains(alpha), "stepped alpha");
                    assertTrue(rings[i] != 1 || alpha > 0, "the line around the item is never broken");
                    boolean stars = rating.compareTo(RatingIndicators.FIRST_GLEAM) >= 0;
                    assertTrue(rings[i] != 0 || alpha == 0 || stars, "only stars may touch the item");
                }
            }
        }
    }

    @Test
    void aHigherRatingReachesFurther() {
        double before = 0;
        for (ItemRating rating : new ItemRating[]{ItemRating.EPIC, ItemRating.EXCEPTIONAL, ItemRating.UNIQUE, ItemRating.LEGENDARY, ItemRating.ANCESTRAL}) {
            long lit = 0;
            for (int step = 0; step < 200; step++) {
                lit += Arrays.stream(AuraPattern.paint(SQUARE, rating, step)).filter(color -> color != 0).count();
            }
            assertTrue(lit > before, rating + " covers more than the one below");
            before = lit;
        }
    }

    @Test
    void anInvisibleItemHasNoAura() {
        int[] none = AuraPattern.rings((x, y) -> false);
        assertArrayEquals(new int[SIZE * SIZE], AuraPattern.paint(none, ItemRating.MYTHIC, 0));
    }
}
