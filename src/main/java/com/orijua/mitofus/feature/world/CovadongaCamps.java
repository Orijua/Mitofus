package com.orijua.mitofus.feature.world;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.mob.CampMobs;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The camps in the hills around Covadonga, something to find and fight in the first hours: a bandit camp, a wolf den
 * and an undead graveyard. Own design, vanilla blocks and creatures; new folklore creatures come later with their art.
 * They generate only in Mitofus, in a ring around Covadonga ({@link NearSitePlacement}); their creatures are levelled
 * like any other ({@link CampMobs}).
 */
public final class CovadongaCamps {
    public static final ResourceLocation BANDIT_STRUCTURE = Mitofus.id("bandit_camp");
    public static final ResourceLocation WOLF_STRUCTURE = Mitofus.id("wolf_den");
    public static final ResourceLocation UNDEAD_STRUCTURE = Mitofus.id("undead_camp");
    public static final String BANDIT_CAMP = "camps/bandit_camp";
    public static final String WOLF_DEN = "camps/wolf_den";
    public static final String UNDEAD_CAMP = "camps/undead_camp";
    /** The bandits' name, translated: they are vanilla pillagers and vindicators. */
    static final String BANDIT_NAME = "{\"translate\":\"entity.mitofus.bandit\"}";
    static final String STOLEN_GOODS = "minecraft:chests/pillager_outpost";
    static final String DEN_LOOT = "minecraft:chests/simple_dungeon";

    private CovadongaCamps() {
    }

    /** Every piece by its template path (data/mitofus/structure/&lt;path&gt;.nbt). */
    public static Map<String, TemplateBuilder> pieces() {
        Map<String, TemplateBuilder> pieces = new LinkedHashMap<>();
        pieces.put(BANDIT_CAMP, banditCamp());
        pieces.put(WOLF_DEN, wolfDen());
        pieces.put(UNDEAD_CAMP, undeadCamp());
        return pieces;
    }

    /**
     * Bandits in a clearing: two tents around a campfire with log seats, a lookout platform, a pile of stolen goods,
     * and a broken palisade. Three pillagers (one on the lookout) and a vindicator.
     */
    static TemplateBuilder banditCamp() {
        TemplateBuilder piece = new TemplateBuilder(13, 7, 13);
        for (int z = 0; z <= 12; z++) {
            for (int x = 0; x <= 12; x++) {
                int mix = Math.floorMod(x * 7 + z * 11 + x * z, 6);
                piece.set(x, 0, z, mix == 0 ? "minecraft:podzol" : mix == 1 ? "minecraft:grass_block" : "minecraft:coarse_dirt");
            }
        }
        piece.fill(0, 1, 0, 12, 6, 12, "minecraft:air")
                .set(6, 0, 6, "minecraft:cobblestone")
                .set(6, 1, 6, "minecraft:campfire[lit=true,signal_fire=false]")
                .set(6, 1, 4, "minecraft:spruce_log[axis=x]")
                .set(6, 1, 8, "minecraft:spruce_log[axis=x]")
                .set(4, 1, 6, "minecraft:spruce_log[axis=z]")
                .set(8, 1, 6, "minecraft:spruce_log[axis=z]");
        tent(piece, 1, 1, "minecraft:brown_wool");
        tent(piece, 7, 1, "minecraft:gray_wool");
        // The lookout: a platform on four posts with a railing.
        for (int[] post : new int[][]{{9, 9}, {11, 9}, {9, 11}, {11, 11}}) {
            piece.fill(post[0], 1, post[1], post[0], 3, post[1], "minecraft:spruce_log");
        }
        piece.fill(9, 4, 9, 11, 4, 11, "minecraft:spruce_planks")
                .walls(9, 5, 9, 11, 5, 11, "minecraft:spruce_fence")
                .set(10, 1, 10, "minecraft:barrel[facing=up]");
        // Stolen goods.
        piece.chest(2, 1, 9, "east", STOLEN_GOODS)
                .set(1, 1, 9, "minecraft:barrel[facing=up]")
                .set(1, 1, 10, "minecraft:barrel[facing=up]")
                .set(1, 2, 10, "minecraft:barrel[facing=up]")
                .set(2, 1, 10, "minecraft:hay_block[axis=x]")
                .set(1, 1, 11, "minecraft:hay_block[axis=y]")
                .set(3, 1, 11, "minecraft:fletching_table")
                .set(4, 1, 11, "minecraft:grindstone[face=floor,facing=north]");
        // What is left of a palisade.
        piece.fill(0, 1, 0, 0, 1, 4, "minecraft:spruce_fence")
                .fill(0, 1, 8, 0, 2, 12, "minecraft:spruce_fence")
                .fill(12, 1, 0, 12, 1, 6, "minecraft:spruce_fence")
                .fill(5, 1, 12, 8, 1, 12, "minecraft:spruce_fence")
                .set(0, 2, 2, "minecraft:skeleton_skull[rotation=4]");
        piece.entity(4, 1, 8, "minecraft:pillager", camper(BANDIT_NAME));
        piece.entity(8, 1, 4, "minecraft:pillager", camper(BANDIT_NAME));
        piece.entity(10, 5, 10, "minecraft:pillager", camper(BANDIT_NAME));
        piece.entity(7, 1, 9, "minecraft:vindicator", camper(BANDIT_NAME));
        return piece;
    }

