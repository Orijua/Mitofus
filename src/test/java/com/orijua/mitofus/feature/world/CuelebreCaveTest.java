package com.orijua.mitofus.feature.world;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Cuélebre's Cave as it is built: closed water, a roof with leaves in its hole, and places that turn with it. */
class CuelebreCaveTest {
    private static final TemplateBuilder CAVE = CuelebreCave.cave();

    /** Under and beside every block of water there is rock or more water; only the curtain has air in front and behind. */
    @Test
    void noWaterCanRunOut() {
        int water = 0;
        for (int x = 0; x < CuelebreCave.SIZE_X; x++) {
            for (int y = 0; y < CuelebreCave.SIZE_Y; y++) {
                for (int z = 0; z < CuelebreCave.SIZE_Z; z++) {
                    String block = CAVE.blockAt(x, y, z);
                    if (block == null || !block.startsWith("minecraft:water")) {
                        continue;
                    }
                    water++;
                    String where = " beside the water at " + x + "," + y + "," + z;
                    if (block.equals(CuelebreCave.FALLING_WATER)) {
                        assertTrue(isWater(x, y - 1, z) && isWater(x, y + 1, z), "the curtain is whole" + where);
                        continue;
                    }
                    assertTrue(holds(x, y - 1, z), "below" + where);
                    for (Direction side : Direction.Plane.HORIZONTAL) {
                        assertTrue(holds(x + side.getStepX(), y, z + side.getStepZ()), side + where);
                    }
                }
            }
        }
        assertTrue(water > 20, "there is a pool: " + water);
    }

    private static boolean isWater(int x, int y, int z) {
        String block = CAVE.blockAt(x, y, z);
        return block != null && block.startsWith("minecraft:water");
    }

    private static boolean holds(int x, int y, int z) {
        String block = CAVE.blockAt(x, y, z);
        return block != null && !block.equals("minecraft:air") && !block.startsWith("minecraft:light") && !block.startsWith("minecraft:azalea");
    }

    /** From the sky, the first block over the room is rock or a leaf: no snow gets in, and nobody falls. */
    @Test
    void nothingFallsIntoTheRoom() {
        for (int x = -13; x < 13; x++) {
            for (int z = -13; z < 13; z++) {
                if (Math.hypot(x + 0.5, z + 0.5) > 13) {
                    continue; // the wall
                }
                String top = null;
                for (int y = CuelebreCave.SIZE_Y - 1; top == null && y > CuelebreCave.FLOOR + 5; y--) {
                    String block = CAVE.blockAt(CuelebreCave.MIDDLE_X + x, y, CuelebreCave.MIDDLE_Z + z);
                    top = "minecraft:air".equals(block) ? null : block;
                }
                assertNotNull(top, "a roof over " + x + "," + z);
            }
        }
    }

    @Test
    void itsPlacesTurnWithIt() {
        Vec3 local = new Vec3(3, 1, -7);
        assertEquals(local, CuelebreCave.turned(Direction.SOUTH, local));
        assertEquals(new Vec3(7, 1, 3), CuelebreCave.turned(Direction.WEST, local));
        assertEquals(new Vec3(-3, 1, 7), CuelebreCave.turned(Direction.NORTH, local));
        assertEquals(new Vec3(-7, 1, -3), CuelebreCave.turned(Direction.EAST, local));
        for (Direction mouth : List.of(Direction.SOUTH, Direction.WEST, Direction.NORTH, Direction.EAST)) {
            Vec3 heap = new Vec3(10, 64, 20);
            assertEquals(heap, CuelebreCave.heapOf(heap.add(CuelebreCave.turned(mouth, new Vec3(0.5, 0, 0.5))), mouth), "the heap of a cave open to the " + mouth);
        }
    }
}
