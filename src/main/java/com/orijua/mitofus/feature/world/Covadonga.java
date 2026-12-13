package com.orijua.mitofus.feature.world;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.view.Talents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Covadonga, the village where the player starts as a blacksmith. The world's starting village: one per
 * new world, with the spawn on its square ({@link StartingVillage}). The place, Smith the blacksmith and the mountain
 * mine are; the layout, the chief and how the buildings look are our own design.
 * <p>
 * A square with a well and the firewood pile, and around it, joined by jigsaws: Smith's smithy and the tavern (north),
 * the chief's house (east), the mine (west) and the main street (south). Along the street: houses, two vegetable gardens
 * and a market stall, and the hermitage at its end. Every spot points at its own pool, so each building appears as many
 * times as it has spots. Everyone who lives there is a resident villager ({@link #resident()}).
 */
public final class Covadonga {
    public static final ResourceLocation STRUCTURE = Mitofus.id("covadonga");
    public static final String PLAZA = "covadonga/plaza";
    public static final String SMITHY = "covadonga/smithy";
    public static final String CHIEF_HOUSE = "covadonga/chief_house";
    public static final String HOUSE = "covadonga/house";
    public static final String GARDEN_HOUSE = "covadonga/garden_house";
    public static final String MINE = "covadonga/mine";
    public static final String STREET = "covadonga/street";
    public static final String TAVERN = "covadonga/tavern";
    public static final String STALL = "covadonga/stall";
    public static final String VEGETABLE_GARDEN = "covadonga/vegetable_garden";
    public static final String HERMITAGE = "covadonga/hermitage";
    /** The spots on each side of the main street, counted from the square: house, stall or garden by side. */
    static final String[] STREET_WEST = {"houses", "houses", "vegetable_garden", "houses", "houses"};
    static final String[] STREET_EAST = {"stall", "houses", "vegetable_garden", "houses", "houses"};
    /** Covadonga's blacksmith, the mod's blacksmith NPC under his name. */
    public static final String SMITH_NAME = "Smith";

    /** A spot on the square or the street where a building can stand. */
    private static final String PLAZA_JOINT = Mitofus.MODID + ":covadonga_plaza";
    /** Every building (and the street) joins its spot through a jigsaw with this name, in the middle of its front. */
    private static final String ENTRY = Mitofus.MODID + ":covadonga_entry";
    private static final String NO_POOL = "minecraft:empty";
    private static final String PATH = "minecraft:dirt_path";
    /** The roofs are slate, as in the mountain villages. */
    private static final String ROOF = "minecraft:deepslate_tile_stairs";
    static final String WOLFRAM_ORE = Mitofus.MODID + ":wolfram_ore";

    private Covadonga() {
    }

    /** Every piece by its template path (data/mitofus/structure/&lt;path&gt;.nbt). */
    public static Map<String, TemplateBuilder> pieces() {
        Map<String, TemplateBuilder> pieces = new LinkedHashMap<>();
        pieces.put(PLAZA, plaza());
        pieces.put(SMITHY, smithy());
        pieces.put(CHIEF_HOUSE, chiefHouse());
        pieces.put(HOUSE, house());
        pieces.put(GARDEN_HOUSE, gardenHouse());
        pieces.put(MINE, mine());
        pieces.put(STREET, street());
        pieces.put(TAVERN, tavern());
        pieces.put(STALL, stall());
        pieces.put(VEGETABLE_GARDEN, vegetableGarden());
        pieces.put(HERMITAGE, hermitage());
        return pieces;
    }

    /** 15x15 square: the well in the middle, Smith's firewood pile and a chopping block, four lamp posts. */
    static TemplateBuilder plaza() {
        TemplateBuilder piece = new TemplateBuilder(15, 6, 15)
                .fill(0, 0, 0, 14, 0, 14, PATH)
                .fill(0, 1, 0, 14, 5, 14, "minecraft:air")
                .fill(5, 0, 5, 9, 0, 9, "minecraft:cobblestone")
                // The well.
                .fill(6, 1, 6, 8, 1, 8, "minecraft:cobblestone")
                .set(7, 1, 7, "minecraft:water[level=0]")
                .fill(6, 2, 6, 6, 3, 6, "minecraft:oak_fence")
                .fill(8, 2, 6, 8, 3, 6, "minecraft:oak_fence")
                .fill(6, 2, 8, 6, 3, 8, "minecraft:oak_fence")
                .fill(8, 2, 8, 8, 3, 8, "minecraft:oak_fence")
                .fill(6, 4, 6, 8, 4, 8, "minecraft:oak_slab[type=bottom]")
                // Firewood: in the original design, Smith's first job for the player is chopping it.
                .fill(1, 1, 9, 2, 2, 11, "minecraft:oak_log[axis=z]")
                .set(4, 1, 12, "minecraft:oak_log[axis=y]");
        lampPost(piece, 4, 4);
        lampPost(piece, 10, 4);
        lampPost(piece, 4, 10);
        lampPost(piece, 10, 10);
        // The coachman and the storekeeper wait on the plaza's east side (own design: travel and storage).
        piece.entity(12, 1, 5, Mitofus.MODID + ":coachman", new CompoundTag());
        piece.entity(12, 1, 9, Mitofus.MODID + ":storekeeper", new CompoundTag());
        piece.jigsaw(3, 0, 0, "north_up", PLAZA_JOINT, ENTRY, pool("smithy"), PATH);
        piece.jigsaw(11, 0, 0, "north_up", PLAZA_JOINT, ENTRY, pool("tavern"), PATH);
        piece.jigsaw(7, 0, 14, "south_up", PLAZA_JOINT, ENTRY, pool("street"), PATH);
        piece.jigsaw(14, 0, 7, "east_up", PLAZA_JOINT, ENTRY, pool("chief_house"), PATH);
        piece.jigsaw(0, 0, 7, "west_up", PLAZA_JOINT, ENTRY, pool("mine"), PATH);
        return piece;
    }

    /** Smith's smithy: the mod's smithing anvil, a smelter under a smoking chimney, his tool chest, and Smith. */
    static TemplateBuilder smithy() {
        TemplateBuilder piece = new TemplateBuilder(7, 8, 9)
                .fill(0, 0, 0, 6, 0, 7, "minecraft:cobblestone")
                .fill(0, 0, 8, 6, 0, 8, PATH)
                .fill(0, 1, 0, 6, 7, 8, "minecraft:air");
        stoneWalls(piece, 0, 1, 0, 6, 1, 7);
        piece.walls(0, 2, 0, 6, 3, 7, "minecraft:spruce_planks");
        pillars(piece, 6, 7, "minecraft:stripped_spruce_log");
        gableRoof(piece, 0, 6, 0, 7, 4, "minecraft:spruce_planks");
        piece.fill(1, 4, 1, 1, 6, 1, "minecraft:bricks")
                .set(1, 7, 1, "minecraft:campfire[lit=true,signal_fire=false]")
                .set(0, 2, 3, "minecraft:glass_pane")
                .set(6, 2, 3, "minecraft:glass_pane")
                .set(1, 2, 7, "minecraft:glass_pane")
                .set(5, 2, 7, "minecraft:glass_pane")
                .set(1, 1, 1, Mitofus.MODID + ":smelter[facing=south]")
                .set(2, 1, 1, "minecraft:furnace[facing=south]")
                .chest(5, 1, 1, "south", "minecraft:chests/village/village_toolsmith")
                .set(4, 1, 1, "minecraft:barrel[facing=up]")
                .set(3, 1, 3, Mitofus.MODID + ":smithing_anvil")
                .set(5, 1, 3, "minecraft:grindstone[face=floor,facing=north]")
                .set(1, 1, 4, "minecraft:smithing_table")
                .set(1, 1, 5, "minecraft:water_cauldron[level=3]")
                .set(3, 3, 4, "minecraft:lantern[hanging=true]")
                // Outside: iron and firewood waiting by the door.
                .set(1, 1, 8, "minecraft:oak_log[axis=x]")
                .set(5, 1, 8, "minecraft:lantern[hanging=false]");
        door(piece, 3, 7, "minecraft:spruce_door");
        CompoundTag smith = new CompoundTag();
        smith.putString("CustomName", "{\"text\":\"" + SMITH_NAME + "\"}");
        piece.entity(3, 1, 5, Mitofus.MODID + ":blacksmith", smith);
        return front(piece, 3, 8);
    }

    /** The village chief's house, the biggest on the square: bed, bookshelves and a lectern, a table, and the chief. */
    static TemplateBuilder chiefHouse() {
        TemplateBuilder piece = new TemplateBuilder(9, 9, 9)
                .fill(0, 0, 0, 8, 0, 7, "minecraft:oak_planks")
                .fill(0, 0, 8, 8, 0, 8, PATH)
                .fill(0, 1, 0, 8, 8, 8, "minecraft:air");
        stoneWalls(piece, 0, 1, 0, 8, 3, 7);
        pillars(piece, 8, 7, "minecraft:stripped_dark_oak_log");
        piece.fill(1, 4, 1, 7, 4, 6, "minecraft:dark_oak_planks");
        gableRoof(piece, 0, 8, 0, 7, 4, "minecraft:dark_oak_planks");
        piece.set(2, 2, 7, "minecraft:glass_pane")
                .set(6, 2, 7, "minecraft:glass_pane")
                .set(0, 2, 3, "minecraft:glass_pane")
                .set(0, 2, 5, "minecraft:glass_pane")
                .set(8, 2, 3, "minecraft:glass_pane")
                .set(8, 2, 5, "minecraft:glass_pane")
                .set(4, 6, 7, "minecraft:glass_pane")
                .fill(5, 1, 1, 6, 2, 1, "minecraft:bookshelf")
                .set(7, 1, 1, "minecraft:lectern[facing=south]")
                .set(4, 1, 3, "minecraft:oak_fence")
                .set(4, 2, 3, "minecraft:oak_pressure_plate")
                .set(3, 1, 3, "minecraft:oak_stairs[facing=east]")
                .set(5, 1, 3, "minecraft:oak_stairs[facing=west]")
                .set(7, 1, 6, "minecraft:potted_azure_bluet")
                .set(1, 1, 6, "minecraft:chest[facing=east]")
                .fill(2, 1, 4, 6, 1, 6, "minecraft:red_carpet")
                .set(4, 3, 4, "minecraft:lantern[hanging=true]")
                .set(1, 1, 8, "minecraft:potted_red_tulip")
                .set(7, 1, 8, "minecraft:potted_red_tulip");
        bed(piece, 1, 1, "minecraft:red_bed");
        door(piece, 4, 7, "minecraft:dark_oak_door");
        piece.entity(4, 1, 5, Mitofus.MODID + ":village_chief", new CompoundTag());
        return front(piece, 4, 8);
    }

    /** A villager's house in the mountain style: mixed stone walls, a slate roof, bed, crafting table, barrel and pots. */
    static TemplateBuilder house() {
        TemplateBuilder piece = new TemplateBuilder(7, 8, 8)
                .fill(0, 0, 0, 6, 0, 6, "minecraft:spruce_planks")
                .fill(0, 0, 7, 6, 0, 7, PATH)
                .fill(0, 1, 0, 6, 7, 7, "minecraft:air");
        stoneWalls(piece, 0, 1, 0, 6, 3, 6);
        pillars(piece, 6, 6, "minecraft:stripped_spruce_log");
        piece.fill(1, 4, 1, 5, 4, 5, "minecraft:spruce_planks");
        gableRoof(piece, 0, 6, 0, 6, 4, "minecraft:spruce_planks");
        piece.set(1, 2, 6, "minecraft:glass_pane")
                .set(5, 2, 6, "minecraft:glass_pane")
                .set(0, 2, 3, "minecraft:glass_pane")
                .set(6, 2, 3, "minecraft:glass_pane")
                .set(3, 5, 6, "minecraft:glass_pane")
                .set(5, 1, 1, "minecraft:crafting_table")
                .set(5, 1, 2, "minecraft:barrel[facing=up]")
                .set(4, 1, 1, "minecraft:potted_poppy")
                .set(5, 1, 5, "minecraft:flower_pot")
                .fill(1, 1, 3, 2, 1, 4, "minecraft:brown_carpet")
                .set(3, 3, 3, "minecraft:lantern[hanging=true]")
                .set(1, 1, 7, "minecraft:potted_red_tulip")
                .set(5, 1, 7, "minecraft:potted_blue_orchid");
        bed(piece, 1, 1, "minecraft:white_bed");
        piece.entity(3, 1, 3, "minecraft:villager", resident());
        door(piece, 3, 6, "minecraft:spruce_door");
        return front(piece, 3, 7);
    }

    /**
     * The main street: 5 wide and 41 long, worn dirt with cobbles, and lamp posts. Five spots on each side, 8 blocks
     * apart, take 7-wide buildings ({@link #STREET_WEST}, {@link #STREET_EAST}); the hermitage closes its far end. Its
     * pool is rigid, like every piece, so the street and every building stand level with the square and can be walked to from
     * it; the structure's terrain adaptation (beard_box) levels and clears the ground around them (#426).
     */
    static TemplateBuilder street() {
        TemplateBuilder piece = new TemplateBuilder(5, 5, 41)
                .fill(0, 1, 0, 4, 4, 40, "minecraft:air");
        for (int z = 0; z <= 40; z++) {
            for (int x = 0; x <= 4; x++) {
                int mix = Math.floorMod(x * 13 + z * 7 + x * z, 9);
                boolean edge = x == 0 || x == 4;
                piece.set(x, 0, z, edge && mix < 3 ? "minecraft:coarse_dirt" : mix == 4 ? "minecraft:cobblestone" : PATH);
            }
        }
        lampPost(piece, 0, 8);
        lampPost(piece, 4, 16);
        lampPost(piece, 0, 24);
        lampPost(piece, 4, 32);
        lampPost(piece, 4, 0);
        lampPost(piece, 0, 0);
        for (int i = 0; i < STREET_WEST.length; i++) {
            int z = 36 - 8 * i;
            piece.jigsaw(0, 0, z, "west_up", PLAZA_JOINT, ENTRY, pool(STREET_WEST[i]), PATH);
            piece.jigsaw(4, 0, z, "east_up", PLAZA_JOINT, ENTRY, pool(STREET_EAST[i]), PATH);
        }
        piece.jigsaw(2, 0, 0, "north_up", PLAZA_JOINT, ENTRY, pool("hermitage"), PATH);
        return front(piece, 2, 40);
    }

    /**
     * The tavern, next to the smithy: stone below and timber above under a slate roof, a smoking chimney over the
     * hearth, a counter with barrels behind it, three tables with stools and candles, and the keeper.
     */
    static TemplateBuilder tavern() {
        TemplateBuilder piece = new TemplateBuilder(9, 10, 11)
                .fill(0, 0, 0, 8, 0, 9, "minecraft:spruce_planks")
                .fill(0, 0, 10, 8, 0, 10, PATH)
                .fill(0, 1, 0, 8, 9, 10, "minecraft:air");
        stoneWalls(piece, 0, 1, 0, 8, 1, 9);
        piece.walls(0, 2, 0, 8, 3, 9, "minecraft:spruce_planks");
        pillars(piece, 8, 9, "minecraft:stripped_dark_oak_log");
        piece.fill(0, 3, 0, 8, 3, 0, "minecraft:dark_oak_planks")
                .fill(0, 3, 9, 8, 3, 9, "minecraft:dark_oak_planks")
                .fill(1, 4, 1, 7, 4, 8, "minecraft:spruce_planks");
        gableRoof(piece, 0, 8, 0, 9, 4, "minecraft:spruce_planks");
        // The hearth and its chimney, in the back corner.
        piece.fill(7, 1, 1, 7, 8, 1, "minecraft:bricks")
                .set(7, 9, 1, "minecraft:campfire[lit=true,signal_fire=false]")
                .set(6, 1, 1, "minecraft:bricks")
                .set(7, 1, 2, "minecraft:bricks")
                .set(6, 2, 1, "minecraft:brick_slab[type=bottom]")
                .set(6, 1, 2, "minecraft:campfire[lit=true,signal_fire=false]")
                .set(5, 1, 2, "minecraft:iron_bars")
                .set(6, 1, 3, "minecraft:iron_bars")
                .set(0, 2, 3, "minecraft:glass_pane")
                .set(0, 2, 6, "minecraft:glass_pane")
                .set(8, 2, 3, "minecraft:glass_pane")
                .set(8, 2, 6, "minecraft:glass_pane")
                .set(2, 2, 9, "minecraft:glass_pane")
                .set(6, 2, 9, "minecraft:glass_pane")
                .set(4, 6, 9, "minecraft:glass_pane")
                // The counter, with the keeper and the barrels behind it.
                .fill(1, 1, 3, 4, 1, 3, "minecraft:stripped_spruce_log[axis=x]")
                .fill(1, 1, 1, 4, 1, 1, "minecraft:barrel[facing=south]")
                .fill(1, 2, 1, 2, 2, 1, "minecraft:barrel[facing=south]")
                .set(3, 2, 3, "minecraft:candle[candles=2,lit=true,waterlogged=false]")
                .set(1, 2, 3, "minecraft:flower_pot")
                .set(2, 3, 5, "minecraft:lantern[hanging=true]")
                .set(6, 3, 6, "minecraft:lantern[hanging=true]")
                .fill(3, 1, 5, 5, 1, 8, "minecraft:red_carpet")
                // Outside: a bench by the door and two lanterns.
                .set(1, 1, 10, "minecraft:spruce_stairs[facing=north]")
                .set(2, 1, 10, "minecraft:spruce_stairs[facing=north]")
                .set(7, 1, 10, "minecraft:barrel[facing=up]")
                .set(6, 1, 10, "minecraft:lantern[hanging=false]");
        table(piece, 6, 5);
        table(piece, 6, 8);
        table(piece, 2, 7);
        door(piece, 4, 9, "minecraft:spruce_door");
        piece.entity(3, 1, 2, "minecraft:villager", resident());
        return front(piece, 4, 10);
    }

    /** A market stall open to the street: a striped awning on log posts, a counter with produce, crates, and the seller. */
    static TemplateBuilder stall() {
        TemplateBuilder piece = new TemplateBuilder(5, 5, 6)
                .fill(0, 0, 0, 4, 0, 5, PATH)
                .fill(0, 0, 0, 4, 0, 2, "minecraft:spruce_planks")
                .fill(0, 1, 0, 4, 4, 5, "minecraft:air")
                .fill(0, 1, 0, 0, 3, 0, "minecraft:stripped_spruce_log")
                .fill(4, 1, 0, 4, 3, 0, "minecraft:stripped_spruce_log")
                .fill(0, 1, 3, 0, 2, 3, "minecraft:stripped_spruce_log")
                .fill(4, 1, 3, 4, 2, 3, "minecraft:stripped_spruce_log")
                // The awning: high at the back, dropping over the counter.
                .fill(0, 4, 0, 4, 4, 2, "minecraft:red_wool")
                .fill(1, 4, 0, 1, 4, 2, "minecraft:white_wool")
                .fill(3, 4, 0, 3, 4, 2, "minecraft:white_wool")
                .fill(0, 3, 3, 4, 3, 3, "minecraft:red_wool")
                .set(1, 3, 3, "minecraft:white_wool")
                .set(3, 3, 3, "minecraft:white_wool")
                .fill(1, 1, 3, 3, 1, 3, "minecraft:spruce_slab[type=top]")
                .set(1, 2, 3, "minecraft:pumpkin")
                .set(2, 2, 3, "minecraft:potted_dandelion")
                .set(3, 2, 3, "minecraft:melon")
                .set(1, 1, 0, "minecraft:barrel[facing=up]")
                .set(2, 1, 0, "minecraft:chest[facing=south]")
                .set(3, 1, 0, "minecraft:hay_block[axis=y]")
                .set(3, 2, 0, "minecraft:barrel[facing=up]")
                .set(0, 1, 5, "minecraft:hay_block[axis=x]")
                .set(4, 1, 5, "minecraft:composter[level=7]");
        piece.entity(2, 1, 1, "minecraft:villager", resident());
        return front(piece, 2, 5);
    }

    /**
     * A vegetable garden behind a fence with log corner posts: wheat, carrots, potatoes and beetroots around one water
     * source, a scarecrow, a composter, hay, and the gardener.
     */
    static TemplateBuilder vegetableGarden() {
        TemplateBuilder piece = new TemplateBuilder(7, 4, 9)
                .fill(0, 0, 0, 6, 0, 7, "minecraft:grass_block")
                .fill(0, 0, 8, 6, 0, 8, PATH)
                .fill(0, 1, 0, 6, 3, 8, "minecraft:air")
                .fill(1, 0, 1, 5, 0, 5, "minecraft:farmland[moisture=7]")
                .set(3, 0, 3, "minecraft:water[level=0]")
                .fill(1, 0, 6, 5, 0, 6, "minecraft:coarse_dirt")
                .fill(1, 1, 1, 5, 1, 1, "minecraft:wheat[age=6]")
                .fill(1, 1, 2, 5, 1, 2, "minecraft:carrots[age=5]")
                .fill(1, 1, 3, 5, 1, 3, "minecraft:potatoes[age=6]")
                .set(3, 1, 3, "minecraft:lily_pad")
                .fill(1, 1, 4, 5, 1, 4, "minecraft:beetroots[age=2]")
                .fill(1, 1, 5, 5, 1, 5, "minecraft:wheat[age=4]")
                .walls(0, 1, 0, 6, 1, 7, "minecraft:spruce_fence")
                .set(3, 1, 7, "minecraft:spruce_fence_gate[facing=south,in_wall=false,open=false,powered=false]")
                .set(0, 1, 0, "minecraft:spruce_log")
                .set(6, 1, 0, "minecraft:spruce_log")
                .set(0, 1, 7, "minecraft:spruce_log")
                .set(6, 1, 7, "minecraft:spruce_log")
                .set(0, 2, 7, "minecraft:lantern[hanging=false]")
                .set(6, 2, 7, "minecraft:lantern[hanging=false]")
                .set(5, 1, 6, "minecraft:composter[level=3]")
                .set(4, 1, 6, "minecraft:hay_block[axis=x]")
                // The scarecrow, in the middle of the wheat at the back.
                .set(3, 1, 1, "minecraft:spruce_fence")
                .set(3, 2, 1, "minecraft:hay_block[axis=y]")
                .set(3, 3, 1, "minecraft:carved_pumpkin[facing=south]");
        piece.entity(1, 1, 6, "minecraft:villager", resident());
        return front(piece, 3, 8);
    }

    /**
     * The hermitage at the end of the street: stone with buttresses, a slate roof, a belfry with its bell over the door,
     * pews along a carpet to a small altar with candles, and coloured windows.
     */
    static TemplateBuilder hermitage() {
        TemplateBuilder piece = new TemplateBuilder(9, 11, 13)
                .fill(0, 0, 0, 8, 0, 11, "minecraft:stone_bricks")
                .fill(0, 0, 12, 8, 0, 12, PATH)
                .fill(0, 1, 0, 8, 10, 12, "minecraft:air");
        // Nave walls on x 1..7; buttresses outside them.
        stoneWalls(piece, 1, 1, 0, 7, 4, 10);
        piece.walls(1, 1, 0, 7, 1, 10, "minecraft:stone_bricks");
        for (int z : new int[]{0, 4, 7, 10}) {
            piece.fill(0, 1, z, 0, 2, z, "minecraft:stone_bricks").set(0, 3, z, "minecraft:stone_brick_stairs[facing=east]")
                    .fill(8, 1, z, 8, 2, z, "minecraft:stone_bricks").set(8, 3, z, "minecraft:stone_brick_stairs[facing=west]");
        }
        gableRoof(piece, 1, 7, 0, 10, 5, "minecraft:stone_bricks");
        // The belfry over the door, with its bell, and a stone cross on top.
        piece.fill(3, 8, 10, 5, 9, 10, "minecraft:stone_bricks")
                .fill(3, 8, 11, 5, 8, 11, "minecraft:stone_brick_slab[type=top]")
                .set(4, 8, 10, "minecraft:air")
                .set(4, 8, 11, "minecraft:bell[attachment=ceiling,facing=south,powered=false]")
                .set(4, 9, 11, "minecraft:stone_bricks")
                .set(4, 10, 10, "minecraft:stone_brick_wall")
                .set(1, 2, 3, "minecraft:yellow_stained_glass_pane")
                .set(1, 2, 7, "minecraft:yellow_stained_glass_pane")
                .set(7, 2, 3, "minecraft:yellow_stained_glass_pane")
                .set(7, 2, 7, "minecraft:yellow_stained_glass_pane")
                .set(4, 3, 0, "minecraft:orange_stained_glass_pane")
                .set(4, 6, 10, "minecraft:orange_stained_glass_pane")
                // The altar.
                .fill(3, 1, 1, 5, 1, 1, "minecraft:chiseled_stone_bricks")
                .set(3, 2, 1, "minecraft:candle[candles=2,lit=true,waterlogged=false]")
                .set(5, 2, 1, "minecraft:candle[candles=2,lit=true,waterlogged=false]")
                .set(4, 2, 1, "minecraft:potted_lily_of_the_valley")
                .fill(4, 1, 2, 4, 1, 9, "minecraft:red_carpet")
                .set(2, 4, 3, "minecraft:lantern[hanging=true]")
                .set(6, 4, 7, "minecraft:lantern[hanging=true]")
                // Steps up to the door.
                .set(3, 1, 11, "minecraft:stone_brick_stairs[facing=west]")
                .set(5, 1, 11, "minecraft:stone_brick_stairs[facing=east]")
                .set(2, 1, 12, "minecraft:potted_white_tulip")
                .set(6, 1, 12, "minecraft:potted_white_tulip");
        for (int z : new int[]{4, 6, 8}) {
            piece.fill(2, 1, z, 3, 1, z, "minecraft:spruce_stairs[facing=south]")
                    .fill(5, 1, z, 6, 1, z, "minecraft:spruce_stairs[facing=south]");
        }
        door(piece, 4, 10, "minecraft:spruce_door");
        piece.entity(4, 1, 3, "minecraft:villager", resident());
        return front(piece, 4, 12);
    }

    /** A table (a fence under a pressure plate) with a stool (a stair) on each side along x. */
    private static void table(TemplateBuilder piece, int x, int z) {
        piece.set(x, 1, z, "minecraft:oak_fence")
                .set(x, 2, z, "minecraft:oak_pressure_plate")
                .set(x - 1, 1, z, "minecraft:spruce_stairs[facing=west]")
                .set(x + 1, 1, z, "minecraft:spruce_stairs[facing=east]");
    }

    /** A resident of Covadonga: stays in the village and hides a talent (the scene,; that all hide one is own design; see view.Talents). */
    static CompoundTag resident() {
        CompoundTag villager = new CompoundTag();
        villager.putBoolean("PersistenceRequired", true);
        ListTag tags = new ListTag();
        tags.add(StringTag.valueOf(Talents.COVADONGA_RESIDENT));
        villager.put("Tags", tags);
        return villager;
    }

    /** A smaller timber-framed house with a fenced flower garden in front. */
    static TemplateBuilder gardenHouse() {
        TemplateBuilder piece = new TemplateBuilder(7, 8, 10)
                .fill(0, 0, 0, 6, 0, 5, "minecraft:spruce_planks")
                .fill(0, 0, 6, 6, 0, 9, "minecraft:grass_block")
                .fill(3, 0, 6, 3, 0, 9, PATH)
                .fill(0, 1, 0, 6, 7, 9, "minecraft:air");
        stoneWalls(piece, 0, 1, 0, 6, 1, 5);
        piece.walls(0, 2, 0, 6, 3, 5, "minecraft:white_terracotta");
        pillars(piece, 6, 5, "minecraft:dark_oak_log");
        piece.fill(1, 4, 1, 5, 4, 4, "minecraft:dark_oak_planks");
        gableRoof(piece, 0, 6, 0, 5, 4, "minecraft:dark_oak_planks");
        piece.fill(0, 3, 0, 6, 3, 0, "minecraft:dark_oak_planks")
                .fill(0, 3, 5, 6, 3, 5, "minecraft:dark_oak_planks")
                .set(1, 2, 5, "minecraft:glass_pane")
                .set(5, 2, 5, "minecraft:glass_pane")
                .set(0, 2, 2, "minecraft:glass_pane")
                .set(6, 2, 2, "minecraft:glass_pane")
                .set(1, 1, 1, "minecraft:cauldron")
                .set(1, 1, 3, "minecraft:barrel[facing=up]")
                .set(3, 3, 2, "minecraft:lantern[hanging=true]")
                // The garden.
                .fill(0, 1, 6, 0, 1, 8, "minecraft:oak_fence")
                .fill(6, 1, 6, 6, 1, 8, "minecraft:oak_fence")
                .fill(0, 1, 9, 2, 1, 9, "minecraft:oak_fence")
                .fill(4, 1, 9, 6, 1, 9, "minecraft:oak_fence")
                .set(1, 1, 6, "minecraft:poppy")
                .set(1, 1, 7, "minecraft:oxeye_daisy")
                .set(2, 1, 7, "minecraft:dandelion")
                .set(4, 1, 7, "minecraft:cornflower")
                .set(5, 1, 7, "minecraft:allium")
                .set(5, 1, 8, "minecraft:rose_bush[half=lower]")
                .set(5, 2, 8, "minecraft:rose_bush[half=upper]")
                .set(1, 1, 8, "minecraft:azure_bluet")
                .set(5, 1, 6, "minecraft:composter[level=0]")
                .set(0, 2, 9, "minecraft:lantern[hanging=false]")
                .set(6, 2, 9, "minecraft:lantern[hanging=false]");
        bed(piece, 5, 1, "minecraft:light_blue_bed");
        piece.entity(3, 1, 3, "minecraft:villager", resident());
        door(piece, 3, 5, "minecraft:spruce_door");
        return front(piece, 3, 9);
    }

    /**
     * The mountain mine. A rocky mound with a propped tunnel, rails and a minecart,
     * and iron, coal and wolfram in the walls of the room at the back. It stays above ground: villages adapt the terrain
     * around their pieces (beard_box), which would dig a crater over a piece that went underground.
     */
    static TemplateBuilder mine() {
        TemplateBuilder piece = new TemplateBuilder(11, 8, 12);
        rock(piece, 0, 0, 0, 10, 3, 9);
        rock(piece, 1, 4, 0, 9, 4, 8);
        rock(piece, 2, 5, 0, 8, 5, 7);
        rock(piece, 3, 6, 1, 7, 6, 6);
        rock(piece, 4, 7, 2, 6, 7, 5);
        piece.fill(0, 0, 10, 10, 0, 11, "minecraft:coarse_dirt")
                .fill(4, 0, 10, 6, 0, 11, PATH)
                .fill(0, 1, 10, 10, 7, 11, "minecraft:air")
                // Tunnel and the room at the back.
                .fill(4, 1, 2, 6, 3, 9, "minecraft:air")
                .fill(2, 1, 1, 8, 3, 4, "minecraft:air")
                .fill(5, 1, 2, 5, 1, 9, "minecraft:rail[shape=north_south]")
                // Props: at the mouth and half way in.
                .fill(3, 1, 9, 3, 3, 9, "minecraft:oak_log")
                .fill(7, 1, 9, 7, 3, 9, "minecraft:oak_log")
                .fill(3, 4, 9, 7, 4, 9, "minecraft:oak_planks")
                .fill(3, 1, 6, 3, 3, 6, "minecraft:oak_log")
                .fill(7, 1, 6, 7, 3, 6, "minecraft:oak_log")
                .fill(3, 4, 6, 7, 4, 6, "minecraft:oak_planks")
                .set(5, 3, 7, "minecraft:lantern[hanging=true]")
                .set(5, 3, 3, "minecraft:lantern[hanging=true]");
        int[][] iron = {{1, 2, 2}, {1, 1, 3}, {9, 1, 2}, {9, 2, 3}, {3, 2, 0}, {5, 1, 0}, {7, 2, 0}, {4, 4, 2}, {6, 4, 3},
                {3, 2, 7}, {7, 1, 8}};
        for (int[] ore : iron) {
            piece.set(ore[0], ore[1], ore[2], "minecraft:iron_ore");
        }
        int[][] coal = {{1, 3, 1}, {9, 3, 4}, {2, 4, 3}, {7, 4, 1}};
        for (int[] ore : coal) {
            piece.set(ore[0], ore[1], ore[2], "minecraft:coal_ore");
        }
        // Wolfram: the ore Smith teaches the player to smelt, always some here for its quest.
        int[][] wolfram = {{2, 1, 0}, {8, 1, 0}, {1, 2, 4}, {9, 1, 4}, {3, 4, 4}};
        for (int[] ore : wolfram) {
            piece.set(ore[0], ore[1], ore[2], WOLFRAM_ORE);
        }
        piece.entity(5, 1, 2, "minecraft:minecart", new CompoundTag());
        return front(piece, 5, 11);
    }

    private static String pool(String name) {
        return Mitofus.MODID + ":covadonga/" + name;
    }

    private static void lampPost(TemplateBuilder piece, int x, int z) {
        piece.fill(x, 1, z, x, 2, z, "minecraft:oak_fence").set(x, 3, z, "minecraft:lantern");
    }

    /** Log pillars on the four corners of a building whose walls run from (0, 0) to (maxX, maxZ), floors 1 to 3. */
    private static void pillars(TemplateBuilder piece, int maxX, int maxZ, String log) {
        for (int[] corner : new int[][]{{0, 0}, {maxX, 0}, {0, maxZ}, {maxX, maxZ}}) {
            piece.fill(corner[0], 1, corner[1], corner[0], 3, corner[1], log);
        }
    }

    /** A two-block door in the south wall, opening outwards to the front. */
    private static void door(TemplateBuilder piece, int x, int z, String door) {
        piece.set(x, 1, z, door + "[facing=south,half=lower,hinge=left,open=false]")
                .set(x, 2, z, door + "[facing=south,half=upper,hinge=left,open=false]");
    }

    /** A bed with its head at (x, 1, z) and its foot one block south. */
    private static void bed(TemplateBuilder piece, int x, int z, String bed) {
        piece.set(x, 1, z, bed + "[facing=north,part=head]").set(x, 1, z + 1, bed + "[facing=north,part=foot]");
    }

    /**
     * A gable roof of slate (deepslate tile stairs) over the walls from minX to maxX, its ridge along z, its eaves at
     * {@code y}. The gable ends at minZ and maxZ are filled with {@code gable}; the inside stays as it was.
     */
    private static void gableRoof(TemplateBuilder piece, int minX, int maxX, int minZ, int maxZ, int y, String gable) {
        int k = 0;
        for (; minX + k < maxX - k; k++) {
            piece.fill(minX + k, y + k, minZ, minX + k, y + k, maxZ, ROOF + "[facing=east,half=bottom,shape=straight]")
                    .fill(maxX - k, y + k, minZ, maxX - k, y + k, maxZ, ROOF + "[facing=west,half=bottom,shape=straight]");
            if (minX + k + 1 <= maxX - k - 1) {
                piece.fill(minX + k + 1, y + k, minZ, maxX - k - 1, y + k, minZ, gable)
                        .fill(minX + k + 1, y + k, maxZ, maxX - k - 1, y + k, maxZ, gable);
            }
        }
        if (minX + k == maxX - k) {
            piece.fill(minX + k, y + k, minZ, minX + k, y + k, maxZ, "minecraft:deepslate_tile_slab[type=bottom]");
        }
    }

    /** Walls of mixed stone (the sides of the box only), always the same for the same position. */
    private static void stoneWalls(TemplateBuilder piece, int x1, int y1, int z1, int x2, int y2, int z2) {
        for (int y = y1; y <= y2; y++) {
            for (int z = z1; z <= z2; z++) {
                for (int x = x1; x <= x2; x++) {
                    if (x == x1 || x == x2 || z == z1 || z == z2) {
                        int mix = Math.floorMod(x * 31 + y * 17 + z * 7, 7);
                        piece.set(x, y, z, mix == 3 ? "minecraft:andesite" : mix == 4 ? "minecraft:mossy_cobblestone"
                                : mix == 5 ? "minecraft:stone" : "minecraft:cobblestone");
                    }
                }
            }
        }
    }

    /** Mixed stone, andesite and cobblestone, always the same for the same position. */
    private static void rock(TemplateBuilder piece, int x1, int y1, int z1, int x2, int y2, int z2) {
        for (int y = y1; y <= y2; y++) {
            for (int z = z1; z <= z2; z++) {
                for (int x = x1; x <= x2; x++) {
                    int mix = Math.floorMod(x * 31 + y * 17 + z * 7, 5);
                    piece.set(x, y, z, mix == 3 ? "minecraft:andesite" : mix == 4 ? "minecraft:cobblestone" : "minecraft:stone");
                }
            }
        }
    }

    /** The jigsaw that joins a building to the square: in the middle of its front row, facing out. */
    private static TemplateBuilder front(TemplateBuilder piece, int x, int z) {
        return piece.jigsaw(x, 0, z, "south_up", ENTRY, PLAZA_JOINT, NO_POOL, PATH);
    }
}
