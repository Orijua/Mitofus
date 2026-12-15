package com.orijua.mitofus.feature.world;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The ground the adventurers' camp leaves free around the Altamira Cave (#441): the rule and the shipped areas. */
class KeepClearTest {
    private static final KeepClear.Area MOUND = new KeepClear.Area(0, 0, 14, 14);
    private static final KeepClear.Area WAY_IN = new KeepClear.Area(3, 15, 11, 30);
    private static final KeepClear.Area DESCENT = new KeepClear.Area(5, -23, 9, -1);
    private static final KeepClear CAVE = new KeepClear(WorldSites.ALTAMIRA, List.of(MOUND, WAY_IN, DESCENT));
    private static final ChunkPos SITE = new ChunkPos(10, -20);
    private static final Map<String, ChunkPos> SITES = Map.of(WorldSites.ALTAMIRA, SITE, WorldSites.COVADONGA, new ChunkPos(0, 0));

    private static JsonObject shippedPlacement() throws IOException {
        try (InputStream in = KeepClearTest.class.getResourceAsStream("/data/mitofus/worldgen/structure_set/adventurer_camp.json")) {
            assertTrue(in != null, "adventurer_camp.json is missing");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("placement");
        }
    }

    @Test
    void theShippedCampKeepsOffTheCaveWithItsOldSpread() throws IOException {
        JsonObject placement = shippedPlacement();
        assertEquals("mitofus:clear_of_sites", placement.get("type").getAsString());
        assertEquals(36, placement.get("spacing").getAsInt(), "the spread is unchanged");
        assertEquals(12, placement.get("separation").getAsInt());
        assertEquals(1739024561, placement.get("salt").getAsInt());
        assertEquals(12, placement.get("footprint").getAsInt(), "the 17x17 camp in any turn, plus a block");
        List<KeepClear> rules = KeepClear.CODEC.listOf().parse(JsonOps.INSTANCE, placement.get("keep_clear")).getOrThrow();
        assertEquals(List.of(CAVE), rules, "only Altamira, with its mound, the way in and the descent");
    }

    /** The shipped areas follow the cave's own pieces: the mound, the ground before its south mouth, the descent behind it. */
    @Test
    void theAreasFollowTheCavesPieces() {
        TemplateBuilder entrance = Altamira.entrance();
        assertEquals("minecraft:air", entrance.blockAt(7, 3, 14), "the mouth opens on the south face");
        assertEquals(new KeepClear.Area(0, 0, 14, 14), MOUND, "the 15x15 mound");
        assertEquals(MOUND.maxZ() + 1, WAY_IN.minZ(), "the way in starts at the mouth");
        assertTrue(WAY_IN.minX() <= 5 && WAY_IN.maxX() >= 9, "and is wider than the 5-block mouth");
        int descentLength = Altamira.DROP + 7;
        assertEquals(new KeepClear.Area(5, -descentLength, 9, -1), DESCENT, "the 5-wide descent joins the back of the mound");
    }

    @Test
    void areasTurnAsPiecesDo() {
        assertEquals(new KeepClear.Area(-14, 0, 0, 14), MOUND.turned(Rotation.CLOCKWISE_90, 0, 0));
        assertEquals(new KeepClear.Area(-14, -14, 0, 0), MOUND.turned(Rotation.CLOCKWISE_180, 0, 0));
        assertEquals(new KeepClear.Area(0, -14, 14, 0), MOUND.turned(Rotation.COUNTERCLOCKWISE_90, 0, 0));
        assertEquals(new KeepClear.Area(-11, -30, -3, -15), WAY_IN.turned(Rotation.CLOCKWISE_180, 0, 0));
        assertEquals(12, CAVE.worldAreas(SITE).size(), "three areas in four turns");
        assertTrue(CAVE.worldAreas(SITE).contains(MOUND.turned(Rotation.NONE, 160, -320)), "anchored at the site's chunk corner");
    }

    @Test
    void aCampOverTheMoundIsSkipped() {
        assertFalse(KeepClear.clear(SITE, 12, List.of(CAVE), SITES));
    }

    /** Only the corner of its footprint touches the way in: still skipped, no partial camp. */
    @Test
    void aPartialOverlapIsSkipped() {
        // Two chunks south of the site the camp's footprint reaches z 20..44 past the corner; the way in (turned none) is z 15..30.
        ChunkPos south = new ChunkPos(SITE.x, SITE.z + 2);
        KeepClear.Area taken = KeepClear.footprint(south, 12);
        assertTrue(taken.minZ() - SITE.getMinBlockZ() > MOUND.maxZ(), "the mound itself is not touched");
        assertFalse(KeepClear.clear(south, 12, List.of(CAVE), SITES));
    }

    @Test
    void aCampFarEnoughAwayStays() {
        assertTrue(KeepClear.clear(new ChunkPos(SITE.x, SITE.z + 3), 12, List.of(CAVE), SITES), "three chunks south is clear");
        assertTrue(KeepClear.clear(new ChunkPos(SITE.x + 3, SITE.z + 3), 12, List.of(CAVE), SITES));
        assertTrue(KeepClear.clear(SITE, 12, List.of(CAVE), Map.of()), "a world without the cave keeps nothing clear");
        assertTrue(KeepClear.clear(SITE, 12, List.of(CAVE), Map.of(WorldSites.COVADONGA, SITE)), "Covadonga keeps nothing clear");
    }

    @Test
    void theSameWorldAlwaysGivesTheSameAnswer() {
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                ChunkPos chunk = new ChunkPos(SITE.x + x, SITE.z + z);
                assertEquals(KeepClear.clear(chunk, 12, List.of(CAVE), SITES), KeepClear.clear(chunk, 12, List.of(CAVE), SITES));
            }
        }
    }

    @Test
    void badAreasAreRefused() {
        var bad = JsonParser.parseString("{\"site\": \"altamira\", \"areas\": [[0, 0, 14]]}");
        assertTrue(KeepClear.CODEC.parse(JsonOps.INSTANCE, bad).error().isPresent(), "three numbers");
        var upsideDown = JsonParser.parseString("{\"site\": \"altamira\", \"areas\": [[5, 0, 1, 4]]}");
        assertTrue(KeepClear.CODEC.parse(JsonOps.INSTANCE, upsideDown).error().isPresent(), "min above max");
    }
}
