package com.orijua.mitofus.feature.equipment;

import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MakerDefinitionTest {
    private static int durability(double bonus, int base) {
        return new MakerDefinition(Component.literal("someone"), bonus).durability(base);
    }

    @Test
    void theBonusIsRoundedDown() {
        assertEquals(422, durability(0.10, 384)); // 422.4
        assertEquals(384, durability(0.0, 384));
        assertEquals(110, durability(0.10, 100), "a whole product stays whole");
        assertEquals(129, durability(0.29, 100));
    }
}