    /**
     * A wolf den: a mossy rock mound with a den inside, bones and a chest of what the pack dragged in, and four wolves
     * that guard it ({@link CampMobs#DEN_WOLF}).
     */
    static TemplateBuilder wolfDen() {
        TemplateBuilder piece = new TemplateBuilder(11, 7, 11)
                .fill(0, 0, 0, 10, 0, 10, "minecraft:grass_block")
                .fill(0, 1, 0, 10, 6, 10, "minecraft:air");
        rock(piece, 1, 1, 0, 9, 3, 7);
        rock(piece, 2, 4, 1, 8, 4, 6);
        rock(piece, 3, 5, 2, 7, 5, 5);
        piece.fill(4, 6, 3, 6, 6, 4, "minecraft:moss_block")
                .fill(2, 5, 1, 2, 5, 1, "minecraft:moss_block")
                .fill(8, 4, 6, 8, 4, 6, "minecraft:moss_block")
                // The den, and its mouth to the south.
                .fill(3, 1, 1, 7, 3, 6, "minecraft:air")
                .fill(4, 1, 7, 6, 2, 7, "minecraft:air")
                .fill(3, 0, 1, 7, 0, 7, "minecraft:coarse_dirt")
                .set(3, 1, 1, "minecraft:bone_block[axis=x]")
                .set(7, 1, 2, "minecraft:bone_block[axis=y]")
                .set(4, 1, 1, "minecraft:skeleton_skull[rotation=8]")
                .chest(6, 1, 1, "south", DEN_LOOT)
                .set(5, 3, 3, "minecraft:cobweb")
                // Outside: bones, boulders and ferns.
                .set(2, 1, 9, "minecraft:bone_block[axis=z]")
                .set(8, 1, 8, "minecraft:mossy_cobblestone")
                .set(9, 1, 9, "minecraft:mossy_cobblestone")
                .set(9, 2, 9, "minecraft:mossy_cobblestone_slab[type=bottom]")
                .set(1, 1, 8, "minecraft:fern")
                .set(7, 1, 10, "minecraft:large_fern[half=lower]")
                .set(7, 2, 10, "minecraft:large_fern[half=upper]")
                .set(3, 1, 10, "minecraft:sweet_berry_bush[age=1]");
        CompoundTag wolf = camper(null);
        ((ListTag) wolf.get("Tags")).add(StringTag.valueOf(CampMobs.DEN_WOLF));
        piece.entity(5, 1, 4, "minecraft:wolf", wolf);
        piece.entity(4, 1, 2, "minecraft:wolf", wolf);
        piece.entity(5, 1, 8, "minecraft:wolf", wolf);
        piece.entity(7, 1, 9, "minecraft:wolf", wolf);
        return piece;
    }

