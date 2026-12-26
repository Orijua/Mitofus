package com.orijua.mitofus.core.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.orijua.mitofus.core.config.JobPerkBalance.Tier;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JobPerkBalanceTest {
    private static final JobPerkBalance D = JobPerkBalance.DEFAULT;

    private static JsonObject shipped() throws IOException {
        try (InputStream in = JobPerkBalanceTest.class.getResourceAsStream("/data/mitofus/mitofus/job_perk/blacksmith.json")) {
            assertTrue(in != null, "job_perk/blacksmith.json is missing");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static void assertRefused(String what, Consumer<JsonArray> spoil) throws IOException {
        JsonObject json = shipped();
        spoil.accept(json.getAsJsonArray("slower_wear"));
        assertTrue(JobPerkBalance.CODEC.parse(JsonOps.INSTANCE, json).error().isPresent(), what + " must be refused");
    }

    private static void edit(JsonArray tiers, int index, String field, Number value) {
        tiers.get(index).getAsJsonObject().addProperty(field, value);
    }

    @Test
    void theShippedFileSaysWhatTheDefaultSays() throws IOException {
        assertEquals(D, JobPerkBalance.CODEC.parse(JsonOps.INSTANCE, shipped()).getOrThrow());
        assertEquals(D, JobPerkBalance.CODEC.parse(JsonOps.INSTANCE, JobPerkBalance.CODEC.encodeStart(JsonOps.INSTANCE, D).getOrThrow()).getOrThrow());
    }

    @Test
    void theHighestTierReachedReplacesTheOthers() {
        int[][] expected = {{0, 0, 25}, {24, 0, 25}, {25, 15, 50}, {49, 15, 50}, {50, 25, 100}, {99, 25, 100}, {100, 35, 0}, {500, 35, 0}};
        for (int[] row : expected) {
            assertEquals(row[1], D.active(row[0]).map(Tier::percent).orElse(0), "percent at level " + row[0]);
            assertEquals(row[2], D.next(row[0]).map(Tier::level).orElse(0), "next milestone at level " + row[0]);
        }
        assertEquals(0, D.earned(24));
        assertEquals(1, D.earned(25));
        assertEquals(3, D.earned(100));
        assertEquals(Optional.empty(), D.next(100));
    }

    @Test
    void badNumbersAreRefused() throws IOException {
        assertRefused("no tiers", tiers -> {
            while (!tiers.isEmpty()) {
                tiers.remove(0);
            }
        });
        assertRefused("level 0", tiers -> edit(tiers, 0, "level", 0));
        assertRefused("a level above the limit", tiers -> edit(tiers, 2, "level", JobPerkBalance.MAX_LEVEL + 1));
        assertRefused("a fractional level", tiers -> edit(tiers, 0, "level", 25.5));
        assertRefused("0 percent", tiers -> edit(tiers, 0, "percent", 0));
        assertRefused("unbreakable gear", tiers -> edit(tiers, 2, "percent", 100));
        assertRefused("a fractional percent", tiers -> edit(tiers, 0, "percent", 15.5));
        assertRefused("two tiers at one level", tiers -> edit(tiers, 1, "level", 25));
        assertRefused("a tier that lowers the perk", tiers -> edit(tiers, 1, "percent", 10));
        assertRefused("a missing percent", tiers -> tiers.get(0).getAsJsonObject().remove("percent"));
    }
}
