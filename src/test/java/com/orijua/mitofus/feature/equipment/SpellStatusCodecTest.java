package com.orijua.mitofus.feature.equipment;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The {@code spell_status} rule of a signature (the Almond Staff): the shipped values and the codec's ranges. */
class SpellStatusCodecTest {
    private static final Path STAFF = Path.of("src/main/resources/data/mitofus/mitofus/signature/almond_staff.json");

    private static JsonObject json(String text) {
        return JsonParser.parseString(text).getAsJsonObject();
    }

    private static boolean parses(String text) {
        return SignatureDefinition.SpellStatus.CODEC.parse(JsonOps.INSTANCE, json(text)).result().isPresent();
    }

    @Test
    void theShippedStaffSlowsEarthHitsForTwoSecondsAtASureChance() throws IOException {
        JsonObject rule;
        try (Reader reader = Files.newBufferedReader(STAFF, StandardCharsets.UTF_8)) {
            rule = JsonParser.parseReader(reader).getAsJsonObject().getAsJsonObject("spell_status");
        }
        SignatureDefinition.SpellStatus spell = SignatureDefinition.SpellStatus.CODEC.parse(JsonOps.INSTANCE, rule).getOrThrow();
        assertEquals("mitofus:earth", spell.element().toString());
        assertEquals("mitofus:slow", spell.status().toString());
        assertEquals(1.0, spell.chance());
        assertEquals(40, spell.durationTicks());
        assertEquals("mitofus:almond_staff/bloom", spell.castCue().orElseThrow().toString());
        assertEquals("mitofus:almond_staff/roots", spell.hitCue().orElseThrow().toString());
    }

    @Test
    void chanceDefaultsToSureAndCuesAreOptional() {
        SignatureDefinition.SpellStatus spell = SignatureDefinition.SpellStatus.CODEC.parse(JsonOps.INSTANCE,
                json("{\"element\": \"mitofus:earth\", \"status\": \"mitofus:slow\", \"duration_ticks\": 40}")).getOrThrow();
        assertEquals(1.0, spell.chance());
        assertTrue(spell.castCue().isEmpty() && spell.hitCue().isEmpty());
    }

    @Test
    void outOfRangeValuesAreRejected() {
        assertTrue(parses("{\"element\": \"mitofus:earth\", \"status\": \"mitofus:slow\", \"chance\": 0.5, \"duration_ticks\": 40}"));
        assertTrue(!parses("{\"element\": \"mitofus:earth\", \"status\": \"mitofus:slow\", \"chance\": 1.5, \"duration_ticks\": 40}"));
        assertTrue(!parses("{\"element\": \"mitofus:earth\", \"status\": \"mitofus:slow\", \"duration_ticks\": 0}"));
        assertTrue(!parses("{\"element\": \"mitofus:earth\", \"status\": \"mitofus:slow\", \"duration_ticks\": 601}"));
        assertTrue(!parses("{\"status\": \"mitofus:slow\", \"duration_ticks\": 40}"), "the element is required");
    }
}
