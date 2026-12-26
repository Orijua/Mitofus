package com.orijua.mitofus.core.config;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.orijua.mitofus.feature.mob.MobLevel;
import com.orijua.mitofus.feature.mob.MobLevelRules;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Mob levels by biome inside Mitofus (#111): the shipped pilot table, the lookup order, elite headroom and validation. */
class BiomeLevelBalanceTest {
    private static final BiomeLevelBalance T = BiomeLevelBalance.DEFAULT;

    private static ResourceLocation mc(String path) {
        return ResourceLocation.withDefaultNamespace(path);
    }

    private static BiomeLevelBalance.Tier tierOf(BiomeLevelBalance table, String biome, String... tags) {
        Set<ResourceLocation> in = Set.of(java.util.Arrays.stream(tags).map(BiomeLevelBalanceTest::mc).toArray(ResourceLocation[]::new));
        return table.tier(Optional.of(mc(biome)), in::contains);
    }

    private static JsonObject shipped() throws IOException {
        try (InputStream in = BiomeLevelBalanceTest.class.getResourceAsStream("/data/mitofus/mitofus/biome_level/default.json")) {
            assertTrue(in != null, "biome_level/default.json is missing");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static void assertRefused(String what, Consumer<JsonObject> spoil) throws IOException {
        JsonObject json = shipped();
        spoil.accept(json);
        assertTrue(BiomeLevelBalance.CODEC.parse(JsonOps.INSTANCE, json).error().isPresent(), what + " must be refused");
    }

    @Test
    void theShippedFileIsTheDefaultAndRoundTrips() throws IOException {
        assertEquals(T, BiomeLevelBalance.CODEC.parse(JsonOps.INSTANCE, shipped()).getOrThrow());
        assertEquals(T, BiomeLevelBalance.CODEC.parse(JsonOps.INSTANCE, BiomeLevelBalance.CODEC.encodeStart(JsonOps.INSTANCE, T).getOrThrow()).getOrThrow());
    }

    @Test
    void thePilotTiersAreTheApprovedRanges() {
        BiomeLevelBalance.Tier starter = tierOf(T, "plains");
        assertEquals(new OutsideBalance.LevelRange(1, 5), starter.levels());
        assertFalse(starter.randomElites(), "no random elites in starter biomes");
        assertEquals(starter, tierOf(T, "sunflower_plains"));
        assertEquals(starter, tierOf(T, "meadow"));
        for (String rough : new String[]{"dark_forest", "jagged_peaks", "frozen_peaks", "stony_peaks"}) {
            assertEquals(new OutsideBalance.LevelRange(13, 20), tierOf(T, rough).levels(), rough);
            assertTrue(tierOf(T, rough).randomElites());
        }
        assertEquals(new OutsideBalance.LevelRange(6, 12), tierOf(T, "forest").levels(), "an unmapped biome is ordinary");
        assertEquals(new OutsideBalance.LevelRange(6, 12), T.tier(Optional.empty(), tag -> false).levels(), "no biome: the default");
    }

    @Test
    void anIdWinsOverATagAndOverlappingTagsAreDeterministic() {
        BiomeLevelBalance table = new BiomeLevelBalance(T.tiers(), "ordinary",
                Map.of("minecraft:plains", "starter", "#minecraft:is_b", "rough", "#minecraft:is_a", "starter"), 10, 2);
        assertEquals(table.tiers().get("starter"), tierOf(table, "plains", "is_b"), "the id wins over a tag");
        // Both tags match: tags are tried in key order, so #minecraft:is_a wins every time.
        for (int i = 0; i < 10; i++) {
            assertEquals(table.tiers().get("starter"), tierOf(table, "forest", "is_a", "is_b"));
        }
        assertEquals(table.tiers().get("rough"), tierOf(table, "forest", "is_b"));
        assertEquals(table.tiers().get("ordinary"), tierOf(table, "forest"));
    }

    @Test
    void eliteHeadroomIsTenPercentRoundedDownWithAtLeastTwoLevels() {
        assertEquals(7, T.eliteCeiling(5), "small maximum: +2");
        assertEquals(14, T.eliteCeiling(12), "12 + 1.2 rounds to +1, so +2");
        assertEquals(17, T.eliteCeiling(15));
        assertEquals(22, T.eliteCeiling(20), "exactly 10%");
        assertEquals(27, T.eliteCeiling(25), "25 + 2.5 rounds down to +2");
        assertEquals(34, T.eliteCeiling(31), "31 + 3.1 rounds down to +3");
        assertEquals(110, T.eliteCeiling(100));
    }

    @Test
    void starterRollsStayInRangeWithNoElites() {
        RandomSource random = RandomSource.create(11);
        BiomeLevelBalance.Tier starter = tierOf(T, "plains");
        MobBalance alwaysElite = new MobBalance(2, 0.08, 0.05, 1.0, 0.5, 3.0, 0.25, 0.00005, 0.92, 15, 30, 25, 50);
        boolean sawMin = false;
        boolean sawMax = false;
        for (int i = 0; i < 2000; i++) {
            MobLevel mob = MobLevelRules.rollInMitofus(alwaysElite, T, starter, random);
            assertFalse(mob.elite(), "no random elites in a starter biome, even at a 100% elite chance");
            assertTrue(mob.level() >= 1 && mob.level() <= 5, "starter is 1-5: " + mob.level());
            sawMin |= mob.level() == 1;
            sawMax |= mob.level() == 5;
        }
        assertTrue(sawMin && sawMax, "both ends are included");
    }

    @Test
    void elsewhereNormalsStayInRangeAndElitesStayUnderTheCeiling() {
        RandomSource random = RandomSource.create(13);
        BiomeLevelBalance.Tier rough = tierOf(T, "dark_forest");
        MobBalance noElites = new MobBalance(2, 0.08, 0.05, 0.0, 0.5, 3.0, 0.25, 0.00005, 0.92, 15, 30, 25, 50);
        MobBalance alwaysElite = new MobBalance(2, 0.08, 0.05, 1.0, 0.5, 3.0, 0.25, 0.00005, 0.92, 15, 30, 25, 50);
        for (int i = 0; i < 2000; i++) {
            MobLevel normal = MobLevelRules.rollInMitofus(noElites, T, rough, random);
            assertFalse(normal.elite());
            assertTrue(normal.level() >= 13 && normal.level() <= 20, "rough is 13-20: " + normal.level());
        }
        boolean aboveRange = false;
        for (int i = 0; i < 2000; i++) {
            MobLevel elite = MobLevelRules.rollInMitofus(alwaysElite, T, rough, random);
            assertTrue(elite.elite());
            assertTrue(elite.level() >= 13 && elite.level() <= 22, "a rough elite is 13-22: " + elite.level());
            aboveRange |= elite.level() > 20;
        }
        assertTrue(aboveRange, "elites can use the headroom");
    }

    @Test
    void badTablesAreRefused() throws IOException {
        assertRefused("min above max", j -> j.getAsJsonObject("tiers").getAsJsonObject("starter").addProperty("min_level", 6));
        assertRefused("level 0", j -> j.getAsJsonObject("tiers").getAsJsonObject("starter").addProperty("min_level", 0));
        assertRefused("a fractional level", j -> j.getAsJsonObject("tiers").getAsJsonObject("rough").addProperty("max_level", 20.5));
        assertRefused("an unknown default tier", j -> j.addProperty("default_tier", "nowhere"));
        assertRefused("a biome naming no tier", j -> j.getAsJsonObject("biomes").addProperty("minecraft:forest", "nowhere"));
        assertRefused("a bad biome key", j -> j.getAsJsonObject("biomes").addProperty("#Not A Tag", "starter"));
        assertRefused("negative headroom", j -> j.addProperty("elite_headroom_percent", -1));
        assertRefused("no tiers", j -> j.add("tiers", new JsonObject()));
    }
}
