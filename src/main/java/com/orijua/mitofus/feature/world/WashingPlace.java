package com.orijua.mitofus.feature.world;

import com.orijua.mitofus.Mitofus;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

import java.util.Map;

/**
 * The washing place on the plains west of Covadonga (own design): a granite basin level with the ground, fed by its own
 * spring, with a plank to cross it, stained sheets on a line and a few oaks. One per world, at its fixed site. A marker at
 * the basin's edge, which looks at the water, is where the lavandeira washes at night
 * ({@link com.orijua.mitofus.feature.region.LavandeiraNight}). The ground south of it stays clear: a player has to be able
 * to step to both sides there.
 */
public final class WashingPlace {
    public static final ResourceLocation STRUCTURE = Mitofus.id("washing_place");
    public static final ResourceKey<Structure> KEY = ResourceKey.create(Registries.STRUCTURE, STRUCTURE);
    public static final String SPRING = "washing_place/spring";
    /** Entity tag of the marker at the basin. */
    public static final String BASIN_TAG = Mitofus.MODID + ".washing_place_basin";
    public static final int SIZE = 21;
    private static final int HEIGHT = 10;
    private static final int MIDDLE = SIZE / 2;
    /**
     * The ground's level in the piece: one above its lowest layer, which is where the terrain around a piece is brought to, so
     * the meadow joins the land. The water lies at the same height, between blocks of granite.
     */
    public static final int GROUND = 1;
    private static final int MAX_SLOPE = 5;

    private WashingPlace() {
    }

    public static Map<String, TemplateBuilder> pieces() {
        return Map.of(SPRING, spring());
    }

    static TemplateBuilder spring() {
        TemplateBuilder piece = new TemplateBuilder(SIZE, HEIGHT, SIZE);
        ground(piece);
        basin(piece);
        line(piece);
        oak(piece, 4, 3, 5);
        oak(piece, 16, 4, 4);
        oak(piece, 17, 15, 5);
        CompoundTag marker = new CompoundTag();
        ListTag tags = new ListTag();
        tags.add(StringTag.valueOf(BASIN_TAG));
        marker.put("Tags", tags);
        ListTag north = new ListTag();
        north.add(FloatTag.valueOf(180.0f));
        north.add(FloatTag.valueOf(0.0f));
        marker.put("Rotation", north);
        piece.entity(MIDDLE, GROUND + 1, MIDDLE, "minecraft:marker", marker);
        return piece;
    }

    /** A round meadow, open to the sky, with a worn path to the basin. Its corners keep the land as it was. */
    private static void ground(TemplateBuilder piece) {
        for (int z = 0; z < SIZE; z++) {
            for (int x = 0; x < SIZE; x++) {
                int dx = x - MIDDLE;
                int dz = z - MIDDLE;
                if (dx * dx + dz * dz > 108) {
                    continue;
                }
                int mix = Math.floorMod(x * 7 + z * 11 + x * z, 13);
                boolean path = dz > 0 && Math.abs(dx + (dz > 6 ? 1 : 0)) <= (dz < 3 ? 2 : 1) - (mix == 0 ? 1 : 0);
                // The yard where the sheet is wrung: worn ground on which no grass grows, so nothing hides her.
                boolean yard = dz >= 0 && dz <= 4 && Math.abs(dx) <= 3;
                piece.fill(x, 0, z, x, GROUND - 1, z, "minecraft:dirt")
                        .set(x, GROUND, z, yard ? mix < 3 ? "minecraft:gravel" : "minecraft:dirt_path" : path ? mix < 4 ? "minecraft:coarse_dirt" : "minecraft:dirt_path" : "minecraft:grass_block[snowy=false]")
                        .fill(x, GROUND + 1, z, x, HEIGHT - 1, z, "minecraft:air");
                if (!path && mix < 3 && dx * dx + dz * dz > 42) {
                    piece.set(x, GROUND + 1, z, switch (mix) {
                        case 0 -> "minecraft:fern";
                        case 1 -> "minecraft:azure_bluet";
                        default -> "minecraft:short_grass";
                    });
                }
            }
        }
    }

