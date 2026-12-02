package com.orijua.mitofus.feature.mob;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RestraintRulesTest {
    @Test
    void aScreenClosesOnlyWhenRestrainedAndNotProtected() {
        assertTrue(RestraintRules.shouldCloseScreen(true, true, false), "restrained, ordinary screen: closes");
        assertFalse(RestraintRules.shouldCloseScreen(true, true, true), "restrained, protected screen (chat, pause...): stays");
        assertFalse(RestraintRules.shouldCloseScreen(false, true, false), "not restrained: stays");
        assertFalse(RestraintRules.shouldCloseScreen(false, true, true), "not restrained, protected: stays");
        assertFalse(RestraintRules.shouldCloseScreen(true, false, false), "no screen open: nothing to close");
    }

    @Test
    void shouldCloseScreenFullTable() {
        for (int bits = 0; bits < 8; bits++) {
            boolean restrained = (bits & 1) != 0;
            boolean open = (bits & 2) != 0;
            boolean prot = (bits & 4) != 0;
            assertEquals(restrained && open && !prot, RestraintRules.shouldCloseScreen(restrained, open, prot), "bits " + bits);
        }
    }

    @Test
    void modScreensAndContainersAreNotProtected() {
        assertFalse(RestraintRules.isProtectedScreen(false, "com.orijua.mitofus.feature.status.client.MitofusTabs"));
        assertFalse(RestraintRules.isProtectedScreen(false, "com.orijua.mitofus.feature.status.client.MitofusTabs$1"));
        assertFalse(RestraintRules.isProtectedScreen(true, "net.minecraft.client.gui.screens.inventory.InventoryScreen"));
    }

    @Test
    void systemScreensAreProtected() {
        for (String name : new String[] {"ChatScreen", "PauseScreen", "DeathScreen", "ReceivingLevelScreen", "OptionsScreen"}) {
            assertTrue(RestraintRules.isProtectedScreen(false, "net.minecraft.client.gui.screens." + name), name);
        }
        assertTrue(RestraintRules.isProtectedScreen(false, "com.orijua.mitofusX.Foo"), "similar prefix");
        assertTrue(RestraintRules.isProtectedScreen(false, ""), "empty name");
        assertTrue(RestraintRules.isProtectedScreen(false, null), "null name");
    }

    @Test
    void modPackagePrefixMatchesTheRealPackage() {
        assertTrue(RestraintRules.class.getName().startsWith(RestraintRules.MOD_PACKAGE));
    }

    @Test
    void heldPlayerMayDriftOnlyWithinTheLeeway() {
        double leeway = RestraintRules.LEEWAY;
        assertFalse(RestraintRules.driftedTooFar(0.0, 0.0, 0.0, leeway));
        assertFalse(RestraintRules.driftedTooFar(0.7, 0.0, 0.7, 1.0));
        assertTrue(RestraintRules.driftedTooFar(0.8, 0.0, 0.8, 1.0));
        assertTrue(RestraintRules.driftedTooFar(0.0, 1.5, 0.0, 1.0));
        assertFalse(RestraintRules.driftedTooFar(0.0, -20.0, 0.0, 1.0), "falling is allowed");
    }
}
