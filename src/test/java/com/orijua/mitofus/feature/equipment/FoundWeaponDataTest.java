package com.orijua.mitofus.feature.equipment;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The shipped odds of the found bows and iron swords: a change of balance is made in the data on purpose. */
class FoundWeaponDataTest {
    private static JsonObject read(String path) throws IOException {
        try (InputStream file = FoundWeaponDataTest.class.getResourceAsStream("/data/mitofus/" + path)) {
            return JsonParser.parseReader(new InputStreamReader(file, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static void assertOdds(double rare, double maker, JsonObject function) {
        assertEquals("mitofus:found_weapon", function.get("function").getAsString());
        assertEquals(rare, function.get("rare_chance").getAsDouble());
        assertEquals("mitofus:ferran", function.get("maker").getAsString());
        assertEquals(maker, function.get("maker_chance").getAsDouble());
    }

    @Test
    void theTentChestHasItsUsualLootAndABowInFifteenPercent() throws IOException {
        JsonArray pools = read("loot_table/chests/adventurer_camp_tent.json").getAsJsonArray("pools");
        assertEquals(2, pools.size());
        assertEquals("minecraft:chests/village/village_weaponsmith",
                pools.get(0).getAsJsonObject().getAsJsonArray("entries").get(0).getAsJsonObject().get("value").getAsString());
        JsonObject bow = pools.get(1).getAsJsonObject();
        assertEquals(0.15, bow.getAsJsonArray("conditions").get(0).getAsJsonObject().get("chance").getAsDouble());
        assertOdds(0.05, 0.15, bow.getAsJsonArray("entries").get(0).getAsJsonObject().getAsJsonArray("functions").get(0).getAsJsonObject());
    }

    @Test
    void theSkeletonBowHasItsOwnOdds() throws IOException {
        assertOdds(0.02, 0.05, read("item_modifier/skeleton_bow.json"));
    }

    @Test
    void theTentAlsoHoldsAnIronSwordInFifteenPercent() throws IOException {
        JsonArray pools = read("loot_table/chests/adventurer_camp_tent_sword.json").getAsJsonArray("pools");
        assertEquals(1, pools.size());
        JsonObject pool = pools.get(0).getAsJsonObject();
        JsonObject sword = pool.getAsJsonArray("entries").get(0).getAsJsonObject();
        assertEquals("minecraft:iron_sword", sword.get("name").getAsString());
        assertEquals(0.15, pool.getAsJsonArray("conditions").get(0).getAsJsonObject().get("chance").getAsDouble());
        assertOdds(0.05, 0.15, sword.getAsJsonArray("functions").get(0).getAsJsonObject());
    }

    @Test
    void theZombieSwordHasItsOwnOdds() throws IOException {
        assertOdds(0.02, 0.05, read("item_modifier/zombie_sword.json"));
    }
}
