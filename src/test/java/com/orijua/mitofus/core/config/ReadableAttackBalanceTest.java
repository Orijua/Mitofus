package com.orijua.mitofus.core.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The readable attacks' file, {@code readable_attack/default.json}: it says what DEFAULT says and refuses bad numbers (#575). */
class ReadableAttackBalanceTest {
    private static final ReadableAttackBalance D = ReadableAttackBalance.DEFAULT;
    private static final ResourceLocation OVERWORLD = ResourceLocation.withDefaultNamespace("overworld");
    private static final ResourceLocation MITOFUS = ResourceLocation.fromNamespaceAndPath("mitofus", "mitofus");

    private static JsonObject shipped() throws IOException {
        try (InputStream in = ReadableAttackBalanceTest.class.getResourceAsStream("/data/mitofus/mitofus/readable_attack/default.json")) {
            assertTrue(in != null, "readable_attack/default.json is missing");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static void assertRefused(String what, Consumer<JsonObject> spoil) throws IOException {
        JsonObject json = shipped();
        spoil.accept(json);
        assertTrue(ReadableAttackBalance.CODEC.parse(JsonOps.INSTANCE, json).error().isPresent(), what + " must be refused");
    }

    @Test
    void shippedFileSaysWhatTheDefaultsSay() throws IOException {
        assertEquals(D, ReadableAttackBalance.CODEC.parse(JsonOps.INSTANCE, shipped()).getOrThrow());
        assertEquals(D, ReadableAttackBalance.CODEC.parse(JsonOps.INSTANCE,
                ReadableAttackBalance.CODEC.encodeStart(JsonOps.INSTANCE, D).getOrThrow()).getOrThrow());
    }

    @Test
    void theTrialSheet() {
        assertAll(
                () -> assertEquals(20, D.zombie().windupTicks(), "zombie: 1.0 s of warning"),
                () -> assertEquals(16, D.zombie().recoveryTicks()),
                () -> assertEquals(16, D.wolf().windupTicks(), "wolf: 0.8 s of warning"),
                () -> assertEquals(12, D.wolf().recoveryTicks()),
                () -> assertEquals(List.of("minecraft:zombie", "minecraft:husk", "minecraft:zombie_villager"),
                        D.zombie().entities().stream().map(ResourceLocation::toString).toList()),
                () -> assertEquals(List.of("minecraft:wolf"), D.wolf().entities().stream().map(ResourceLocation::toString).toList()),
                () -> assertEquals(List.of("minecraft:skeleton", "minecraft:stray"),
                        D.archer().entities().stream().map(ResourceLocation::toString).toList()));
    }

    @Test
    void everyWorldUnlessTheListNamesSome() throws IOException {
        assertTrue(D.appliesIn(OVERWORLD) && D.appliesIn(MITOFUS), "no list: every world");
        JsonObject json = shipped();
        JsonArray only = new JsonArray();
        only.add("mitofus:mitofus");
        json.add("dimensions", only);
        ReadableAttackBalance narrowed = ReadableAttackBalance.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertTrue(narrowed.appliesIn(MITOFUS));
        assertFalse(narrowed.appliesIn(OVERWORLD));
        json.remove("dimensions");
        assertTrue(ReadableAttackBalance.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow().appliesIn(OVERWORLD), "the list is optional");
    }

    @Test
    void refusesBadNumbers() throws IOException {
        assertRefused("a 3-tick warning", json -> json.getAsJsonObject("zombie").addProperty("windup_ticks", 3));
        assertRefused("a 61-tick warning", json -> json.getAsJsonObject("wolf").addProperty("windup_ticks", 61));
        assertRefused("a fractional warning", json -> json.getAsJsonObject("zombie").addProperty("windup_ticks", 20.5));
        assertRefused("a negative recovery", json -> json.getAsJsonObject("wolf").addProperty("recovery_ticks", -1));
        assertRefused("a recovery beyond the limit", json -> json.getAsJsonObject("zombie").addProperty("recovery_ticks", 61));
        assertRefused("a silent sound", json -> json.getAsJsonObject("archer").addProperty("volume", 0));
        assertRefused("a pitch out of range", json -> json.getAsJsonObject("wolf").addProperty("pitch", 3));
        assertRefused("no wolf", json -> json.remove("wolf"));
        assertRefused("no sound", json -> json.getAsJsonObject("archer").remove("sound"));
    }
}
