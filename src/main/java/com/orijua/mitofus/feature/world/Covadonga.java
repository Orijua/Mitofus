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
 * Covadonga, the village where Cid starts as a blacksmith. The world's starting village: one per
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
                // Firewood: in the original design, Smith's first job for Cid is chopping it.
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
        TemplateBuilder piece = new TemplateBuilder(7, 7, 9)
                .fill(0, 0, 0, 6, 0, 7, "minecraft:cobblestone")
                .fill(0, 0, 8, 6, 0, 8, PATH)
                .fill(0, 1, 0, 6, 6, 8, "minecraft:air")
                .walls(0, 1, 0, 6, 1, 7, "minecraft:cobblestone")
                .walls(0, 2, 0, 6, 3, 7, "minecraft:spruce_planks")
                .fill(0, 4, 0, 6, 4, 7, "minecraft:spruce_planks")
                .fill(1, 5, 1, 5, 5, 6, "minecraft:spruce_slab[type=bottom]")
                .fill(1, 4, 1, 1, 5, 1, "minecraft:bricks")
                .set(1, 6, 1, "minecraft:campfire[lit=true,signal_fire=false]")
                .set(0, 2, 3, "minecraft:glass_pane")
                .set(6, 2, 3, "minecraft:glass_pane")
                .set(1, 2, 7, "minecraft:glass_pane")
                .set(5, 2, 7, "minecraft:glass_pane")
                .set(1, 1, 1, Mitofus.MODID + ":smelter[facing=south]")
                .set(2, 1, 1, "minecraft:furnace[facing=south]")
                .chest(5, 1, 1, "south", "minecraft:chests/village/village_toolsmith")
                .set(3, 1, 3, Mitofus.MODID + ":smithing_anvil")
                .set(5, 1, 3, "minecraft:grindstone[face=floor,facing=north]")
                .set(1, 1, 4, "minecraft:smithing_table")
                .set(3, 3, 4, "minecraft:lantern[hanging=true]");
        pillars(piece, 6, 7, "minecraft:spruce_log");
        door(piece, 3, 7, "minecraft:spruce_door");
        CompoundTag smith = new CompoundTag();
        smith.putString("CustomName", "{\"text\":\"" + SMITH_NAME + "\"}");
        piece.entity(3, 1, 5, Mitofus.MODID + ":blacksmith", smith);
        return front(piece, 3, 8);
    }

    /** The village chief's house: bed, bookshelves and a lectern, a table, and the chief. */
    static TemplateBuilder chiefHouse() {
        TemplateBuilder piece = new TemplateBuilder(9, 7, 9)
                .fill(0, 0, 0, 8, 0, 7, "minecraft:oak_planks")
                .fill(0, 0, 8, 8, 0, 8, PATH)
                .fill(0, 1, 0, 8, 6, 8, "minecraft:air")
                .walls(0, 1, 0, 8, 1, 7, "minecraft:stone_bricks")
                .walls(0, 2, 0, 8, 3, 7, "minecraft:oak_planks")
                .fill(0, 4, 0, 8, 4, 7, "minecraft:oak_planks")
                .fill(1, 5, 0, 7, 5, 7, "minecraft:dark_oak_planks")
                .fill(3, 6, 0, 5, 6, 7, "minecraft:dark_oak_slab[type=bottom]")
                .set(2, 2, 7, "minecraft:glass_pane")
                .set(6, 2, 7, "minecraft:glass_pane")
                .set(0, 2, 3, "minecraft:glass_pane")
                .set(0, 2, 5, "minecraft:glass_pane")
                .set(8, 2, 3, "minecraft:glass_pane")
                .set(8, 2, 5, "minecraft:glass_pane")
                .fill(5, 1, 1, 6, 2, 1, "minecraft:bookshelf")
                .set(7, 1, 1, "minecraft:lectern[facing=south]")
                .set(4, 1, 3, "minecraft:oak_fence")
                .set(4, 2, 3, "minecraft:oak_pressure_plate")
                .set(3, 1, 3, "minecraft:oak_stairs[facing=east]")
                .set(5, 1, 3, "minecraft:oak_stairs[facing=west]")
                .set(4, 3, 4, "minecraft:lantern[hanging=true]");
        bed(piece, 1, 1, "minecraft:red_bed");
        pillars(piece, 8, 7, "minecraft:oak_log");
        door(piece, 4, 7, "minecraft:oak_door");
        piece.entity(4, 1, 5, Mitofus.MODID + ":village_chief", new CompoundTag());
        return front(piece, 4, 8);
    }

    /** A villager's house: bed, crafting table, barrel. */
    static TemplateBuilder house() {
        TemplateBuilder piece = new TemplateBuilder(7, 6, 8)
                .fill(0, 0, 0, 6, 0, 6, "minecraft:oak_planks")
                .fill(0, 0, 7, 6, 0, 7, PATH)
                .fill(0, 1, 0, 6, 5, 7, "minecraft:air")
                .walls(0, 1, 0, 6, 1, 6, "minecraft:cobblestone")
                .walls(0, 2, 0, 6, 3, 6, "minecraft:oak_planks")
                .fill(0, 4, 0, 6, 4, 6, "minecraft:spruce_planks")
                .fill(1, 5, 0, 5, 5, 6, "minecraft:spruce_slab[type=bottom]")
                .set(1, 2, 6, "minecraft:glass_pane")
                .set(5, 2, 6, "minecraft:glass_pane")
                .set(0, 2, 3, "minecraft:glass_pane")
                .set(6, 2, 3, "minecraft:glass_pane")
                .set(5, 1, 1, "minecraft:crafting_table")
                .set(5, 1, 2, "minecraft:barrel[facing=up]")
                .set(4, 1, 1, "minecraft:potted_poppy")
                .set(3, 3, 3, "minecraft:lantern[hanging=true]");
        bed(piece, 1, 1, "minecraft:white_bed");
        piece.entity(3, 1, 3, "minecraft:villager", resident());
        pillars(piece, 6, 6, "minecraft:oak_log");
        door(piece, 3, 6, "minecraft:oak_door");
        return front(piece, 3, 7);
    }

    /**
     * The main street: 5 wide and 41 long, with lamp posts. Five spots on each side, 8 blocks apart, take 7-wide
     * buildings ({@link #STREET_WEST}, {@link #STREET_EAST}); the hermitage closes its far end.
     */
    static TemplateBuilder street() {
        TemplateBuilder piece = new TemplateBuilder(5, 5, 41)
                .fill(0, 0, 0, 4, 0, 40, PATH)
                .fill(0, 1, 0, 4, 4, 40, "minecraft:air");
        lampPost(piece, 0, 8);
        lampPost(piece, 4, 16);
        lampPost(piece, 0, 24);
        lampPost(piece, 4, 32);
        for (int i = 0; i < STREET_WEST.length; i++) {
            int z = 36 - 8 * i;
            piece.jigsaw(0, 0, z, "west_up", PLAZA_JOINT, ENTRY, pool(STREET_WEST[i]), PATH);
            piece.jigsaw(4, 0, z, "east_up", PLAZA_JOINT, ENTRY, pool(STREET_EAST[i]), PATH);
        }
        piece.jigsaw(2, 0, 0, "north_up", PLAZA_JOINT, ENTRY, pool("hermitage"), PATH);
        return front(piece, 2, 40);
    }

    /** The tavern, next to the smithy: a counter with barrels behind it, three tables with stools, and the keeper. */
    static TemplateBuilder tavern() {
        TemplateBuilder piece = new TemplateBuilder(9, 8, 11)
                .fill(0, 0, 0, 8, 0, 9, "minecraft:spruce_planks")
                .fill(0, 0, 10, 8, 0, 10, PATH)
                .fill(0, 1, 0, 8, 7, 10, "minecraft:air")
                .walls(0, 1, 0, 8, 1, 9, "minecraft:stone_bricks")
                .walls(0, 2, 0, 8, 3, 9, "minecraft:spruce_planks")
                .fill(0, 4, 0, 8, 4, 9, "minecraft:spruce_planks")
                .fill(1, 5, 0, 7, 5, 9, "minecraft:dark_oak_planks")
                .fill(2, 6, 0, 6, 6, 9, "minecraft:dark_oak_planks")
                .fill(3, 7, 0, 5, 7, 9, "minecraft:dark_oak_slab[type=bottom]")
                .set(0, 2, 3, "minecraft:glass_pane")
                .set(0, 2, 6, "minecraft:glass_pane")
                .set(8, 2, 3, "minecraft:glass_pane")
                .set(8, 2, 6, "minecraft:glass_pane")
                .set(2, 2, 9, "minecraft:glass_pane")
                .set(6, 2, 9, "minecraft:glass_pane")
                // The counter, with the keeper and the barrels behind it.
                .fill(1, 1, 3, 4, 1, 3, "minecraft:stripped_spruce_log[axis=x]")
                .fill(1, 1, 1, 4, 1, 1, "minecraft:barrel[facing=up]")
                .set(1, 2, 1, "minecraft:barrel[facing=up]")
                .set(7, 1, 1, "minecraft:crafting_table")
                .set(2, 3, 5, "minecraft:lantern[hanging=true]")
                .set(6, 3, 5, "minecraft:lantern[hanging=true]");
        table(piece, 6, 3);
        table(piece, 6, 7);
        table(piece, 2, 7);
        pillars(piece, 8, 9, "minecraft:spruce_log");
        door(piece, 4, 9, "minecraft:spruce_door");
        piece.entity(3, 1, 2, "minecraft:villager", resident());
        return front(piece, 4, 10);
    }

    /** A market stall open to the street: a striped awning on posts, a counter with produce, and the seller. */
    static TemplateBuilder stall() {
        TemplateBuilder piece = new TemplateBuilder(5, 5, 6)
                .fill(0, 0, 0, 4, 0, 5, PATH)
                .fill(0, 1, 0, 4, 4, 5, "minecraft:air")
                .fill(0, 1, 0, 0, 3, 0, "minecraft:oak_fence")
                .fill(4, 1, 0, 4, 3, 0, "minecraft:oak_fence")
                .fill(0, 1, 3, 0, 3, 3, "minecraft:oak_fence")
                .fill(4, 1, 3, 4, 3, 3, "minecraft:oak_fence")
                .fill(0, 4, 0, 4, 4, 3, "minecraft:red_wool")
                .fill(1, 4, 0, 1, 4, 3, "minecraft:white_wool")
                .fill(3, 4, 0, 3, 4, 3, "minecraft:white_wool")
                .fill(1, 1, 3, 3, 1, 3, "minecraft:spruce_slab[type=top]")
                .set(1, 2, 3, "minecraft:pumpkin")
                .set(3, 2, 3, "minecraft:melon")
                .set(1, 1, 0, "minecraft:barrel[facing=up]")
                .set(3, 1, 0, "minecraft:hay_block[axis=y]");
        piece.entity(2, 1, 1, "minecraft:villager", resident());
        return front(piece, 2, 5);
    }

    /** A fenced vegetable garden: wheat, carrots, potatoes and beetroots around one water source, a composter, the gardener. */
    static TemplateBuilder vegetableGarden() {
        TemplateBuilder piece = new TemplateBuilder(7, 3, 9)
                .fill(0, 0, 0, 6, 0, 7, "minecraft:grass_block")
                .fill(0, 0, 8, 6, 0, 8, PATH)
                .fill(0, 1, 0, 6, 2, 8, "minecraft:air")
                .fill(1, 0, 1, 5, 0, 5, "minecraft:farmland[moisture=7]")
                .set(3, 0, 3, "minecraft:water[level=0]")
                .fill(1, 0, 6, 5, 0, 6, PATH)
                .fill(1, 1, 1, 5, 1, 1, "minecraft:wheat[age=5]")
                .fill(1, 1, 2, 5, 1, 2, "minecraft:carrots[age=5]")
                .fill(1, 1, 3, 5, 1, 3, "minecraft:potatoes[age=5]")
                .set(3, 1, 3, "minecraft:air")
                .fill(1, 1, 4, 5, 1, 4, "minecraft:beetroots[age=2]")
                .fill(1, 1, 5, 5, 1, 5, "minecraft:wheat[age=3]")
                .walls(0, 1, 0, 6, 1, 7, "minecraft:oak_fence")
                .set(3, 1, 7, "minecraft:oak_fence_gate[facing=south,in_wall=false,open=false,powered=false]")
                .set(5, 1, 0, "minecraft:composter[level=0]");
        piece.entity(1, 1, 6, "minecraft:villager", resident());
        return front(piece, 3, 8);
    }

    /** The hermitage at the end of the street: stone, pews facing a small altar with candles, and a bell over the door. */
    static TemplateBuilder hermitage() {
        TemplateBuilder piece = new TemplateBuilder(7, 9, 12)
                .fill(0, 0, 0, 6, 0, 10, "minecraft:stone_bricks")
                .fill(0, 0, 11, 6, 0, 11, PATH)
                .fill(0, 1, 0, 6, 8, 11, "minecraft:air")
                .walls(0, 1, 0, 6, 4, 10, "minecraft:cobblestone")
                .fill(0, 5, 0, 6, 5, 10, "minecraft:spruce_planks")
                .fill(1, 6, 0, 5, 6, 10, "minecraft:spruce_planks")
                .fill(2, 7, 0, 4, 7, 10, "minecraft:spruce_slab[type=bottom]")
                // The belfry over the door.
                .fill(2, 6, 10, 4, 8, 10, "minecraft:stone_bricks")
                .set(3, 7, 10, "minecraft:bell[attachment=ceiling,facing=south,powered=false]")
                .set(0, 2, 3, "minecraft:yellow_stained_glass_pane")
                .set(0, 2, 7, "minecraft:yellow_stained_glass_pane")
                .set(6, 2, 3, "minecraft:yellow_stained_glass_pane")
                .set(6, 2, 7, "minecraft:yellow_stained_glass_pane")
                .set(3, 1, 1, "minecraft:chiseled_stone_bricks")
                .set(3, 2, 1, "minecraft:candle[candles=3,lit=true,waterlogged=false]")
                .set(3, 4, 5, "minecraft:lantern[hanging=true]");
        for (int z : new int[]{4, 6, 8}) {
            piece.fill(1, 1, z, 2, 1, z, "minecraft:spruce_stairs[facing=south]")
                    .fill(4, 1, z, 5, 1, z, "minecraft:spruce_stairs[facing=south]");
        }
        door(piece, 3, 10, "minecraft:spruce_door");
        piece.entity(3, 1, 2, "minecraft:villager", resident());
        return front(piece, 3, 11);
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

    /** A smaller spruce house with a fenced flower garden in front. */
    static TemplateBuilder gardenHouse() {
        TemplateBuilder piece = new TemplateBuilder(7, 6, 10)
                .fill(0, 0, 0, 6, 0, 5, "minecraft:spruce_planks")
                .fill(0, 0, 6, 6, 0, 9, "minecraft:grass_block")
                .fill(3, 0, 6, 3, 0, 9, PATH)
                .fill(0, 1, 0, 6, 5, 9, "minecraft:air")
                .walls(0, 1, 0, 6, 1, 5, "minecraft:cobblestone")
                .walls(0, 2, 0, 6, 3, 5, "minecraft:spruce_planks")
                .fill(0, 4, 0, 6, 4, 5, "minecraft:dark_oak_planks")
                .fill(1, 5, 0, 5, 5, 5, "minecraft:dark_oak_slab[type=bottom]")
                .set(1, 2, 5, "minecraft:glass_pane")
                .set(5, 2, 5, "minecraft:glass_pane")
                .set(0, 2, 2, "minecraft:glass_pane")
                .set(6, 2, 2, "minecraft:glass_pane")
                .set(1, 1, 1, "minecraft:cauldron")
                .set(3, 3, 2, "minecraft:lantern[hanging=true]")
                // The garden.
                .fill(0, 1, 6, 0, 1, 8, "minecraft:oak_fence")
                .fill(6, 1, 6, 6, 1, 8, "minecraft:oak_fence")
                .fill(1, 1, 8, 2, 1, 8, "minecraft:oak_fence")
                .fill(4, 1, 8, 5, 1, 8, "minecraft:oak_fence")
                .set(1, 1, 6, "minecraft:poppy")
                .set(2, 1, 7, "minecraft:dandelion")
                .set(4, 1, 7, "minecraft:cornflower")
                .set(5, 1, 6, "minecraft:composter");
        bed(piece, 5, 1, "minecraft:light_blue_bed");
        piece.entity(3, 1, 3, "minecraft:villager", resident());
        pillars(piece, 6, 5, "minecraft:spruce_log");
        door(piece, 3, 5, "minecraft:spruce_door");
        return front(piece, 3, 9);
    }

    /**
     * The mountain mine. A rocky mound with a propped tunnel, rails and a minecart,
     * and iron, coal and wolfram in the walls of the room at the back. It stays above ground: villages adapt the terrain
     * around their pieces (beard_thin), which would dig a crater over a piece that went underground.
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
        // Wolfram: the ore Smith teaches Cid to smelt, always some here for his quest.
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
