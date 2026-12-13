package com.orijua.mitofus.feature.world;

import com.orijua.mitofus.Mitofus;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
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

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The Tarasca's Hollow (Hoya de la Tarasca), where La Tarasca digs out (#403): a dry quarry pit on the plains south-east of
 * Covadonga (own design). One per world, at its fixed site. A sunken floor of gravel and cracked stone inside a rim of rubble,
 * old bones and broken carts around a great split boulder; a marker in front of the boulder is where the boss digs out
 * ({@link com.orijua.mitofus.feature.mob.TarascaRising}).
 */
public final class TarascaHollow {
    public static final ResourceLocation STRUCTURE = Mitofus.id("tarasca_hollow");
    public static final ResourceKey<Structure> KEY = ResourceKey.create(Registries.STRUCTURE, STRUCTURE);
    public static final String HOLLOW = "tarasca_hollow/hollow";
    /** Entity tag of the marker in front of the boulder. */
    public static final String STONE_TAG = Mitofus.MODID + ".tarasca_hollow_stone";
    public static final int SIZE = 21;
    public static final int MIDDLE = SIZE / 2;
    /** The floor is this many blocks below the rim. */
    private static final int DEPTH = 2;
    private static final int HEIGHT = 8;
    private static final String AIR = "minecraft:air";
    /** A quarry is dug on fairly flat land. */
    private static final int MAX_SLOPE = 5;

    private TarascaHollow() {
    }

    public static Map<String, TemplateBuilder> pieces() {
        Map<String, TemplateBuilder> pieces = new LinkedHashMap<>();
        pieces.put(HOLLOW, hollow());
        return pieces;
    }

    static TemplateBuilder hollow() {
        TemplateBuilder piece = new TemplateBuilder(SIZE, HEIGHT, SIZE);
        int last = SIZE - 1;
        int rim = DEPTH;          // the rim's ground level in the piece
        for (int z = 0; z <= last; z++) {
            for (int x = 0; x <= last; x++) {
                int mix = Math.floorMod(x * 5 + z * 9 + x * z, 7);
                boolean edge = x <= 1 || z <= 1 || x >= last - 1 || z >= last - 1;
                if (edge) {
                    // The rim: earth up to the plains' level, with rubble heaped on it.
                    piece.fill(x, 0, z, x, rim, z, "minecraft:dirt");
                    piece.set(x, rim, z, mix < 2 ? "minecraft:coarse_dirt" : mix < 4 ? "minecraft:gravel" : "minecraft:grass_block");
                    if (mix == 0) {
                        piece.set(x, rim + 1, z, Math.floorMod(x + z, 2) == 0 ? "minecraft:cobblestone" : "minecraft:mossy_cobblestone");
                    }
                } else {
                    // The sunken floor of the quarry.
                    piece.set(x, 0, z, mix < 3 ? "minecraft:gravel" : mix < 5 ? "minecraft:coarse_dirt" : mix == 5 ? "minecraft:cracked_stone_bricks"
                            : "minecraft:stone");
                    piece.fill(x, 1, z, x, HEIGHT - 1, z, AIR);
                }
            }
        }
        // Worked faces of the quarry: stone steps down the inner rim on the north and south sides.
        for (int x = 3; x <= last - 3; x++) {
            piece.set(x, 1, 2, "minecraft:stone_brick_stairs[facing=north]").set(x, 1, last - 2, "minecraft:stone_brick_stairs[facing=south]");
        }
        boulder(piece);
        remains(piece);
        CompoundTag marker = new CompoundTag();
        ListTag tags = new ListTag();
        tags.add(StringTag.valueOf(STONE_TAG));
        marker.put("Tags", tags);
        piece.entity(MIDDLE, 1, MIDDLE + 3, "minecraft:marker", marker);
        return piece;
    }

    /** The great split boulder in the middle: two halves of stone with a crack between them. */
    private static void boulder(TemplateBuilder piece) {
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 1; dz++) {
                if (dx == 0) {
                    continue; // the crack
                }
                int height = Math.abs(dx) == 2 || dz == -2 || dz == 1 ? 2 : 3;
                for (int y = 1; y <= height; y++) {
                    String block = Math.floorMod(dx * 3 + dz + y, 4) == 0 ? "minecraft:mossy_cobblestone"
                            : Math.floorMod(dx + dz * 2 + y, 3) == 0 ? "minecraft:cobblestone" : "minecraft:stone";
                    piece.set(MIDDLE + dx, y, MIDDLE + dz, block);
                }
            }
        }
        piece.set(MIDDLE, 1, MIDDLE, "minecraft:gravel").set(MIDDLE, 1, MIDDLE - 1, "minecraft:bone_block[axis=z]");
    }

    /** What the beast left: bones, broken carts, scattered stone and dead bushes. */
    private static void remains(TemplateBuilder piece) {
        int[][] bones = {{4, 5}, {15, 4}, {16, 14}, {5, 15}, {12, 16}, {7, 9}};
        for (int[] spot : bones) {
            piece.set(spot[0], 1, spot[1], Math.floorMod(spot[0], 2) == 0 ? "minecraft:bone_block[axis=x]" : "minecraft:bone_block[axis=z]");
        }
        // A broken cart: a wheel (fence and slab) and its tipped bed.
        piece.set(4, 1, 12, "minecraft:oak_slab[type=bottom]").set(5, 1, 12, "minecraft:oak_slab[type=bottom]")
                .set(4, 1, 11, "minecraft:spruce_fence").set(6, 1, 13, "minecraft:barrel[facing=up]")
                .set(15, 1, 8, "minecraft:spruce_slab[type=bottom]").set(16, 1, 8, "minecraft:spruce_fence")
                .set(15, 1, 9, "minecraft:oak_trapdoor[facing=east,half=bottom,open=true]");
        int[][] rocks = {{8, 4}, {13, 6}, {6, 7}, {14, 15}, {9, 15}};
        for (int[] spot : rocks) {
            piece.set(spot[0], 1, spot[1], Math.floorMod(spot[1], 2) == 0 ? "minecraft:cobblestone" : "minecraft:andesite");
        }
        int[][] bushes = {{3, 8}, {17, 11}, {11, 3}, {8, 17}};
        for (int[] spot : bushes) {
            piece.set(spot[0], 0, spot[1], "minecraft:coarse_dirt").set(spot[0], 1, spot[1], "minecraft:dead_bush");
        }
        piece.set(12, 1, 12, "minecraft:skeleton_skull[rotation=6]").set(7, 1, 5, "minecraft:cobweb");
    }

    /** Whether the hollow stands at this chunk on dry, fairly flat land. */
    public static boolean fitsAt(RegistryAccess registries, ChunkGenerator generator, RandomState random, StructureTemplateManager templates,
                                 long seed, LevelHeightAccessor height, ChunkPos chunk) {
        Structure hollow = registries.registryOrThrow(Registries.STRUCTURE).get(KEY);
        if (hollow == null) {
            return false;
        }
        StructureStart start = hollow.generate(registries, generator, generator.getBiomeSource(), random, templates, seed, chunk, 0,
                height, biome -> true);
        return start.isValid() && TorreDelOro.flatAndDry(start.getPieces().getFirst().getBoundingBox(), generator, random, height, MAX_SLOPE);
    }
}
