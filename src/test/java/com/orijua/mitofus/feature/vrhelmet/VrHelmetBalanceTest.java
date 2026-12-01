package com.orijua.mitofus.feature.vrhelmet;

import com.orijua.mitofus.core.config.VrHelmetBalance;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class VrHelmetBalanceTest {
    private static final VrHelmetBalance D = VrHelmetBalance.DEFAULT;

    private static void rejected(String what, org.junit.jupiter.api.function.Executable build) {
        assertThrows(IllegalArgumentException.class, build, what);
    }

    @Test
    void theDefaultIsTheDesignedOne() {
        assertEquals(200, D.unbindCostPercent());
        assertEquals(350L, D.helmetPrice());
        assertEquals(D, VrHelmetBalance.current());
    }

    @Test
    void unbindingCostsThePercentOfThePriceRoundedUp() {
        assertEquals(700L, D.unbindPrice());
        assertEquals(0L, new VrHelmetBalance(0, 350).unbindPrice());
        assertEquals(1L, new VrHelmetBalance(1, 1).unbindPrice(), "a fraction of an iron rounds up");
        assertEquals(1_000_000_000L * 10, new VrHelmetBalance(1000, 1_000_000_000L).unbindPrice());
    }

    @Test
    void anOverrideLastsOnlyWhileItRunsAndIsRestoredAfterAThrow() {
        VrHelmetBalance custom = new VrHelmetBalance(50, 100);
        VrHelmetBalance.withOverride(custom, () -> assertEquals(custom, VrHelmetBalance.current()));
        assertEquals(D, VrHelmetBalance.current());
        assertThrows(IllegalStateException.class, () -> VrHelmetBalance.withOverride(custom, () -> {
            throw new IllegalStateException("boom");
        }));
        assertEquals(D, VrHelmetBalance.current());
    }

    @Test
    void everyFieldRejectsJustOutsideItsRangeAndAcceptsTheEdge() {
        assertAll(
                () -> rejected("unbindCostPercent -1", () -> new VrHelmetBalance(-1, 350)),
                () -> rejected("unbindCostPercent 1001", () -> new VrHelmetBalance(1001, 350)),
                () -> rejected("helmetPrice -1", () -> new VrHelmetBalance(200, -1)),
                () -> rejected("helmetPrice 1e9+1", () -> new VrHelmetBalance(200, 1_000_000_001L)),
                () -> assertEquals(0, new VrHelmetBalance(0, 0).unbindCostPercent()),
                () -> assertEquals(1000, new VrHelmetBalance(1000, 1_000_000_000L).unbindCostPercent()),
                () -> assertEquals(1_000_000_000L, new VrHelmetBalance(1000, 1_000_000_000L).helmetPrice()));
    }
}
