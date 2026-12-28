package com.orijua.mitofus.core.config;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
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
        assertEquals(2, crop.xp());
        assertEquals("mitofus:farmer_crops", crop.blocks().orElseThrow().location().toString());
        assertEquals(balance, JobXpBalance.CODEC.parse(JsonOps.INSTANCE, JobXpBalance.CODEC.encodeStart(JsonOps.INSTANCE, balance).getOrThrow()).getOrThrow());
        assertEquals(JsonParser.parseString("[\"minecraft:wheat\", \"minecraft:carrots\", \"minecraft:potatoes\", \"minecraft:beetroots\", \"mitofus:mountain_thyme\"]"),
                JsonParser.parseString(Files.readString(DATA.resolve("tags/block/farmer_crops.json"))).getAsJsonObject().get("values"));
    }

    @Test
    void theShippedFisherHasTheTrialValues() throws IOException {
        JobXpBalance fisher = JobXpBalance.CODEC.parse(JsonOps.INSTANCE, shipped("fisher")).getOrThrow();
        assertEquals(10, fisher.xpPerLevelSquared(), "the farmer's curve");
        assertEquals(List.of(25, 50, 100), fisher.milestones());
        JobXpBalance.Reward fish = fisher.activities().get(JobXpBalance.Activity.FISH_CAUGHT);
        JobXpBalance.Reward rare = fisher.activities().get(JobXpBalance.Activity.RARE_FISH_DISCOVERED);
        assertEquals(List.of(35, 70), List.of(fish.xp(), rare.xp()));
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
        assertEquals(12, log.xp());
        assertEquals("minecraft:logs", log.items().orElseThrow().location().toString());
    }

    @Test
    void theShippedTailorIsPaidPerGarmentAndPerWearMended() {
        JobXpBalance tailor = JobXpBalance.CODEC.parse(JsonOps.INSTANCE, shipped("tailor")).getOrThrow();
        assertEquals(10, tailor.xpPerLevelSquared(), "the farmer's curve");
        assertEquals(List.of(25, 50, 100), tailor.milestones());
        assertEquals(List.of(JobXpBalance.Activity.GARMENT_CRAFTED, JobXpBalance.Activity.GARMENT_MENDED), List.copyOf(tailor.activities().keySet()));
        JobXpBalance.Reward crafted = tailor.activities().get(JobXpBalance.Activity.GARMENT_CRAFTED);
        JobXpBalance.Reward mended = tailor.activities().get(JobXpBalance.Activity.GARMENT_MENDED);
        assertEquals(List.of(55, 1, 5, 10), List.of(crafted.xp(), crafted.per(), mended.xp(), mended.per()));
        assertEquals("mitofus:tailor_products", crafted.items().orElseThrow().location().toString(), "garments and the materials bag");
        assertEquals("mitofus:cloth_garments", mended.items().orElseThrow().location().toString());
        int wear = TailoringBalance.DEFAULT.clothTunic().durability();
        assertTrue(mended.xpFor(wear) < crafted.xpFor(1), "a full mend is worth less than a new garment");
        assertEquals(tailor, JobXpBalance.CODEC.parse(JsonOps.INSTANCE, JobXpBalance.CODEC.encodeStart(JsonOps.INSTANCE, tailor).getOrThrow()).getOrThrow());
    }

    @Test
    void theShippedAlchemistIsPaidMoreForAnInfusionAtItsPoint() {
        JobXpBalance alchemist = JobXpBalance.CODEC.parse(JsonOps.INSTANCE, shipped("alchemist")).getOrThrow();
        assertEquals(10, alchemist.xpPerLevelSquared(), "the farmer's curve");
        assertEquals(List.of(25, 50, 100), alchemist.milestones());
        assertEquals(List.of(JobXpBalance.Activity.INFUSION_AT_ITS_POINT, JobXpBalance.Activity.BITTER_INFUSION), List.copyOf(alchemist.activities().keySet()));
        JobXpBalance.Reward good = alchemist.activities().get(JobXpBalance.Activity.INFUSION_AT_ITS_POINT);
        JobXpBalance.Reward bitter = alchemist.activities().get(JobXpBalance.Activity.BITTER_INFUSION);
        assertEquals(List.of(20, 8), List.of(good.xp(), bitter.xp()));
        assertEquals("mitofus:infusions", good.items().orElseThrow().location().toString());
        assertEquals("mitofus:bitter_infusions", bitter.items().orElseThrow().location().toString());
    }

    @Test
    void theShippedCookIsPaidDoubleByHand() {
        JobXpBalance cook = JobXpBalance.CODEC.parse(JsonOps.INSTANCE, shipped("cook")).getOrThrow();
        assertEquals(10, cook.xpPerLevelSquared(), "the farmer's curve");
        assertEquals(List.of(25, 50, 100), cook.milestones());
        assertEquals(List.of(JobXpBalance.Activity.MEAL_COOKED_BY_HAND, JobXpBalance.Activity.MEAL_COOKED_AUTOMATICALLY), List.copyOf(cook.activities().keySet()));
        JobXpBalance.Reward byHand = cook.activities().get(JobXpBalance.Activity.MEAL_COOKED_BY_HAND);
        JobXpBalance.Reward automatic = cook.activities().get(JobXpBalance.Activity.MEAL_COOKED_AUTOMATICALLY);
        assertEquals(List.of(40, 20), List.of(byHand.xp(), automatic.xp()));
        assertEquals("mitofus:cook_meals", byHand.items().orElseThrow().location().toString());
        assertEquals(byHand.items(), automatic.items());
    }

    @Test
    void measuredWorkDoneInPartsNeverPaysMore() {
        for (int[] rate : new int[][]{{1, 10}, {3, 7}, {5, 1}}) {
            JobXpBalance.Reward reward = new JobXpBalance.Reward(Optional.empty(), Optional.empty(), rate[0], rate[1]);
            assertEquals(0, reward.xpFor(0));
            for (int first = 0; first <= 80; first++) {
                for (int second = 0; second <= 80 - first; second++) {
                    assertTrue(reward.xpFor(first) + reward.xpFor(second) <= reward.xpFor(first + second), first + " and " + second);
                }
            }
        }
        assertEquals(Integer.MAX_VALUE, new JobXpBalance.Reward(Optional.empty(), Optional.empty(), 100_000, 1).xpFor(Integer.MAX_VALUE), "never wraps around");
    }

    @Test
    void onlyTheseJobsHaveALevelOfTheirOwnSoFar() throws IOException {
        try (var files = Files.list(DATA.resolve("mitofus/job_xp"))) {
            assertEquals(List.of("alchemist.json", "cook.json", "farmer.json", "fisher.json", "tailor.json", "woodcutter.json"), files.map(file -> file.getFileName().toString()).sorted().toList());
        }
    }

    /** Wood and stone cost almost nothing to get: forging them must not be the quickest way to level (see the design's pace table). */
    @Test
    void cheapForgingPaysMuchLessThanMetal() throws IOException {
        Path recipes = Path.of("src/generated/resources/data/mitofus/recipe/forging");
        for (String piece : List.of("sword", "pickaxe", "axe", "shovel", "hoe")) {
            int[] xp = new int[3];
            String[] tiers = {"wooden", "stone", "iron"};
            for (int i = 0; i < tiers.length; i++) {
                JsonObject recipe = JsonParser.parseString(Files.readString(recipes.resolve(tiers[i] + "_" + piece + ".json"))).getAsJsonObject();
                xp[i] = recipe.has("smithing_xp") ? recipe.get("smithing_xp").getAsInt() : 10; // 10 is the recipe codec's default, not written
            }
            assertTrue(xp[0] >= 1 && xp[0] <= xp[1] && xp[1] * 5 <= xp[2], piece + ": " + List.of(xp[0], xp[1], xp[2]));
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
        refused("a share of a crop", json -> json.getAsJsonObject("activities").getAsJsonObject("mature_crop").addProperty("per", 2));
        for (int per : new int[]{0, -10}) {
            JsonObject tailor = shipped("tailor");
            tailor.getAsJsonObject("activities").getAsJsonObject("garment_mended").addProperty("per", per);
            assertTrue(JobXpBalance.CODEC.parse(JsonOps.INSTANCE, tailor).isError(), "XP per " + per + " points of wear must be refused");
        }
        refused("an unknown activity", json -> json.getAsJsonObject("activities").add("no_such_work",
                json.getAsJsonObject("activities").get("mature_crop")));
    }
}
