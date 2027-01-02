package com.orijua.mitofus.feature.smithing;

import com.orijua.mitofus.feature.smithing.AnvilBookRules.Amount;
import com.orijua.mitofus.feature.smithing.AnvilBookRules.Amounts;
import com.orijua.mitofus.feature.smithing.AnvilBookRules.Variant;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnvilBookRulesTest {
    private static Variant material(int top, int bottom, int carried) {
        return new Variant(true, false, 64, top, bottom, carried);
    }

    private static Variant handle(int top, int bottom, int carried) {
        return new Variant(false, true, 64, top, bottom, carried);
    }

    private static Variant both(int top, int bottom, int carried) {
        return new Variant(true, true, 64, top, bottom, carried);
    }

    private static Amounts allocate(int materialCount, boolean needsHandle, Variant... variants) {
        return AnvilBookRules.allocate(List.of(variants), materialCount, needsHandle);
    }

    @Test
    void aRecipeSuitsFromItsLowestLevelUp() {
        assertFalse(AnvilBookRules.suits(4, 5));
        assertTrue(AnvilBookRules.suits(5, 5));
        assertTrue(AnvilBookRules.suits(6, 5));
        assertTrue(AnvilBookRules.suits(1, 0), "a result without a level suits everyone");
    }

    @Test
    void placedCarriedAndMissingAreToldApart() {
        Amounts amounts = allocate(4, true, material(2, 0, 1), handle(0, 0, 0));
        assertEquals(new Amount(0, 4, 2, 1, 1), amounts.material());
        assertEquals(1, amounts.handle().missing());
        assertFalse(amounts.complete());
        assertTrue(allocate(3, true, material(2, 0, 1), handle(0, 0, 1)).complete(), "just enough");
        assertFalse(allocate(3, true, material(2, 0, 0), handle(0, 1, 0)).complete(), "one short");
    }

    @Test
    void withNothingEverythingIsMissing() {
        Amounts amounts = allocate(3, true);
        assertEquals(new Amount(-1, 3, 0, 0, 3), amounts.material());
        assertEquals(new Amount(-1, 1, 0, 0, 1), amounts.handle());
    }

    @Test
    void aRecipeWithoutHandleAsksForNone() {
        Amounts amounts = allocate(4, false, material(4, 0, 0), handle(0, 1, 0));
        assertTrue(amounts.complete());
        assertEquals(new Amount(-1, 0, 0, 0, 0), amounts.handle());
    }

    @Test
    void differentVariantsNeverMakeOneStack() {
        Amounts amounts = allocate(6, false, material(0, 0, 4), material(0, 0, 5));
        assertEquals(new Amount(1, 6, 0, 5, 1), amounts.material(), "4 oak and 5 birch are not 9 planks");
        assertTrue(allocate(6, false, material(2, 0, 0), material(0, 0, 6)).complete(), "but one variant alone may be enough");
    }

    @Test
    void itemsThatDontStackNeverFillASlot() {
        assertEquals(1, allocate(2, false, new Variant(true, false, 1, 0, 0, 5)).material().missing());
    }

    @Test
    void theVariantAlreadyPlacedWinsATie() {
        assertEquals(1, allocate(3, false, material(0, 0, 8), material(3, 0, 0)).material().variant());
    }

    @Test
    void anItemInTheOtherSlotCountsAsCarried() {
        assertEquals(new Amount(0, 2, 0, 2, 0), allocate(2, true, material(0, 2, 0), handle(1, 0, 0)).material());
    }

    @Test
    void aSharedItemIsNeverCountedTwice() {
        assertFalse(allocate(3, true, both(0, 0, 3)).complete(), "3 units can't be 3 of material and a handle");
        assertTrue(allocate(3, true, both(0, 0, 4)).complete());
        assertTrue(allocate(3, true, both(4, 0, 0)).complete());
        assertTrue(allocate(3, true, both(0, 4, 0)).complete());
        assertFalse(allocate(3, true, both(2, 1, 0)).complete());
        assertTrue(allocate(3, true, both(0, 0, 3), handle(0, 0, 1)).complete(), "another handle frees the shared item");
    }

    @Test
    void sharedAmountsAddUpToTheUnitsThereAre() {
        for (int top = 0; top <= 5; top++) {
            for (int bottom = 0; bottom <= 5; bottom++) {
                for (int carried = 0; carried <= 5; carried++) {
                    Amounts amounts = allocate(3, true, both(top, bottom, carried));
                    int counted = amounts.material().placed() + amounts.material().carried()
                            + (amounts.handle().variant() < 0 ? 0 : amounts.handle().placed() + amounts.handle().carried());
                    int units = top + bottom + carried;
                    assertTrue(counted <= units, top + "+" + bottom + "+" + carried + " counted as " + counted);
                    assertEquals(units >= 4, amounts.complete(), top + "+" + bottom + "+" + carried);
                }
            }
        }
    }
}
