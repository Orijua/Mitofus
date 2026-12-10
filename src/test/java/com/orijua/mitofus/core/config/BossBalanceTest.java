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

/** The Bone Lord's file, {@code boss/bone_lord.json}: it says what DEFAULT says, refuses bad numbers, and its phase rules. */
class BossBalanceTest {
    private static final BossBalance D = BossBalance.DEFAULT;

    private static JsonObject shipped() throws IOException {
        try (InputStream in = BossBalanceTest.class.getResourceAsStream("/data/mitofus/mitofus/boss/bone_lord.json")) {
            assertTrue(in != null, "boss/bone_lord.json is missing");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static void assertRefused(String what, Consumer<JsonObject> spoil) throws IOException {
        JsonObject json = shipped();
        spoil.accept(json);
        assertTrue(BossBalance.CODEC.parse(JsonOps.INSTANCE, json).error().isPresent(), what + " must be refused");
    }

    @Test
    void shippedFileSaysWhatTheDefaultsSay() throws IOException {
        assertEquals(D, BossBalance.CODEC.parse(JsonOps.INSTANCE, shipped()).getOrThrow());
        assertEquals(D, BossBalance.CODEC.parse(JsonOps.INSTANCE, BossBalance.CODEC.encodeStart(JsonOps.INSTANCE, D).getOrThrow()).getOrThrow());
    }

    @Test
    void theBoneLordKeepsItsOldNumbersAndGetsTheApprovedOnes() {
        assertAll(
                () -> assertEquals("mitofus:shadow", D.element().toString()),
                () -> assertEquals(0.66, D.phaseTwoHealth()),
                () -> assertEquals(0.33, D.phaseThreeHealth()),
                () -> assertEquals(2, D.phaseTwoSummons()),
                () -> assertEquals(2, D.guards()),
                () -> assertEquals(0.4, D.guardedDamageTaken()),
                () -> assertEquals(15, D.guardRaiseSeconds()),
                () -> assertEquals(2.0, D.regenPercent()),
                () -> assertEquals(200, D.outOfCombatTicks()));
    }

    @Test
    void phasesChangeAtTheirThresholds() {
        assertEquals(1, D.phaseAt(1.0));
        assertEquals(1, D.phaseAt(0.661));
        assertEquals(2, D.phaseAt(0.66));
        assertEquals(2, D.phaseAt(132.0f / 200.0f), "exactly 66 % of 200 as float health");
        assertEquals(2, D.phaseAt(0.331));
        assertEquals(3, D.phaseAt(0.33));
        assertEquals(3, D.phaseAt(0.0));
    }

    @Test
    void theWaveOnlyStartsInPhaseTwoAndHitsHarderInPhaseThree() {
        assertEquals(0, D.waveSeconds(1));
        assertEquals(0.0, D.waveDamage(1));
        assertEquals(8, D.waveSeconds(2));
        assertEquals(6.0, D.waveDamage(2));
        assertEquals(6, D.waveSeconds(3));
        assertEquals(8.0, D.waveDamage(3));
    }

    @Test
    void guardsCutTheDamageItTakes() {
        assertEquals(4.0f, D.damageTaken(10.0f, true), 1.0e-6);
        assertEquals(10.0f, D.damageTaken(10.0f, false));
    }

    @Test
    void badNumbersAreRefused() throws IOException {
        assertRefused("phase three above phase two", j -> j.addProperty("phase_three_health", 0.7));
        assertRefused("a threshold above 1", j -> j.addProperty("phase_two_health", 1.5));
        assertRefused("too many guards", j -> j.addProperty("guards", BossBalance.MAX_SUMMONS + 1));
        assertRefused("a fractional guard count", j -> j.addProperty("guards", 2.5));
        assertRefused("damage taken above 100 %", j -> j.addProperty("guarded_damage_taken", 1.1));
        assertRefused("a wave of no radius", j -> j.addProperty("wave_radius", 0));
        assertRefused("a wave every 0 seconds", j -> j.addProperty("phase_two_wave_seconds", 0));
        assertRefused("a regen above 100 %", j -> j.addProperty("regen_percent", 100.5));
        assertRefused("a bad element id", j -> j.addProperty("element", "Not An Id"));
        assertRefused("a missing number", j -> j.remove("guards"));
    }

    @Test
    void risingRulesAndOldFilesWithoutThem() throws IOException {
        BossBalance.Rising rising = D.rising();
        assertAll(
                () -> assertEquals(50, rising.level(0), "never below level 50 with no player near"),
                () -> assertEquals(50, rising.level(30), "a level 30 player still meets level 50"),
                () -> assertEquals(62, rising.level(60), "two levels above a level 60 player"),
                () -> assertEquals(1200, rising.restSeconds(), "one in-game day of rest"));
        JsonObject old = shipped();
        old.remove("rising");
        assertEquals(D, BossBalance.CODEC.parse(JsonOps.INSTANCE, old).getOrThrow(), "a file without rising gets the defaults");
        assertRefused("a zero rising radius", json -> json.getAsJsonObject("rising").addProperty("radius", 0.0));
        assertRefused("a zero minimum level", json -> json.getAsJsonObject("rising").addProperty("min_level", 0));
        assertRefused("a negative rest", json -> json.getAsJsonObject("rising").addProperty("rest_seconds", -1));
    }

    @Test
    void nightIsFromDuskToDawn() {
        assertAll(
                () -> assertTrue(!com.orijua.mitofus.feature.mob.FallenFieldRising.isNight(6_000L), "noon is day"),
                () -> assertTrue(com.orijua.mitofus.feature.mob.FallenFieldRising.isNight(18_000L), "midnight is night"),
                () -> assertTrue(com.orijua.mitofus.feature.mob.FallenFieldRising.isNight(24_000L * 5 + 13_000L), "dusk of a later day"),
                () -> assertTrue(!com.orijua.mitofus.feature.mob.FallenFieldRising.isNight(24_000L * 5 + 23_000L), "dawn is day"));
    }
}
