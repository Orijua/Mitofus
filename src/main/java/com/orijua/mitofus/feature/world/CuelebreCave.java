package com.orijua.mitofus.feature.world;

import com.orijua.mitofus.Mitofus;
import net.minecraft.core.Direction;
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
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The Cuélebre's Cave, where the {@link com.orijua.mitofus.feature.mob.Cuelebre} sleeps on its gold: a rocky headland on the
 * snowy north coast (own design). One per world, at its fixed site. Inside is a round room, level with the ground outside, with
 * the heap in the middle under a hole in the roof, four gaps between pillars where the boss expects them, a small fire and, at
 * the back, a pool behind a curtain of water.
 * <p>
 * Places inside it are told from the middle of the heap: x to the side and z towards the mouth, which faces south before the
 * piece is turned ({@link #turned}). The middle of the heap is the corner where four blocks meet, as in {@link CuelebreArena}.
 */
public final class CuelebreCave {
    public static final ResourceLocation STRUCTURE = Mitofus.id("cuelebre_cave");
    public static final ResourceKey<Structure> KEY = ResourceKey.create(Registries.STRUCTURE, STRUCTURE);
    public static final String CAVE = "cuelebre_cave/cave";
    /** Entity tag of the marker beside the middle of the heap; it looks towards the mouth of the cave. */
    public static final String STONE_TAG = Mitofus.MODID + ".cuelebre_cave_stone";
    /** Where the xana was kept. */
    public static final Vec3 POOL = new Vec3(0.5, 0, -15.5);
    /** She comes in through the gap on the side of the pool, straight up to here, and only then turns to the heap. */
    public static final Vec3 INSIDE_THE_GAP = new Vec3(0, 0, -6.5);
    /** Where she stops, or the same place on the other side: off a corner of the heap, so it hides her from none of the gaps. */
    public static final Vec3 BY_THE_HEAP = new Vec3(3.4, 0, -3.4);
    /** The small fire. */
    public static final Vec3 FIRE = new Vec3(8.5, 0, -8.5);

    static final int SIZE_X = 38;
    static final int SIZE_Y = 19;
    static final int SIZE_Z = 44;
    /** The block south-east of the middle of the heap. */
    static final int MIDDLE_X = SIZE_X / 2;
    static final int MIDDLE_Z = 24;
    /** The blocks people walk on. The world levels the ground outside with the row below, so there is one step at the mouth. */
    static final int FLOOR = 1;
    private static final int GROUND = FLOOR + 1;
    private static final double ROOM = 13.6;
    /** How far behind the room the headland goes on, over the pool. */
    private static final double BACK = 5.0;
    private static final double ROCK = 18.8;
    private static final double HOLE = 2.6;
    private static final int GAP_AT = 8;
    private static final int PILLAR_WIDTH = 3;
    private static final int PILLAR_HEIGHT = 5;
    private static final int CURTAIN_Z = -14;
    private static final int CURTAIN_HEIGHT = 5;
    private static final int POOL_HALF = 3;
    private static final int MAX_SLOPE = 6;
    private static final String AIR = "minecraft:air";
    private static final String LIGHT = "minecraft:light[level=15,waterlogged=false]";
    static final String GOLD = Mitofus.MODID + ":cuelebre_gold";
    static final String SKYLIGHT = "minecraft:barrier[waterlogged=false]";
    static final String WATER = "minecraft:water[level=0]";
    static final String FALLING_WATER = "minecraft:water[level=8]";

    private CuelebreCave() {
    }

    public static Map<String, TemplateBuilder> pieces() {
        Map<String, TemplateBuilder> pieces = new LinkedHashMap<>();
        pieces.put(CAVE, cave());
        return pieces;
    }

    /** {@code local} (x to the side, z towards the mouth) in a cave whose mouth faces {@code mouth}. */
    public static Vec3 turned(Direction mouth, Vec3 local) {
        Vec3 out = Vec3.atLowerCornerOf(mouth.getNormal());
        return new Vec3(out.x * local.z + out.z * local.x, local.y, out.z * local.z - out.x * local.x);
    }

    /** The middle of the heap, from its marker: the marker stands in the middle of a block, the heap where four meet. */
    public static Vec3 heapOf(Vec3 stone, Direction mouth) {
        return stone.subtract(turned(mouth, new Vec3(0.5, 0, 0.5)));
    }

    static TemplateBuilder cave() {
        TemplateBuilder piece = new TemplateBuilder(SIZE_X, SIZE_Y, SIZE_Z);
        for (int z = -MIDDLE_Z; z < SIZE_Z - MIDDLE_Z; z++) {
            for (int x = -MIDDLE_X; x < SIZE_X - MIDDLE_X; x++) {
                column(piece, x, z);
            }
        }
        mouth(piece);
        pool(piece);
        gaps(piece);
        heap(piece);
        put(piece, (int) Math.floor(FIRE.x), GROUND, (int) Math.floor(FIRE.z), "minecraft:campfire[lit=true,facing=south,signal_fire=false,waterlogged=false]");
        lights(piece);
        CompoundTag marker = new CompoundTag();
        ListTag tags = new ListTag();
        tags.add(StringTag.valueOf(STONE_TAG));
        marker.put("Tags", tags);
        return piece.entity(MIDDLE_X, GROUND, MIDDLE_Z, "minecraft:marker", marker);
    }

    private static void put(TemplateBuilder piece, int x, int y, int z, String block) {
        piece.set(MIDDLE_X + x, y, MIDDLE_Z + z, block);
    }

    /** One column of the headland: rock from below the floor to its top, with the room cleared out of it. */
    private static void column(TemplateBuilder piece, int x, int z) {
        double inside = Math.hypot(x + 0.5, z + 0.5);
        double outside = Math.min(inside, Math.hypot(x + 0.5, z + 0.5 + BACK)) + rough(x, z) * 0.35;
        if (outside > ROCK) {
            return;
        }
        int top = Math.min(SIZE_Y - 1, FLOOR + (int) Math.round(Math.min(ceiling(inside) + 4, (ROCK - outside) * 2.4)));
        for (int y = 0; y <= Math.max(FLOOR, top); y++) {
            put(piece, x, y, z, rock(x, y, z));
        }
        if (inside > ROOM) {
            return;
        }
        put(piece, x, FLOOR, z, floor(x, z));
        for (int y = GROUND; y < GROUND + ceiling(inside); y++) {
            put(piece, x, y, z, AIR);
        }
        if (inside <= HOLE) {
            for (int y = GROUND; y <= top; y++) {
                put(piece, x, y, z, AIR);
            }
            // Unseen over the hole: light comes in, but no snow, and nobody falls through it.
            put(piece, x, top, z, SKYLIGHT);
        }
    }

    /** How many blocks high the room is, from the middle to the wall. */
    private static int ceiling(double fromMiddle) {
        return (int) Math.round(6 + 5 * Math.sqrt(Math.max(0, 1 - Math.pow(fromMiddle / ROOM, 2))));
    }

    /** The way in, level with the ground: four blocks wide and four high. */
    private static void mouth(TemplateBuilder piece) {
        int outside = SIZE_Z - MIDDLE_Z - 1;
        for (int z = (int) ROOM - 1; z <= outside; z++) {
            for (int x = -2; x <= 1; x++) {
                for (int y = 0; y < FLOOR; y++) {
                    put(piece, x, y, z, "minecraft:stone");
                }
                put(piece, x, FLOOR, z, z == outside ? "minecraft:stone_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]" : floor(x, z));
                for (int y = GROUND; y < GROUND + 4; y++) {
                    put(piece, x, y, z, AIR);
                }
            }
        }
        put(piece, -2, GROUND + 3, (int) ROOM + 1, "minecraft:lantern[hanging=true,waterlogged=false]");
    }

    /**
     * The pool in a niche at the back, one block deep and level with the floor. The curtain falls into its front row from water
     * shut in the rock over it, so none of it can run into the room.
     */
    private static void pool(TemplateBuilder piece) {
        for (int x = -POOL_HALF - 1; x <= POOL_HALF; x++) {
            boolean edge = x == -POOL_HALF - 1 || x == POOL_HALF;
            for (int z = CURTAIN_Z - 5; z <= CURTAIN_Z + 1; z++) {
                boolean niche = !edge && z >= CURTAIN_Z - 4 && z <= CURTAIN_Z;
                for (int y = 0; y <= GROUND + CURTAIN_HEIGHT + 1; y++) {
                    if (z == CURTAIN_Z + 1 && y >= GROUND && y < GROUND + CURTAIN_HEIGHT) {
                        if (!edge) {
                            put(piece, x, y, z, AIR);
                        }
                        continue;
                    }
                    put(piece, x, y, z, !niche || y < FLOOR || y >= GROUND + CURTAIN_HEIGHT ? rock(x, y, z) : y == FLOOR ? WATER : AIR);
                }
                // In threads, a block apart, so the xana can be seen behind it.
                if (niche && z == CURTAIN_Z && Math.floorMod(x, 2) == 1) {
                    put(piece, x, GROUND + CURTAIN_HEIGHT, z, WATER);
                    for (int y = GROUND; y < GROUND + CURTAIN_HEIGHT; y++) {
                        put(piece, x, y, z, FALLING_WATER);
                    }
                }
            }
        }
        put(piece, -POOL_HALF, FLOOR, CURTAIN_Z - 4, "minecraft:sea_lantern");
        put(piece, POOL_HALF - 1, FLOOR, CURTAIN_Z - 4, "minecraft:sea_lantern");
    }

    /** The four gaps of {@code cuelebre/default.json}, as in the test arena, between rough pillars; pale, worn floor marks each. */
    private static void gaps(TemplateBuilder piece) {
        for (Direction out : Direction.Plane.HORIZONTAL) {
            for (int along = GAP_AT - 1; along <= GAP_AT; along++) {
                for (int across = -1 - PILLAR_WIDTH; across < 1 + PILLAR_WIDTH; across++) {
                    int outward = out.getAxisDirection() == Direction.AxisDirection.POSITIVE ? along : -along - 1;
                    int x = out.getAxis() == Direction.Axis.X ? outward : across;
                    int z = out.getAxis() == Direction.Axis.X ? across : outward;
                    if (across >= -1 && across < 1) {
                        put(piece, x, FLOOR, z, "minecraft:smooth_sandstone");
                        continue;
                    }
                    int height = PILLAR_HEIGHT - (across == -1 - PILLAR_WIDTH || across == PILLAR_WIDTH ? 1 + Math.floorMod(x + z, 2) : 0);
                    for (int y = GROUND; y < GROUND + height; y++) {
                        put(piece, x, y, z, Math.floorMod(x * 3 + y + z * 5, 4) == 0 ? "minecraft:mossy_cobblestone" : "minecraft:tuff");
                    }
                }
            }
        }
    }

    /** Two steps of gold, and a few pieces that rolled away. */
    private static void heap(TemplateBuilder piece) {
        for (int x = -2; x <= 1; x++) {
            for (int z = -2; z <= 1; z++) {
                boolean corner = (x == -2 || x == 1) && (z == -2 || z == 1);
                if (!corner) {
                    put(piece, x, GROUND, z, GOLD);
                }
            }
        }
        for (int x = -1; x <= 0; x++) {
            for (int z = -1; z <= 0; z++) {
                put(piece, x, GROUND + 1, z, GOLD);
            }
        }
        for (int[] spot : new int[][]{{3, -4}, {-5, 2}, {4, 3}, {-3, -5}}) {
            put(piece, spot[0], FLOOR, spot[1], GOLD);
        }
    }

    /** Unseen light, so that every warning can be read and no monster comes out in the cave. */
    private static void lights(TemplateBuilder piece) {
        for (int[] spot : new int[][]{{9, 9}, {-10, 9}, {-10, -10}, {5, -10}, {11, 0}, {-12, 0}, {0, 11}, {0, -12}, {4, 4}, {-5, 4}, {-5, -5}, {4, -5}}) {
            put(piece, spot[0], GROUND + 2, spot[1], LIGHT);
        }
        for (int[] spot : new int[][]{{5, 5}, {-6, 5}, {-6, -6}, {5, -6}}) {
            put(piece, spot[0], GROUND + 7, spot[1], LIGHT);
        }
        put(piece, 0, GROUND + 3, CURTAIN_Z - 3, LIGHT);
    }

    private static int rough(int x, int z) {
        return Math.floorMod(x * 7 + z * 13 + x * z, 5) - 2;
    }

    private static String rock(int x, int y, int z) {
        return switch (Math.floorMod(x * 5 + y * 3 + z * 7 + x * z, 9)) {
            case 0 -> "minecraft:andesite";
            case 1, 2 -> "minecraft:tuff";
            case 3 -> "minecraft:cobblestone";
            case 4 -> "minecraft:mossy_cobblestone";
            default -> "minecraft:stone";
        };
    }

    private static String floor(int x, int z) {
        return switch (Math.floorMod(x * 3 + z * 11 + x * z, 7)) {
            case 0 -> "minecraft:cobblestone";
            case 1, 2 -> "minecraft:andesite";
            default -> "minecraft:stone";
        };
    }

    /** Whether the cave stands at this chunk on dry land that is not too steep for its rock. */
    public static boolean fitsAt(RegistryAccess registries, ChunkGenerator generator, RandomState random, StructureTemplateManager templates,
                                 long seed, LevelHeightAccessor height, ChunkPos chunk) {
        Structure cave = registries.registryOrThrow(Registries.STRUCTURE).get(KEY);
        if (cave == null) {
            return false;
        }
        StructureStart start = cave.generate(registries, generator, generator.getBiomeSource(), random, templates, seed, chunk, 0,
                height, biome -> true);
        return start.isValid() && TorreDelOro.flatAndDry(start.getPieces().getFirst().getBoundingBox(), generator, random, height, MAX_SLOPE);
    }
}
