package com.orijua.mitofus.core.config;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.IntStream;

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
    void theShadowZoneHasTheApprovedNumbersInWholeTicks() {
        BossBalance.ShadowZone zone = D.shadowZone().orElseThrow();
        assertAll(
                () -> assertEquals(2.5, zone.radius(), "half the wave's radius"),
                () -> assertEquals(5.0, D.waveRadius(), "the wave keeps its radius"),
                () -> assertEquals(8.0, D.waveDamage(3), "and its phase three damage"),
                () -> assertEquals(6, D.waveSeconds(3), "and its interval"),
                () -> assertEquals(20, zone.warningTicks()),
                () -> assertEquals(80, zone.durationTicks()),
                () -> assertEquals(20, zone.pulseTicks()),
                () -> assertEquals(100, zone.lifeTicks()),
                () -> assertEquals(2.0, zone.damagePerPulse(), "one heart per pulse"));
    }

    @Test
    void theZonePulsesOnceASecondAfterItsWarningAndLastlyAtItsEnd() {
        BossBalance.ShadowZone zone = D.shadowZone().orElseThrow();
        List<Integer> pulses = IntStream.rangeClosed(0, 120).filter(zone::pulsesAt).boxed().toList();
        assertEquals(List.of(40, 60, 80, 100), pulses, "no pulse during the warning; four pulses, the last at expiry");
        BossBalance.ShadowZone odd = new BossBalance.ShadowZone(2.0, 0.5, 1.0, 0.3, 1.0);
        assertEquals(List.of(16, 22, 28), IntStream.rangeClosed(0, 60).filter(odd::pulsesAt).boxed().toList(),
                "times round to whole ticks once (0.3 s = 6 ticks); no pulse after the 20-tick active time");
    }

    @Test
    void oldFilesWithoutAZoneStillLoadWithNone() throws IOException {
        JsonObject old = shipped();
        old.remove("shadow_zone");
        BossBalance parsed = BossBalance.CODEC.parse(JsonOps.INSTANCE, old).getOrThrow();
        assertTrue(parsed.shadowZone().isEmpty(), "no block, no zone");
        assertEquals(D.withShadowZone(Optional.empty()), parsed, "everything else as before");
    }

    @Test
    void aTunedZoneIsReadAndBadZoneNumbersAreRefused() throws IOException {
        JsonObject tuned = shipped();
        tuned.getAsJsonObject("shadow_zone").addProperty("radius", 3.5);
        assertEquals(3.5, BossBalance.CODEC.parse(JsonOps.INSTANCE, tuned).getOrThrow().shadowZone().orElseThrow().radius());
        assertRefused("a zone of no radius", j -> zone(j).addProperty("radius", 0));
        assertRefused("a zone wider than any boss reach", j -> zone(j).addProperty("radius", BossBalance.MAX_RADIUS + 1));
        assertRefused("a zone without warning", j -> zone(j).addProperty("warning_seconds", 0));
        assertRefused("a warning shorter than a tick", j -> zone(j).addProperty("warning_seconds", 0.01));
        assertRefused("a negative duration", j -> zone(j).addProperty("duration_seconds", -1));
        assertRefused("a zone lasting over a minute", j -> zone(j).addProperty("duration_seconds", 61));
        assertRefused("a pulse interval of zero", j -> zone(j).addProperty("pulse_interval_seconds", 0));
        assertRefused("a pulse interval longer than the zone", j -> zone(j).addProperty("pulse_interval_seconds", 5));
        assertRefused("negative damage", j -> zone(j).addProperty("damage_per_pulse", -1));
        assertRefused("damage above the cap", j -> zone(j).addProperty("damage_per_pulse", BossBalance.MAX_DAMAGE + 1));
        assertRefused("a NaN radius", j -> zone(j).addProperty("radius", Double.NaN));
        assertRefused("a missing zone number", j -> zone(j).remove("damage_per_pulse"));
        assertRefused("a zone that is not an object", j -> j.addProperty("shadow_zone", 2));
    }

    @Test
    void theReadinessNumbersAreReadAndBadOnesRefused() throws IOException {
        assertEquals(new BossBalance.Readiness(12.0, 16.0, 5), D.readiness());
        JsonObject old = shipped();
        old.remove("readiness");
        assertEquals(D, BossBalance.CODEC.parse(JsonOps.INSTANCE, old).getOrThrow(), "a file without them gets the defaults");
        JsonObject tuned = shipped();
        readiness(tuned).addProperty("radius", 10.0);
        assertEquals(new BossBalance.Readiness(10.0, 16.0, 5), BossBalance.CODEC.parse(JsonOps.INSTANCE, tuned).getOrThrow().readiness());
        assertRefused("no radius", j -> readiness(j).addProperty("radius", 0));
        assertRefused("a NaN radius", j -> readiness(j).addProperty("radius", Double.NaN));
        assertRefused("a visit that ends inside its radius", j -> readiness(j).addProperty("again_radius", 11.9));
        assertRefused("a distance above the cap", j -> readiness(j).addProperty("again_radius", BossBalance.Readiness.MAX_DISTANCE + 1));
        assertRefused("a negative time", j -> readiness(j).addProperty("seconds_between", -1));
        assertRefused("a time above the cap", j -> readiness(j).addProperty("seconds_between", BossBalance.MAX_SECONDS + 1));
        assertRefused("a missing number", j -> readiness(j).remove("seconds_between"));
    }

    private static JsonObject readiness(JsonObject json) {
        return json.getAsJsonObject("readiness");
    }

    private static JsonObject zone(JsonObject json) {
        return json.getAsJsonObject("shadow_zone");
    }

    @Test
    void nightIsFromDuskToDawn() {
        assertAll(
                () -> assertTrue(!com.orijua.mitofus.feature.mob.BossRising.isNight(6_000L), "noon is day"),
                () -> assertTrue(com.orijua.mitofus.feature.mob.BossRising.isNight(18_000L), "midnight is night"),
                () -> assertTrue(com.orijua.mitofus.feature.mob.BossRising.isNight(24_000L * 5 + 13_000L), "dusk of a later day"),
                () -> assertTrue(!com.orijua.mitofus.feature.mob.BossRising.isNight(24_000L * 5 + 23_000L), "dawn is day"));
    }
}
