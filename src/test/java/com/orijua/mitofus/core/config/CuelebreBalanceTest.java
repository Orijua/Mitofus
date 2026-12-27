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
                () -> assertEquals(3, D.lunge().shieldDownSeconds()),
                () -> assertEquals(8, D.lunge().shots().everySeconds()),
                () -> assertEquals(25, D.yawn().afterSeconds()),
                () -> assertEquals(3, D.yawn().seconds()),
                () -> assertEquals(18, D.bite().warningTicks()),
                () -> assertEquals(7.0, D.bite().damage()),
                () -> assertEquals(20, D.sweep().warningTicks()),
                () -> assertEquals(5.0, D.sweep().damage()),
                () -> assertEquals(0.66, D.phases().twoHealth()),
                () -> assertEquals(0.33, D.phases().threeHealth()),
                () -> assertEquals(26, D.phases().hiss().warningTicks()),
                () -> assertEquals(2.0, D.phases().hiss().damagePerSecond()),
                () -> assertEquals(3, D.phases().hiss().seconds()),
                () -> assertEquals(20, D.phases().rubbleSeconds()),
                () -> assertEquals(24, D.phases().wingBeat().warningTicks()),
                () -> assertEquals(6.0, D.phases().wingBeat().damage()),
                () -> assertTrue(D.phases().lungeSpeed() > D.lunge().speed(), "a faster lunge"),
                () -> assertEquals(10.0, D.rising().radius()),
                () -> assertEquals(24, D.rising().level(1)),
                () -> assertEquals(32, D.rising().level(30)),
                () -> assertEquals(24_000, D.rising().restSeconds() * 20),
                () -> assertEquals(80, D.defeat().endingTicks()),
                () -> assertEquals(6.0, D.defeat().stoneHeal()),
                () -> assertEquals(120, D.defeat().stoneRestSeconds()));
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
        assertRefused("a shield down for ever", json -> json.getAsJsonObject("lunge").addProperty("shield_down_seconds", 61));
        assertRefused("an answer to every shot", json -> json.getAsJsonObject("lunge").getAsJsonObject("shots").addProperty("every_seconds", 0));
        assertRefused("a gap nobody fits in", json -> json.getAsJsonObject("gaps").addProperty("width", 0.5));
        assertRefused("a yawn that never comes", json -> json.getAsJsonObject("yawn").addProperty("after_seconds", 601));
        assertRefused("a bite without warning", json -> json.getAsJsonObject("bite").addProperty("warning_ticks", 0));
        assertRefused("a sweep that heals", json -> json.getAsJsonObject("sweep").addProperty("damage", -1));
        assertRefused("a last phase before the second", json -> json.getAsJsonObject("phases").addProperty("three_health", 0.7));
        assertRefused("a hiss without warning", json -> json.getAsJsonObject("phases").getAsJsonObject("hiss").addProperty("warning_ticks", 0));
        assertRefused("a gap closed for ever", json -> json.getAsJsonObject("phases").addProperty("rubble_seconds", 601));
        assertRefused("an ending nobody sees", json -> json.getAsJsonObject("defeat").addProperty("ending_ticks", 0));
        assertRefused("a stone that hurts", json -> json.getAsJsonObject("defeat").addProperty("stone_heal", -1));
        assertRefused("a missing group", json -> json.remove("gaps"));
    }
}
