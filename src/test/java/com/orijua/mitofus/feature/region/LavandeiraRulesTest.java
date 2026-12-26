package com.orijua.mitofus.feature.region;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which way a player stepped, what the sheet reaches, and what counts as a new night. */
class LavandeiraRulesTest {
    /** She looks south, so her left is east. */
    private static final Vec3 LEFT = new Vec3(1, 0, 0);
    private static final Vec3 SOUTH = new Vec3(0, 0, 1);

    @Test
    void onlyAStepToASideIsAnAnswer() {
        assertEquals(1, LavandeiraRules.answer(new Vec3(0.8, 0, 0.2), LEFT, 0.7));
        assertEquals(-1, LavandeiraRules.answer(new Vec3(-0.8, 0, -0.2), LEFT, 0.7));
        assertEquals(0, LavandeiraRules.answer(new Vec3(0.5, 0, 0), LEFT, 0.7), "too short");
        assertEquals(0, LavandeiraRules.answer(new Vec3(0.9, 0, 3), LEFT, 0.7), "walking away");
        assertEquals(0, LavandeiraRules.answer(new Vec3(0, 1.2, 0), LEFT, 0.7), "a jump");
    }

    @Test
    void theCrackReachesOnlyInFront() {
        assertTrue(LavandeiraRules.inFront(new Vec3(0.5, 0, 3), SOUTH, 3.5, 35));
        assertFalse(LavandeiraRules.inFront(new Vec3(0, 0, 4), SOUTH, 3.5, 35), "too far");
        assertFalse(LavandeiraRules.inFront(new Vec3(2.5, 0, 1), SOUTH, 3.5, 35), "to the side");
        assertFalse(LavandeiraRules.inFront(new Vec3(0, 0, -1), SOUTH, 3.5, 35), "behind her");
        assertFalse(LavandeiraRules.inFront(new Vec3(0, 3, 1), SOUTH, 3.5, 35), "above her");
    }

    @Test
    void aNightIsNewOnlyAfterADay() {
        MitofusNights nights = new MitofusNights();
        nights.observe(true);
        nights.observe(true);
        assertEquals(1, nights.count(), "the same night");
        nights.observe(false);
        assertEquals(1, nights.count(), "a day starts none");
        nights.observe(true);
        assertEquals(2, nights.count(), "whatever the clock says");
        MitofusNights reloaded = MitofusNights.load(nights.save(new net.minecraft.nbt.CompoundTag(), null), null);
        reloaded.observe(true);
        assertEquals(2, reloaded.count(), "a restart does not start another");
    }
}
