package com.orijua.mitofus.core.config;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** La Tarasca's file, {@code tarasca/default.json}: it says what DEFAULT says, refuses bad numbers, and its timing rules. */
class TarascaBalanceTest {
    private static final TarascaBalance D = TarascaBalance.DEFAULT;

    private static JsonObject shipped() throws IOException {
        try (InputStream in = TarascaBalanceTest.class.getResourceAsStream("/data/mitofus/mitofus/tarasca/default.json")) {
            assertTrue(in != null, "tarasca/default.json is missing");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static void assertRefused(String what, Consumer<JsonObject> spoil) throws IOException {
        JsonObject json = shipped();
        spoil.accept(json);
        assertTrue(TarascaBalance.CODEC.parse(JsonOps.INSTANCE, json).error().isPresent(), what + " must be refused");
    }

    @Test
    void shippedFileSaysWhatTheDefaultsSay() throws IOException {
        assertEquals(D, TarascaBalance.CODEC.parse(JsonOps.INSTANCE, shipped()).getOrThrow());
        assertEquals(D, TarascaBalance.CODEC.parse(JsonOps.INSTANCE, TarascaBalance.CODEC.encodeStart(JsonOps.INSTANCE, D).getOrThrow()).getOrThrow());
    }

    @Test
    void theApprovedNumbers() {
        assertAll(
                () -> assertEquals("mitofus:earth", D.element().toString()),
                () -> assertEquals(1.5, D.dazedDamageTaken()),
                () -> assertEquals(3, D.charge().dazeSeconds()),
                () -> assertEquals(12.0, D.charge().damage()),
                () -> assertEquals(25, D.rising().minLevel()),
                () -> assertEquals(27, D.rising().level(25)),
                () -> assertEquals(25, D.rising().level(1)));
    }

    @Test
    void chargesComeFasterEachPhaseAndPhasesChangeAtTheirThresholds() {
        assertEquals(200, D.charge().intervalTicks(1));
        assertEquals(160, D.charge().intervalTicks(2));
        assertEquals(120, D.charge().intervalTicks(3));
        assertEquals(27, D.charge().maxTicks(), "16 blocks at 0.6 a tick");
        assertEquals(1, D.phaseAt(0.661));
        assertEquals(2, D.phaseAt((220.0f * 0.66f) / 220.0f), "exactly 66 % as float health");
        assertEquals(3, D.phaseAt(0.33));
    }

    @Test
    void badNumbersAreRefused() throws IOException {
        assertRefused("two charge intervals", json -> json.getAsJsonObject("charge").getAsJsonArray("every_seconds").remove(0));
        assertRefused("a dazed multiplier below 1", json -> json.addProperty("dazed_damage_taken", 0.5));
        assertRefused("phase three above phase two", json -> json.addProperty("phase_three_health", 0.8));
        assertRefused("a negative rubble damage", json -> json.getAsJsonObject("rubble").addProperty("damage", -1));
    }
}
