package com.orijua.mitofus.feature.world;

import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Cuélebre's Cave as it is built: closed water, a covered hole in its roof, and places that turn with it. */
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
        return block != null && !block.equals("minecraft:air") && !block.startsWith("minecraft:light");
    }

    /** From the sky, the first block over the room is rock or the unseen cover of the hole: no snow gets in, and nobody falls. */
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

    private static boolean isOpen(Vec3 at) {
        String block = CAVE.blockAt(CuelebreCave.MIDDLE_X + (int) Math.floor(at.x), CuelebreCave.FLOOR + 1 + (int) Math.floor(at.y),
                CuelebreCave.MIDDLE_Z + (int) Math.floor(at.z));
        return "minecraft:air".equals(block) || block != null && block.startsWith("minecraft:light");
    }

    private static void assertOpen(Vec3 from, Vec3 to, String what) {
        int steps = (int) Math.ceil(from.distanceTo(to) * 20);
        for (int i = 0; i <= steps; i++) {
            Vec3 at = from.lerp(to, i / (double) steps);
            assertTrue(isOpen(at), what + ": blocked at " + at);
        }
    }

    /** She may stop on either side of the heap: from all four gaps nothing hides her from the hips up, and no rock is in her way. */
    @Test
    void theXanaIsSeenFromEveryGapWhereSheLeavesTheReward() {
        for (int side : new int[]{1, -1}) {
            Vec3 stop = CuelebreCave.BY_THE_HEAP.multiply(side, 1, 1);
            for (Vec3 gap : List.of(new Vec3(0, 0, 8), new Vec3(8, 0, 0), new Vec3(-8, 0, 0), new Vec3(0, 0, -8))) {
                for (double height : new double[]{0.9, 1.3, 1.7}) {
                    assertOpen(gap.add(0, 1.62, 0), stop.add(0, height, 0), "seen from the gap at " + gap);
                }
            }
            for (double height : new double[]{0.1, 1.7}) {
                Vec3 up = new Vec3(0, height, 0);
                assertOpen(new Vec3(CuelebreCave.POOL.x, height, -12.5), CuelebreCave.INSIDE_THE_GAP.add(up), "through the gap");
                assertOpen(CuelebreCave.INSIDE_THE_GAP.add(up), stop.add(up), "to the heap");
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
