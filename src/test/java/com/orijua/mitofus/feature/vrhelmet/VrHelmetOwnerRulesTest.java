package com.orijua.mitofus.feature.vrhelmet;

import com.orijua.mitofus.core.config.VrHelmetBalance;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class VrHelmetOwnerRulesTest {
    private static final UUID A = UUID.randomUUID();
    private static final UUID B = UUID.randomUUID();

    @Test
    void aVrHelmetWithoutOwnerBindsToWhoeverUsesIt() {
        assertEquals(VrHelmetOwnerRules.Access.BIND, VrHelmetOwnerRules.access(Optional.empty(), A));
    }

    @Test
    void theOwnerUsesItAndOthersCannot() {
        assertEquals(VrHelmetOwnerRules.Access.OWNER, VrHelmetOwnerRules.access(Optional.of(A), A));
        assertEquals(VrHelmetOwnerRules.Access.STRANGER, VrHelmetOwnerRules.access(Optional.of(A), B));
    }

    @Test
    void unbindingCosts200PercentOfThePriceOfTheHelmet() {
        assertEquals(700L, VrHelmetBalance.DEFAULT.unbindPrice(), "the default price of 350");
    }

    @Test
    void unbindingFollowsTheConfiguredPercentAndRoundsUp() {
        assertEquals(0L, new VrHelmetBalance(0, 1000).unbindPrice());
        assertEquals(1_099L, new VrHelmetBalance(110, 999).unbindPrice(), "1098.9 rounds up");
        assertThrows(IllegalArgumentException.class, () -> new VrHelmetBalance(-1, 1000));
        assertThrows(IllegalArgumentException.class, () -> new VrHelmetBalance(1001, 1000));
    }
}
