package com.orijua.mitofus.core.config;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The shipped {@code job_xp} files and what a {@code job_xp} file may not say. */
class JobXpBalanceTest {
    private static final Path DATA = Path.of("src/main/resources/data/mitofus");

    private static JsonObject farmer() {
        return shipped("farmer");
    }

    private static JsonObject shipped(String job) {
        try {
            return JsonParser.parseString(Files.readString(DATA.resolve("mitofus/job_xp/" + job + ".json"))).getAsJsonObject();
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void refused(String what, Consumer<JsonObject> spoil) {
        JsonObject json = farmer();
        spoil.accept(json);
        assertTrue(JobXpBalance.CODEC.parse(JsonOps.INSTANCE, json).isError(), what + " must be refused");
    }

    @Test
    void theShippedFarmerHasTheTrialValues() throws IOException {
        JobXpBalance balance = JobXpBalance.CODEC.parse(JsonOps.INSTANCE, farmer()).getOrThrow();
        assertEquals(10, balance.xpPerLevelSquared());
        assertEquals(List.of(25, 50, 100), balance.milestones());
        JobXpBalance.Reward crop = balance.activities().get(JobXpBalance.Activity.MATURE_CROP);
        assertEquals(10, crop.xp());
        assertEquals("mitofus:farmer_crops", crop.blocks().orElseThrow().location().toString());
        assertEquals(balance, JobXpBalance.CODEC.parse(JsonOps.INSTANCE, JobXpBalance.CODEC.encodeStart(JsonOps.INSTANCE, balance).getOrThrow()).getOrThrow());
        assertEquals(JsonParser.parseString("[\"minecraft:wheat\", \"minecraft:carrots\", \"minecraft:potatoes\", \"minecraft:beetroots\"]"),
                JsonParser.parseString(Files.readString(DATA.resolve("tags/block/farmer_crops.json"))).getAsJsonObject().get("values"));
    }

    @Test
    void theShippedFisherHasTheTrialValues() throws IOException {
        JobXpBalance fisher = JobXpBalance.CODEC.parse(JsonOps.INSTANCE, shipped("fisher")).getOrThrow();
        assertEquals(10, fisher.xpPerLevelSquared(), "the farmer's curve");
        assertEquals(List.of(25, 50, 100), fisher.milestones());
        JobXpBalance.Reward fish = fisher.activities().get(JobXpBalance.Activity.FISH_CAUGHT);
        JobXpBalance.Reward rare = fisher.activities().get(JobXpBalance.Activity.RARE_FISH_DISCOVERED);
        assertEquals(List.of(10, 20), List.of(fish.xp(), rare.xp()));
        assertEquals("mitofus:fisher_fish", fish.items().orElseThrow().location().toString());
        assertEquals("mitofus:rare_fish", rare.items().orElseThrow().location().toString());
        assertEquals(List.of(JobXpBalance.Activity.FISH_CAUGHT, JobXpBalance.Activity.RARE_FISH_DISCOVERED), List.copyOf(fisher.activities().keySet()));
        assertEquals(fisher, JobXpBalance.CODEC.parse(JsonOps.INSTANCE, JobXpBalance.CODEC.encodeStart(JsonOps.INSTANCE, fisher).getOrThrow()).getOrThrow());
    }

    @Test
    void theShippedWoodcutterIsPaidPerLogCut() throws IOException {
        JobXpBalance woodcutter = JobXpBalance.CODEC.parse(JsonOps.INSTANCE,
                JsonParser.parseString(Files.readString(DATA.resolve("mitofus/job_xp/woodcutter.json")))).getOrThrow();
        assertEquals(10, woodcutter.xpPerLevelSquared(), "the farmer's curve");
        assertEquals(List.of(25, 50, 100), woodcutter.milestones());
        assertEquals(List.of(JobXpBalance.Activity.LOG_CUT), List.copyOf(woodcutter.activities().keySet()));
        JobXpBalance.Reward log = woodcutter.activities().get(JobXpBalance.Activity.LOG_CUT);
        assertEquals(10, log.xp());
        assertEquals("minecraft:logs", log.items().orElseThrow().location().toString());
    }

    @Test
    void onlyTheseJobsHaveALevelOfTheirOwnSoFar() throws IOException {
        try (var files = Files.list(DATA.resolve("mitofus/job_xp"))) {
            assertEquals(List.of("farmer.json", "fisher.json", "woodcutter.json"), files.map(file -> file.getFileName().toString()).sorted().toList());
        }
    }

    /** Taking a job teaches it because of its own {@code earned_level}, so the two may not disagree. */
    @Test
    void theJobsWithAnXpFileAreTheOnesThatSaySo() throws IOException {
        try (var jobs = Files.list(DATA.resolve("mitofus/job"))) {
            for (var job : jobs.toList()) {
                var earned = JsonParser.parseString(Files.readString(job)).getAsJsonObject().get("earned_level");
                assertEquals(Files.exists(DATA.resolve("mitofus/job_xp").resolve(job.getFileName())), earned != null && earned.getAsBoolean(), job.toString());
            }
        }
    }

    @Test
    void badNumbersAndUnknownWorkAreRefused() {
        refused("a flat curve", json -> json.addProperty("xp_per_level_squared", 0));
        refused("a curve that would overflow", json -> json.addProperty("xp_per_level_squared", JobXpBalance.MAX_XP_PER_LEVEL_SQUARED + 1));
        refused("a fractional curve", json -> json.addProperty("xp_per_level_squared", 2.5));
        refused("no curve", json -> json.remove("xp_per_level_squared"));
        refused("milestones out of order", json -> json.add("milestones", JsonParser.parseString("[50, 25]")));
        refused("a milestone at 0", json -> json.add("milestones", JsonParser.parseString("[0]")));
        refused("negative XP", json -> json.getAsJsonObject("activities").getAsJsonObject("mature_crop").addProperty("xp", -1));
        refused("blocks that are not a tag", json -> json.getAsJsonObject("activities").getAsJsonObject("mature_crop").addProperty("blocks", "minecraft:wheat"));
        refused("items for work on blocks", json -> json.getAsJsonObject("activities").getAsJsonObject("mature_crop").addProperty("items", "#mitofus:fisher_fish"));
        refused("work that counts nothing", json -> json.getAsJsonObject("activities").getAsJsonObject("mature_crop").remove("blocks"));
        refused("blocks for fishing", json -> json.getAsJsonObject("activities").add("fish_caught", json.getAsJsonObject("activities").get("mature_crop")));
        refused("an unknown activity", json -> json.getAsJsonObject("activities").add("no_such_work",
                json.getAsJsonObject("activities").get("mature_crop")));
    }
}