    /**
     * A ruined graveyard: broken walls, rows of graves, a dead tree, and a closed crypt whose darkness feeds a zombie
     * spawner over a chest. Two zombies and a skeleton walk outside, helmeted so the sun doesn't burn them.
     */
    static TemplateBuilder undeadCamp() {
        TemplateBuilder piece = new TemplateBuilder(13, 7, 13);
        for (int z = 0; z <= 12; z++) {
            for (int x = 0; x <= 12; x++) {
                int mix = Math.floorMod(x * 5 + z * 9 + x * z, 7);
                piece.set(x, 0, z, mix < 2 ? "minecraft:podzol" : mix == 2 ? "minecraft:rooted_dirt" : "minecraft:coarse_dirt");
            }
        }
        piece.fill(0, 1, 0, 12, 6, 12, "minecraft:air");
        // Broken walls around it.
        for (int i = 0; i <= 12; i++) {
            int mix = Math.floorMod(i * 7, 5);
            if (mix != 0) {
                String wall = mix == 1 ? "minecraft:mossy_cobblestone_wall" : "minecraft:cobblestone_wall";
                piece.set(i, 1, 12, wall).set(0, 1, i, wall).set(12, 1, i, wall);
                if (mix == 3) {
                    piece.set(i, 2, 12, wall);
                }
            }
        }
        piece.set(6, 1, 12, "minecraft:air").set(5, 1, 12, "minecraft:mossy_cobblestone").set(7, 1, 12, "minecraft:mossy_cobblestone");
        // Graves: a headstone and a mound each.
        for (int[] grave : new int[][]{{2, 8}, {4, 8}, {8, 8}, {10, 8}, {2, 10}, {4, 10}, {9, 10}}) {
            piece.set(grave[0], 1, grave[1], Math.floorMod(grave[0] + grave[1], 3) == 0 ? "minecraft:cracked_stone_bricks" : "minecraft:mossy_stone_brick_wall")
                    .set(grave[0], 0, grave[1] + 1, "minecraft:coarse_dirt")
                    .set(grave[0], 1, grave[1] + 1, "minecraft:dead_bush");
        }
        // The dead tree.
        piece.fill(11, 1, 2, 11, 4, 2, "minecraft:dark_oak_log")
                .set(10, 4, 2, "minecraft:dark_oak_fence")
                .set(11, 5, 2, "minecraft:dark_oak_fence")
                .set(11, 4, 3, "minecraft:dark_oak_fence");
        // The crypt: x 3..9, z 1..6, closed, dark inside.
        crypt(piece);
        piece.entity(3, 1, 9, "minecraft:zombie", helmeted("minecraft:leather_helmet"));
        piece.entity(9, 1, 9, "minecraft:zombie", helmeted("minecraft:leather_helmet"));
        piece.entity(6, 1, 10, "minecraft:skeleton", helmeted("minecraft:chainmail_helmet"));
        return piece;
    }

