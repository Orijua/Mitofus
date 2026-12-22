package com.orijua.mitofus.core.config;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The wristband's numbers load from {@code accessory/explorer_wristband.json}, which says what DEFAULT says; out-of-range values are refused. */
class ExplorerWristbandBalanceTest {
    private static JsonObject shipped() throws IOException {
        try (InputStream in = ExplorerWristbandBalanceTest.class.getResourceAsStream("/data/mitofus/mitofus/accessory/explorer_wristband.json")) {
            assertTrue(in != null, "accessory/explorer_wristband.json is missing");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static DataResult<ExplorerWristbandBalance> parse(JsonObject json) {
        return ExplorerWristbandBalance.CODEC.parse(JsonOps.INSTANCE, json);
    }

    private static void assertRefused(String what, Consumer<JsonObject> spoil) throws IOException {
        JsonObject json = shipped();
        spoil.accept(json);
        assertTrue(parse(json).error().isPresent(), what + " must be refused");
    }

    @Test
    void theShippedFileIsTheApprovedTrial() throws IOException {
        ExplorerWristbandBalance balance = parse(shipped()).getOrThrow();
        assertEquals(ExplorerWristbandBalance.DEFAULT, balance);
        assertEquals(1, balance.speedAmplifier()); // Speed II
        assertEquals(60, balance.speedTicks());
        assertEquals(200, balance.cooldownTicks());
        assertEquals(6.0, balance.hostileRadius());
        assertEquals(2, balance.minHostiles());
        assertEquals(balance, parse(ExplorerWristbandBalance.CODEC.encodeStart(JsonOps.INSTANCE, balance).getOrThrow().getAsJsonObject()).getOrThrow());
    }

    @Test
    void outOfRangeValuesAreRefused() throws IOException {
        assertRefused("speed level 0", json -> json.addProperty("speed_level", 0));
        assertRefused("speed level 6", json -> json.addProperty("speed_level", 6));
        assertRefused("speed 0 s", json -> json.addProperty("speed_seconds", 0));
        assertRefused("speed 61 s", json -> json.addProperty("speed_seconds", 61));
        assertRefused("fractional speed seconds", json -> json.addProperty("speed_seconds", 2.5));
        assertRefused("negative cooldown", json -> json.addProperty("cooldown_seconds", -1));
        assertRefused("cooldown 601 s", json -> json.addProperty("cooldown_seconds", 601));
        assertRefused("hostile radius 0.5", json -> json.addProperty("hostile_radius", 0.5));
        assertRefused("hostile radius 33", json -> json.addProperty("hostile_radius", 33));
        assertRefused("0 hostiles", json -> json.addProperty("min_hostiles", 0));
        assertRefused("21 hostiles", json -> json.addProperty("min_hostiles", 21));
        assertRefused("missing field", json -> json.remove("hostile_radius"));
    }
}
