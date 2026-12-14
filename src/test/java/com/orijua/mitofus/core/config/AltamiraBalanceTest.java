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

/** The Keeper of Altamira's file, {@code altamira/default.json}: it says what DEFAULT says and refuses bad numbers (#441). */
class AltamiraBalanceTest {
    private static final AltamiraBalance D = AltamiraBalance.DEFAULT;

    private static JsonObject shipped() throws IOException {
        try (InputStream in = AltamiraBalanceTest.class.getResourceAsStream("/data/mitofus/mitofus/altamira/default.json")) {
            assertTrue(in != null, "altamira/default.json is missing");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static void assertRefused(String what, Consumer<JsonObject> spoil) throws IOException {
        JsonObject json = shipped();
        spoil.accept(json);
        assertTrue(AltamiraBalance.CODEC.parse(JsonOps.INSTANCE, json).error().isPresent(), what + " must be refused");
    }

    @Test
    void shippedFileSaysWhatTheDefaultsSay() throws IOException {
        assertEquals(D, AltamiraBalance.CODEC.parse(JsonOps.INSTANCE, shipped()).getOrThrow());
        assertEquals(D, AltamiraBalance.CODEC.parse(JsonOps.INSTANCE, AltamiraBalance.CODEC.encodeStart(JsonOps.INSTANCE, D).getOrThrow()).getOrThrow());
    }

    @Test
    void theApprovedNumbers() {
        assertAll(
                () -> assertEquals(24, D.burstWindupTicks(), "1.2 s of warning"),
                () -> assertEquals(160, D.burstIntervalTicks(), "a burst every 8 s, warning included"),
                () -> assertEquals(6.0, D.burstRadius()),
                () -> assertEquals(2.0, D.burstDamage()),
                () -> assertEquals(3, D.burstSlowSeconds()),
                () -> assertEquals("mitofus:water", D.keeperElement().toString()),
                () -> assertEquals("minecraft:block.powder_snow.place", D.burstWindupSound().toString()));
    }

    @Test
    void refusesAWarningOutOfBoundsOrAsLongAsTheInterval() throws IOException {
        assertRefused("a 3-tick warning", json -> json.addProperty("burst_windup_ticks", 3));
        assertRefused("a 61-tick warning", json -> json.addProperty("burst_windup_ticks", 61));
        assertRefused("a fractional warning", json -> json.addProperty("burst_windup_ticks", 24.5));
        assertRefused("a warning as long as the interval", json -> {
            json.addProperty("burst_interval_seconds", 2);
            json.addProperty("burst_windup_ticks", 40);
        });
        assertRefused("no element", json -> json.remove("keeper_element"));
        assertRefused("no sound", json -> json.remove("burst_windup_sound"));
    }
}
