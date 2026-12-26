package com.orijua.mitofus.feature.mob;

import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import com.orijua.mitofus.core.config.RegionMobBalance;
import org.junit.jupiter.api.Test;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The Lobishome's moon (#403) and the lavandeira's numbers. */
class RegionMobBalanceTest {
    @Test
    void theMoonBonusNeedsNightAndABrightMoon() {
        RegionMobBalance balance = RegionMobBalance.DEFAULT;
        assertTrue(balance.moonBonusActive(true, 1.0f), "full moon at night");
        assertTrue(balance.moonBonusActive(true, 0.5f), "half moon counts");
        assertFalse(balance.moonBonusActive(true, 0.25f), "a thin moon does not");
        assertFalse(balance.moonBonusActive(false, 1.0f), "never by day");
        assertFalse(new RegionMobBalance(2, 0.0, 0.5, RegionMobBalance.Lavandeira.DEFAULT).moonBonusActive(true, 1.0f), "no bonus set: none");
    }

    @Test
    void badNumbersAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> new RegionMobBalance(-1, 0.2, 0.5, RegionMobBalance.Lavandeira.DEFAULT));
        assertThrows(IllegalArgumentException.class, () -> new RegionMobBalance(2, 0.2, 1.5, RegionMobBalance.Lavandeira.DEFAULT));
    }

    /** One bad number of the lavandeira refuses the whole file, wherever it is. */
    @Test
    void badNumbersOfTheLavandeiraAreRefused() {
        assertTrue(decode("health", new JsonPrimitive(18)).isSuccess(), "the shipped numbers are good");
        Map.of("health", 0, "damage", -1, "appear_radius", 500, "lean_seconds", 0, "read_seconds", 2, "step_blocks", 0, "hold_distance", 1,
                "blessing_seconds", 0, "blessing_level", 0, "alone_seconds", 0).forEach((field, bad) ->
                assertTrue(decode(field, new JsonPrimitive(bad)).isError(), field + " " + bad));
        assertTrue(decode("blessing_level", new JsonPrimitive(1.5)).isError(), "a level is a whole number");
        assertTrue(decode("whip", new JsonPrimitive(1)).isError(), "the whip is an object");
        assertThrows(IllegalArgumentException.class, () -> new RegionMobBalance.Whip(0.0, 3.5, 35, 2, 1), "a crack without a warning");
        assertThrows(IllegalArgumentException.class, () -> new RegionMobBalance.Whip(1.0, 3.5, 180, 2, 1), "a crack behind her");
        assertThrows(IllegalArgumentException.class, () -> new RegionMobBalance.Whip(1.0, 3.5, 35, 31, 1));
    }

    private static DataResult<RegionMobBalance> decode(String field, JsonPrimitive value) {
        JsonObject json = RegionMobBalance.CODEC.encodeStart(JsonOps.INSTANCE, RegionMobBalance.DEFAULT).getOrThrow().getAsJsonObject();
        json.getAsJsonObject("lavandeira").add(field, value);
        return RegionMobBalance.CODEC.parse(JsonOps.INSTANCE, json);
    }
}