    /** The basin: x 7 to 13, z 5 to 9. Only full blocks touch the water, so none of it can leave. */
    private static void basin(TemplateBuilder piece) {
        int water = GROUND;
        int top = GROUND + 1;
        piece.fill(7, water - 1, 5, 13, water, 9, "minecraft:granite")
                .fill(8, water, 6, 12, water, 8, "minecraft:water[level=0]")
                .fill(7, water, 9, 13, water, 9, "minecraft:polished_granite");
        // A low wall on the three sides where nobody washes.
        for (int z = 5; z <= 8; z++) {
            piece.set(7, top, z, "minecraft:granite_slab[type=bottom,waterlogged=false]")
                    .set(13, top, z, "minecraft:granite_slab[type=bottom,waterlogged=false]");
        }
        for (int x = 7; x <= 13; x++) {
            piece.set(x, top, 5, "minecraft:granite_slab[type=bottom,waterlogged=false]");
        }
        // The spring: it comes out between two stones and falls into the basin.
        piece.fill(9, water, 4, 11, top, 5, "minecraft:granite").set(9, top, 4, "minecraft:mossy_cobblestone")
                .fill(9, top + 1, 4, 11, top + 1, 5, "minecraft:granite_slab[type=bottom,waterlogged=false]")
                .set(10, top + 1, 5, "minecraft:granite").set(10, top + 1, 4, "minecraft:mossy_cobblestone")
                .set(10, top, 5, "minecraft:water[level=0]").set(10, top, 6, "minecraft:water[level=1]");
        // The plank across, the lantern and a washing tub.
        piece.fill(12, top, 5, 12, top, 9, "minecraft:spruce_slab[type=bottom,waterlogged=false]")
                .set(7, top, 9, "minecraft:lantern[hanging=false,waterlogged=false]")
                .set(4, top, 13, "minecraft:lantern[hanging=false,waterlogged=false]")
                .set(14, top, 9, "minecraft:barrel[facing=up,open=true]");
            }

    /** Three sheets drying on a line at the west side; their stains never wash out. */
    private static void line(TemplateBuilder piece) {
        int beam = GROUND + 3;
        for (int z : new int[]{7, 13}) {
            piece.fill(3, GROUND + 1, z, 3, beam, z, "minecraft:spruce_fence");
        }
        for (int z = 7; z <= 13; z++) {
            boolean first = z == 7;
            boolean last = z == 13;
            piece.set(3, beam, z, "minecraft:spruce_fence[east=false,north=" + !first + ",south=" + !last + ",waterlogged=false,west=false]");
        }
        piece.wallBanner(4, beam, 8, "east", "white", "minecraft:globe", "brown", "minecraft:gradient_up", "light_gray")
                .wallBanner(4, beam, 10, "east", "white", "minecraft:gradient_up", "light_gray")
                .wallBanner(4, beam, 12, "east", "white", "minecraft:globe", "red", "minecraft:gradient_up", "light_gray");
    }

    private static void oak(TemplateBuilder piece, int x, int z, int trunk) {
        int top = GROUND + trunk;
        for (int y = top - 1; y <= top + 2; y++) {
            int wide = y <= top ? 2 : 1;
            for (int dz = -wide; dz <= wide; dz++) {
                for (int dx = -wide; dx <= wide; dx++) {
                    boolean corner = Math.abs(dx) == wide && Math.abs(dz) == wide;
                    if (!corner || y == top - 1 && Math.floorMod(x + dx * 3 + dz, 2) == 0) {
                        piece.set(x + dx, y, z + dz, "minecraft:oak_leaves[distance=1,persistent=true,waterlogged=false]");
                    }
                }
            }
        }
        piece.set(x, GROUND, z, "minecraft:dirt").fill(x, GROUND + 1, z, x, top + 1, z, "minecraft:oak_log[axis=y]");
    }

    /** Whether the washing place stands at this chunk on dry, fairly flat land. */
    public static boolean fitsAt(RegistryAccess registries, ChunkGenerator generator, RandomState random, StructureTemplateManager templates,
                                 long seed, LevelHeightAccessor height, ChunkPos chunk) {
        Structure place = registries.registryOrThrow(Registries.STRUCTURE).get(KEY);
        if (place == null) {
            return false;
        }
        StructureStart start = place.generate(registries, generator, generator.getBiomeSource(), random, templates, seed, chunk, 0,
                height, biome -> true);
        return start.isValid() && TorreDelOro.flatAndDry(start.getPieces().getFirst().getBoundingBox(), generator, random, height, MAX_SLOPE);
    }
}