    private static void crypt(TemplateBuilder piece) {
        for (int y = 1; y <= 3; y++) {
            for (int z = 1; z <= 6; z++) {
                for (int x = 3; x <= 9; x++) {
                    if (x == 3 || x == 9 || z == 1 || z == 6) {
                        int mix = Math.floorMod(x * 13 + y * 5 + z * 3, 5);
                        piece.set(x, y, z, mix == 0 ? "minecraft:mossy_stone_bricks" : mix == 1 ? "minecraft:cracked_stone_bricks" : "minecraft:stone_bricks");
                    }
                }
            }
        }
        piece.fill(4, 0, 2, 8, 0, 5, "minecraft:stone_bricks")
                .fill(3, 4, 1, 9, 4, 6, "minecraft:stone_bricks");
        for (int z = 1; z <= 6; z++) {
            piece.set(3, 5, z, "minecraft:stone_brick_stairs[facing=east]")
                    .set(9, 5, z, "minecraft:stone_brick_stairs[facing=west]")
                    .fill(4, 5, z, 8, 5, z, "minecraft:stone_bricks")
                    .set(4, 6, z, "minecraft:stone_brick_stairs[facing=east]")
                    .set(8, 6, z, "minecraft:stone_brick_stairs[facing=west]")
                    .fill(5, 6, z, 7, 6, z, "minecraft:stone_brick_slab[type=bottom]");
        }
        piece.set(6, 5, 6, "minecraft:chiseled_stone_bricks")
                .set(6, 1, 6, "minecraft:spruce_door[facing=south,half=lower,hinge=left,open=false]")
                .set(6, 2, 6, "minecraft:spruce_door[facing=south,half=upper,hinge=left,open=false]")
                .set(5, 1, 7, "minecraft:skeleton_skull[rotation=0]")
                .set(7, 3, 7, "minecraft:cobweb")
                .spawner(6, 1, 3, "minecraft:zombie")
                .chest(4, 1, 2, "south", DEN_LOOT)
                .set(8, 1, 2, "minecraft:candle[candles=3,lit=false,waterlogged=false]")
                .set(4, 3, 5, "minecraft:cobweb");
    }

    /** A camp creature: it stays (never despawns) and is levelled when it first joins the world ({@link CampMobs}). */
    private static CompoundTag camper(String customName) {
        CompoundTag mob = new CompoundTag();
        mob.putBoolean("PersistenceRequired", true);
        ListTag tags = new ListTag();
        tags.add(StringTag.valueOf(CampMobs.CAMP));
        mob.put("Tags", tags);
        if (customName != null) {
            mob.putString("CustomName", customName);
        }
        return mob;
    }

    /** A camp undead wearing {@code helmet}, which it keeps from burning by day. */
    private static CompoundTag helmeted(String helmet) {
        CompoundTag mob = camper(null);
        ListTag armor = new ListTag();
        for (String item : List.of("", "", "", helmet)) {
            CompoundTag stack = new CompoundTag();
            if (!item.isEmpty()) {
                stack.putString("id", item);
                stack.putInt("count", 1);
            }
            armor.add(stack);
        }
        mob.put("ArmorItems", armor);
        return mob;
    }

    /** A 5x4 A-frame tent of {@code wool} open to the south, with a bedroll and a barrel inside. */
    private static void tent(TemplateBuilder piece, int x, int z, String wool) {
        piece.fill(x, 1, z, x, 1, z + 3, wool)
                .fill(x + 4, 1, z, x + 4, 1, z + 3, wool)
                .fill(x + 1, 2, z, x + 1, 2, z + 3, wool)
                .fill(x + 3, 2, z, x + 3, 2, z + 3, wool)
                .fill(x + 2, 3, z, x + 2, 3, z + 3, wool)
                .fill(x + 1, 1, z, x + 3, 1, z, wool)
                .set(x + 2, 2, z, wool)
                .set(x + 2, 1, z + 4, "minecraft:spruce_fence")
                .set(x + 1, 1, z + 1, "minecraft:brown_carpet")
                .set(x + 1, 1, z + 2, "minecraft:brown_carpet")
                .set(x + 3, 1, z + 1, "minecraft:barrel[facing=up]");
    }

    /** Mossy mixed stone, always the same for the same position. */
    private static void rock(TemplateBuilder piece, int x1, int y1, int z1, int x2, int y2, int z2) {
        for (int y = y1; y <= y2; y++) {
            for (int z = z1; z <= z2; z++) {
                for (int x = x1; x <= x2; x++) {
                    int mix = Math.floorMod(x * 31 + y * 17 + z * 7, 6);
                    piece.set(x, y, z, mix == 0 ? "minecraft:mossy_cobblestone" : mix == 1 ? "minecraft:andesite"
                            : mix == 2 ? "minecraft:cobblestone" : "minecraft:stone");
                }
            }
        }
    }
}
