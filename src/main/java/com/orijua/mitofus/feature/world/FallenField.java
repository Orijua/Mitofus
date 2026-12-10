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
 * The Field of the Fallen (Campo de los Caídos), where the Lord of the Bones rises: an old battlefield south of Covadonga,
 * toward where Sierra Morena will be (own design). One per world, at its fixed site. Broken walls, a fallen watchtower,
 * graves and bones around a cracked stone in the middle; a marker on the stone is where the boss rises at night
 * ({@link com.orijua.mitofus.feature.mob.FallenFieldRising}). Three helmeted skeletons keep watch, as in the camps.
 */
public final class FallenField {
    public static final ResourceLocation STRUCTURE = Mitofus.id("field_of_the_fallen");
    public static final ResourceKey<Structure> KEY = ResourceKey.create(Registries.STRUCTURE, STRUCTURE);
    public static final String FIELD = "field_of_the_fallen/field";
    /** Entity tag of the marker on the central stone. */
    public static final String STONE_TAG = Mitofus.MODID + ".fallen_field_stone";
    /** The piece is SIZE x SIZE; the stone is in its middle, so it is the middle of the piece however it is turned. */
    public static final int SIZE = 25;
    public static final int MIDDLE = SIZE / 2;
    private static final int HEIGHT = 9;
    private static final String AIR = "minecraft:air";
    /** A battlefield may lie on gentle hills: its 25 blocks may rise this much (the terrain is bearded to it). */
    private static final int MAX_SLOPE = 6;

    private FallenField() {
    }

    public static Map<String, TemplateBuilder> pieces() {
        Map<String, TemplateBuilder> pieces = new LinkedHashMap<>();
        pieces.put(FIELD, field());
        return pieces;
    }

    static TemplateBuilder field() {
        TemplateBuilder piece = new TemplateBuilder(SIZE, HEIGHT, SIZE);
        int last = SIZE - 1;
        for (int z = 0; z <= last; z++) {
            for (int x = 0; x <= last; x++) {
                int mix = Math.floorMod(x * 7 + z * 11 + x * z, 9);
                piece.set(x, 0, z, mix < 3 ? "minecraft:coarse_dirt" : mix < 5 ? "minecraft:gravel" : mix == 5 ? "minecraft:podzol"
                        : mix == 6 ? "minecraft:rooted_dirt" : "minecraft:dirt");
            }
        }
        piece.fill(0, 1, 0, last, HEIGHT - 1, last, AIR);
        brokenWalls(piece, last);
        watchtower(piece);
        graves(piece);
        remains(piece);
        stone(piece);
        piece.entity(MIDDLE - 5, 1, MIDDLE + 6, "minecraft:skeleton", CovadongaCamps.helmeted("minecraft:chainmail_helmet"));
        piece.entity(MIDDLE + 6, 1, MIDDLE - 4, "minecraft:skeleton", CovadongaCamps.helmeted("minecraft:iron_helmet"));
        piece.entity(MIDDLE + 3, 1, MIDDLE + 8, "minecraft:skeleton", CovadongaCamps.helmeted("minecraft:chainmail_helmet"));
        return piece;
    }

    /** Low walls of an old camp around the field, broken in many places, with a gap in the middle of each side. */
    private static void brokenWalls(TemplateBuilder piece, int last) {
        for (int i = 0; i <= last; i++) {
            int mix = Math.floorMod(i * 5 + 3, 7);
            if (mix == 0 || Math.abs(i - MIDDLE) <= 1) {
                continue;
            }
            String wall = mix <= 2 ? "minecraft:mossy_cobblestone_wall" : "minecraft:cobblestone_wall";
            piece.set(i, 1, 0, wall).set(i, 1, last, wall).set(0, 1, i, wall).set(last, 1, i, wall);
            if (mix == 4) {
                piece.set(i, 2, 0, wall).set(last, 2, i, wall);
            }
        }
    }

    /** A collapsed watchtower in the north-west corner: a ring of stone at different heights and fallen stones around. */
    private static void watchtower(TemplateBuilder piece) {
        int[] heights = {5, 4, 2, 1, 3};
        for (int i = 0; i < 5; i++) {
            for (int y = 1; y <= heights[i]; y++) {
                String block = Math.floorMod(i + y, 3) == 0 ? "minecraft:cracked_stone_bricks" : "minecraft:mossy_stone_bricks";
                piece.set(2 + i, y, 2, block);
                piece.set(2, y, 2 + i, Math.floorMod(i + y, 2) == 0 ? "minecraft:stone_bricks" : block);
            }
        }
        piece.set(6, 1, 6, "minecraft:mossy_stone_bricks").set(4, 1, 7, "minecraft:cracked_stone_bricks")
                .set(7, 1, 4, "minecraft:stone_brick_slab[type=bottom]").set(5, 1, 3, "minecraft:cobweb")
                .set(3, 2, 3, "minecraft:cobweb").set(3, 1, 3, "minecraft:skeleton_skull[rotation=5]");
    }

