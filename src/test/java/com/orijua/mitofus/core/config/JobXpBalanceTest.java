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

/** The shipped {@code job_xp/farmer.json} and what a {@code job_xp} file may not say. */
class JobXpBalanceTest {
    private static final Path DATA = Path.of("src/main/resources/data/mitofus");

    private static JsonObject farmer() {
        try {
            return JsonParser.parseString(Files.readString(DATA.resolve("mitofus/job_xp/farmer.json"))).getAsJsonObject();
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
        assertEquals("mitofus:farmer_crops", crop.blocks().location().toString());
        assertEquals(balance, JobXpBalance.CODEC.parse(JsonOps.INSTANCE, JobXpBalance.CODEC.encodeStart(JsonOps.INSTANCE, balance).getOrThrow()).getOrThrow());
        assertEquals(JsonParser.parseString("[\"minecraft:wheat\", \"minecraft:carrots\", \"minecraft:potatoes\", \"minecraft:beetroots\"]"),
                JsonParser.parseString(Files.readString(DATA.resolve("tags/block/farmer_crops.json"))).getAsJsonObject().get("values"));
    }

    @Test
    void onlyTheFarmerHasALevelOfItsOwnSoFar() throws IOException {
        try (var files = Files.list(DATA.resolve("mitofus/job_xp"))) {
            assertEquals(List.of("farmer.json"), files.map(file -> file.getFileName().toString()).toList());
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
        refused("an unknown activity", json -> json.getAsJsonObject("activities").add("no_such_work",
                json.getAsJsonObject("activities").get("mature_crop")));
    }
}
