package com.orijua.mitofus.feature.equipment.option;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DamageReductionOptionEffectTest {
    @Test
    void piecesAddUpOnTheOriginalDamage() {
        float amount = 10f;
        for (int piece = 0; piece < 4; piece++) {
            amount = DamageReductionOptionEffect.reduced(amount, 10f, 0.1f);
        }
        assertEquals(6f, amount, 1e-5f, "four pieces at 10% take 40% off, not 1 - 0.9^4");
    }

    @Test
    void neverBelowZero() {
        assertEquals(0f, DamageReductionOptionEffect.reduced(1f, 10f, 0.5f), 1e-5f);
    }
}