    /** A ring of graves around the stone, each a headstone and a mound. */
    private static void graves(TemplateBuilder piece) {
        int[][] around = {{-5, -2}, {-5, 2}, {5, -2}, {5, 2}, {-2, -5}, {2, -5}, {-2, 5}, {2, 5}, {-4, -4}, {4, 4}};
        for (int[] offset : around) {
            int x = MIDDLE + offset[0];
            int z = MIDDLE + offset[1];
            piece.set(x, 1, z, Math.floorMod(x + z, 3) == 0 ? "minecraft:cracked_stone_bricks" : "minecraft:mossy_stone_brick_wall")
                    .set(x, 0, z + 1, "minecraft:coarse_dirt")
                    .set(x, 1, z + 1, "minecraft:dead_bush");
        }
    }

    /** What is left of the battle: bones, broken spears (iron bars), dark banners and cobwebs. */
    private static void remains(TemplateBuilder piece) {
        int[][] bones = {{9, 3}, {17, 5}, {20, 14}, {15, 20}, {6, 18}, {4, 12}, {19, 9}, {11, 21}};
        for (int[] spot : bones) {
            piece.set(spot[0], 1, spot[1], Math.floorMod(spot[0], 2) == 0 ? "minecraft:bone_block[axis=x]" : "minecraft:bone_block[axis=z]");
        }
        int[][] spears = {{8, 15}, {16, 8}, {18, 18}, {6, 14}, {14, 4}};
        for (int[] spot : spears) {
            piece.set(spot[0], 1, spot[1], "minecraft:iron_bars").set(spot[0], 2, spot[1], "minecraft:iron_bars");
        }
        piece.set(21, 1, 3, "minecraft:dark_oak_fence").set(21, 2, 3, "minecraft:dark_oak_fence")
                .set(21, 3, 3, "minecraft:black_banner[rotation=4]")
                .set(3, 1, 21, "minecraft:dark_oak_fence").set(3, 2, 21, "minecraft:black_banner[rotation=12]")
                .set(13, 1, 18, "minecraft:cobweb").set(20, 1, 20, "minecraft:cobweb").set(10, 1, 6, "minecraft:cobweb")
                .set(17, 1, 16, "minecraft:skeleton_skull[rotation=3]").set(9, 1, 16, "minecraft:skeleton_skull[rotation=9]");
    }

    /** The cracked stone in the middle, on a 3x3 base of old stone, with the marker where the boss rises. */
    private static void stone(TemplateBuilder piece) {
        piece.fill(MIDDLE - 1, 0, MIDDLE - 1, MIDDLE + 1, 0, MIDDLE + 1, "minecraft:cracked_stone_bricks")
                .set(MIDDLE, 0, MIDDLE, "minecraft:chiseled_stone_bricks")
                .set(MIDDLE - 1, 0, MIDDLE - 1, "minecraft:mossy_stone_bricks")
                .set(MIDDLE + 1, 0, MIDDLE + 1, "minecraft:soul_soil")
                .set(MIDDLE - 1, 1, MIDDLE + 1, "minecraft:skeleton_skull[rotation=8]")
                .set(MIDDLE + 1, 1, MIDDLE - 1, "minecraft:wither_skeleton_skull[rotation=0]");
        CompoundTag marker = new CompoundTag();
        ListTag tags = new ListTag();
        tags.add(StringTag.valueOf(STONE_TAG));
        marker.put("Tags", tags);
        piece.entity(MIDDLE, 1, MIDDLE, "minecraft:marker", marker);
    }

    /** Whether the field stands at this chunk on dry, fairly flat land: what a fixed site asks of its place. */
    public static boolean fitsAt(RegistryAccess registries, ChunkGenerator generator, RandomState random, StructureTemplateManager templates,
                                 long seed, LevelHeightAccessor height, ChunkPos chunk) {
        Structure field = registries.registryOrThrow(Registries.STRUCTURE).get(KEY);
        if (field == null) {
            return false;
        }
        StructureStart start = field.generate(registries, generator, generator.getBiomeSource(), random, templates, seed, chunk, 0,
                height, biome -> true);
        return start.isValid() && TorreDelOro.flatAndDry(start.getPieces().getFirst().getBoundingBox(), generator, random, height, MAX_SLOPE);
    }
}
