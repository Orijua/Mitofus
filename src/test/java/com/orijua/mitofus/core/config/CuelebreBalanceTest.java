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

/** The Cuélebre's file, {@code cuelebre/default.json}: the designed numbers, and bad ones are refused. */
class CuelebreBalanceTest {
    private static final CuelebreBalance D = CuelebreBalance.DEFAULT;

    private static JsonObject shipped() throws IOException {
        try (InputStream in = CuelebreBalanceTest.class.getResourceAsStream("/data/mitofus/mitofus/cuelebre/default.json")) {
            assertTrue(in != null, "cuelebre/default.json is missing");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static void assertRefused(String what, Consumer<JsonObject> spoil) throws IOException {
        JsonObject json = shipped();
        spoil.accept(json);
        assertTrue(CuelebreBalance.CODEC.parse(JsonOps.INSTANCE, json).error().isPresent(), what + " must be refused");
    }

    @Test
    void theDesignedNumbers() {
        assertAll(
                () -> assertEquals("mitofus:lightning", D.element().toString()),
                () -> assertEquals(200.0, D.health()),
                () -> assertEquals(10.0, D.armor()),
                () -> assertEquals(0.4, D.damageTaken()),
                () -> assertEquals(1.3, D.openDamageTaken()),
                () -> assertEquals(20, D.theft().warningTicks()),
                () -> assertEquals(10, D.theft().pieceSeconds()),
                () -> assertEquals(5, D.lunge().stuckSeconds()),
                () -> assertEquals(25, D.yawn().afterSeconds()),
                () -> assertEquals(3, D.yawn().seconds()),
                () -> assertEquals(18, D.bite().warningTicks()),
                () -> assertEquals(7.0, D.bite().damage()),
                () -> assertEquals(20, D.sweep().warningTicks()),
                () -> assertEquals(5.0, D.sweep().damage()));
    }

    @Test
    void badNumbersAreRefused() throws IOException {
        assertRefused("no health", json -> json.addProperty("health", 0));
        assertRefused("scales that make a blow stronger", json -> json.addProperty("damage_taken", 1.1));
        assertRefused("an open throat that protects", json -> json.addProperty("open_damage_taken", 0.9));
        assertRefused("gaps its neck cannot reach", json -> json.addProperty("neck_reach", 8.0));
        assertRefused("a lunge with no warning", json -> json.getAsJsonObject("theft").addProperty("warning_ticks", 0));
        assertRefused("half a second of piece", json -> json.getAsJsonObject("theft").addProperty("piece_seconds", 0.5));
        assertRefused("a head that does not move", json -> json.getAsJsonObject("lunge").addProperty("speed", 0));
        assertRefused("a gap nobody fits in", json -> json.getAsJsonObject("gaps").addProperty("width", 0.5));
        assertRefused("a yawn that never comes", json -> json.getAsJsonObject("yawn").addProperty("after_seconds", 601));
        assertRefused("a bite without warning", json -> json.getAsJsonObject("bite").addProperty("warning_ticks", 0));
        assertRefused("a sweep that heals", json -> json.getAsJsonObject("sweep").addProperty("damage", -1));
        assertRefused("a missing group", json -> json.remove("gaps"));
    }
}
