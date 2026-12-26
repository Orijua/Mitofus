package com.orijua.mitofus.feature.world;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The washing place keeps its water in, and leaves room to step to both sides of the sheet. */
class WashingPlaceTest {
    private static final TemplateBuilder PLACE = WashingPlace.spring();

    @Test
    void theWaterCannotLeaveTheBasin() {
        int water = 0;
        for (int y = 1; y < 10; y++) {
            for (int z = 0; z < WashingPlace.SIZE; z++) {
                for (int x = 0; x < WashingPlace.SIZE; x++) {
                    if (!isWater(PLACE.blockAt(x, y, z))) {
                        continue;
                    }
                    water++;
                    assertTrue(holds(x, y - 1, z), "under the water at " + x + " " + y + " " + z);
                    if (y == WashingPlace.GROUND) { // the spring above falls into the basin, and over water it does not spread
                        for (int[] side : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                            assertTrue(holds(x + side[0], y, z + side[1]), "beside the water at " + x + " " + y + " " + z);
                        }
                    }
                }
            }
        }
        assertEquals(17, water, "the basin, its spring and the fall");
    }

    private static boolean isWater(String block) {
        return block != null && block.startsWith("minecraft:water");
    }

    private static boolean holds(int x, int y, int z) {
        String block = PLACE.blockAt(x, y, z);
        return isWater(block) || "minecraft:granite".equals(block) || "minecraft:polished_granite".equals(block);
    }

    @Test
    void thereIsRoomToWring() {
        assertEquals(List.of("minecraft:marker"), PLACE.entityIds());
        for (int z = 10; z <= 14; z++) {
            for (int x = 7; x <= 13; x++) {
                assertTrue(List.of("minecraft:gravel", "minecraft:dirt_path").contains(PLACE.blockAt(x, WashingPlace.GROUND, z)), "no grass grows here");
                for (int y = WashingPlace.GROUND + 1; y <= WashingPlace.GROUND + 2; y++) {
                    String block = PLACE.blockAt(x, y, z);
                    assertEquals("minecraft:air", block, "at " + x + " " + y + " " + z);
                }
            }
        }
    }
}
