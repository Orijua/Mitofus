package com.orijua.mitofus.feature.npc.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MitofusShopTest {
    @Test
    void replacesVanillaMerchantInEveryWorld() {
        assertTrue(MitofusShop.shouldReplace(true, false));
    }

    @Test
    void ignoresOtherScreens() {
        assertFalse(MitofusShop.shouldReplace(false, false));
    }

    @Test
    void doesNotReplaceTheMitofusScreenAgain() {
        assertFalse(MitofusShop.shouldReplace(true, true));
    }
}
