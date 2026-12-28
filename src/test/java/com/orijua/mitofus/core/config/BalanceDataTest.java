package com.orijua.mitofus.core.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The economy, equipment, world and RPG core numbers live in {@code data/mitofus/mitofus/<group>/default.json}. The file that ships must say what the record's
 * DEFAULT says (the game uses DEFAULT before a world is open and in tests), and a file with a number out of range must be refused.
 */
class BalanceDataTest {
    private static JsonObject shipped(String group) throws IOException {
        try (InputStream in = BalanceDataTest.class.getResourceAsStream("/data/mitofus/mitofus/" + group + "/default.json")) {
            assertTrue(in != null, group + "/default.json is missing");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    private static <T> DataResult<T> parse(Codec<T> codec, JsonElement json) {
        return codec.parse(JsonOps.INSTANCE, json);
    }

    private static <T> void assertShippedIsDefault(String group, Codec<T> codec, T expected) throws IOException {
        DataResult<T> result = parse(codec, shipped(group));
        assertTrue(result.result().isPresent(), group + ": " + result.error().map(DataResult.Error::message).orElse(""));
        assertEquals(expected, result.result().get(), group + " default.json differs from DEFAULT");
        assertEquals(expected, parse(codec, codec.encodeStart(JsonOps.INSTANCE, expected).getOrThrow()).getOrThrow(), group + " does not round-trip");
    }

    private static <T> void assertRefused(String group, Codec<T> codec, String what, Consumer<JsonObject> spoil) throws IOException {
        JsonObject json = shipped(group);
        spoil.accept(json);
        assertTrue(parse(codec, json).error().isPresent(), group + ": " + what + " must be refused");
    }

    @Test
    void shippedFilesSayWhatTheDefaultsSay() throws IOException {
        assertShippedIsDefault("trade", TradeBalance.CODEC, TradeBalance.DEFAULT);
        assertShippedIsDefault("offer", OfferBalance.CODEC, OfferBalance.DEFAULT);
        assertShippedIsDefault("commodity", CommodityBalance.CODEC, CommodityBalance.DEFAULT);
        assertShippedIsDefault("storage", StorageBalance.CODEC, StorageBalance.DEFAULT);
        assertShippedIsDefault("smith_shop", SmithShopBalance.CODEC, SmithShopBalance.DEFAULT);
        assertShippedIsDefault("coach", CoachBalance.CODEC, CoachBalance.DEFAULT);
        assertShippedIsDefault("guide", GuideBalance.CODEC, GuideBalance.DEFAULT);
        assertShippedIsDefault("portal", PortalBalance.CODEC, PortalBalance.DEFAULT);
        assertShippedIsDefault("enhancement", EnhanceBalance.CODEC, EnhanceBalance.DEFAULT);
        assertShippedIsDefault("rarity", RarityBalance.CODEC, RarityBalance.DEFAULT);
        assertShippedIsDefault("bow_rarity", BowRarityBalance.CODEC, BowRarityBalance.DEFAULT);
        assertShippedIsDefault("sword_rarity", SwordRarityBalance.CODEC, SwordRarityBalance.DEFAULT);
        assertShippedIsDefault("equip_level", EquipLevelBalance.CODEC, EquipLevelBalance.DEFAULT);
        assertShippedIsDefault("appraisal", AppraisalBalance.CODEC, AppraisalBalance.DEFAULT);
        assertShippedIsDefault("forging", ForgingBalance.CODEC, ForgingBalance.DEFAULT);
        assertShippedIsDefault("smelting", SmeltingBalance.CODEC, SmeltingBalance.DEFAULT);
        assertShippedIsDefault("mob", MobBalance.CODEC, MobBalance.DEFAULT);
        assertShippedIsDefault("stun", StunBalance.CODEC, StunBalance.DEFAULT);
        assertShippedIsDefault("training_dummy", TrainingBalance.CODEC, TrainingBalance.DEFAULT);
        assertShippedIsDefault("shield", ShieldBalance.CODEC, ShieldBalance.DEFAULT);
        assertShippedIsDefault("profession_mastery", MasteryBalance.CODEC, MasteryBalance.DEFAULT);
        assertShippedIsDefault("fishing", FishingBalance.CODEC, FishingBalance.DEFAULT);
        assertShippedIsDefault("woodcutting", WoodcuttingBalance.CODEC, WoodcuttingBalance.DEFAULT);
        assertShippedIsDefault("farming", FarmingBalance.CODEC, FarmingBalance.DEFAULT);
        assertShippedIsDefault("cooking", CookingBalance.CODEC, CookingBalance.DEFAULT);
        assertShippedIsDefault("tailoring", TailoringBalance.CODEC, TailoringBalance.DEFAULT);
        assertShippedIsDefault("materials_bag", MaterialsBagBalance.CODEC, MaterialsBagBalance.DEFAULT);
        assertShippedIsDefault("outside", OutsideBalance.CODEC, OutsideBalance.DEFAULT);
        assertShippedIsDefault("surprise_hit", SurpriseHitBalance.CODEC, SurpriseHitBalance.DEFAULT);
        assertShippedIsDefault("danger_notice", DangerNoticeBalance.CODEC, DangerNoticeBalance.DEFAULT);
        assertShippedIsDefault("region_mob", RegionMobBalance.CODEC, RegionMobBalance.DEFAULT);
        assertShippedIsDefault("tarasca", TarascaBalance.CODEC, TarascaBalance.DEFAULT);
        assertShippedIsDefault("cuelebre", CuelebreBalance.CODEC, CuelebreBalance.DEFAULT);
        assertShippedIsDefault("altamira", AltamiraBalance.CODEC, AltamiraBalance.DEFAULT);
        assertShippedIsDefault("covadonga", CovadongaBalance.CODEC, CovadongaBalance.DEFAULT);
        assertShippedIsDefault("bestiary", BestiaryBalance.CODEC, BestiaryBalance.DEFAULT);
        assertShippedIsDefault("apprentice", ApprenticeBalance.CODEC, ApprenticeBalance.DEFAULT);
        assertShippedIsDefault("story", ContestBalance.CODEC, ContestBalance.DEFAULT);
        assertShippedIsDefault("progression", Balance.CODEC, Balance.DEFAULT);
        assertShippedIsDefault("passive_xp", PassiveXpBalance.CODEC, PassiveXpBalance.DEFAULT);
        assertShippedIsDefault("form_xp", FormXpBalance.CODEC, FormXpBalance.DEFAULT);
        assertShippedIsDefault("skill_cast", SkillBalance.CODEC, SkillBalance.DEFAULT);
        assertShippedIsDefault("skill_mastery", SkillMasteryBalance.CODEC, SkillMasteryBalance.DEFAULT);
        assertShippedIsDefault("legend_title", LegendTitleBalance.CODEC, LegendTitleBalance.DEFAULT);
    }

    private static JsonObject anchor(JsonObject mob, int index) {
        return mob.getAsJsonObject("elite_gear").getAsJsonArray("materials").get(index).getAsJsonObject();
    }

    @Test
    void eliteGearRefusesBadNumbers() throws IOException {
        Codec<MobBalance> m = MobBalance.CODEC;
        assertRefused("mob", m, "Epic before Rare", j -> j.getAsJsonObject("elite_gear").addProperty("epic_from_level", 34));
        assertRefused("mob", m, "half a level", j -> j.getAsJsonObject("elite_gear").addProperty("rare_from_level", 35.5));
        assertRefused("mob", m, "negative luck", j -> j.getAsJsonObject("elite_gear").addProperty("max_luck", -1));
        assertRefused("mob", m, "no materials", j -> j.getAsJsonObject("elite_gear").add("materials", new com.google.gson.JsonArray()));
        assertRefused("mob", m, "levels out of order", j -> anchor(j, 1).addProperty("level", 5));
        assertRefused("mob", m, "a missing material", j -> anchor(j, 0).getAsJsonObject("weights").remove("netherite"));
        assertRefused("mob", m, "an unknown material", j -> anchor(j, 0).getAsJsonObject("weights").addProperty("mithril", 1));
        assertRefused("mob", m, "a negative weight", j -> anchor(j, 0).getAsJsonObject("weights").addProperty("iron", -1));
        assertRefused("mob", m, "a weight that is no number", j -> anchor(j, 0).getAsJsonObject("weights").addProperty("iron", Double.NaN));
        assertRefused("mob", m, "a level with no weight at all", j -> {
            JsonObject weights = anchor(j, 0).getAsJsonObject("weights");
            List.copyOf(weights.keySet()).forEach(material -> weights.addProperty(material, 0));
        });
        JsonObject older = shipped("mob");
        older.remove("elite_gear");
        assertEquals(MobBalance.DEFAULT, parse(m, older).getOrThrow(), "a file from before the group still loads");
    }

    @Test
    void forgingRefusesBadNumbers() throws IOException {
        Codec<ForgingBalance> f = ForgingBalance.CODEC;
        assertRefused("forging", f, "a negative swing", j -> j.getAsJsonObject("manual").addProperty("skill_swing", -1));
        assertRefused("forging", f, "no XP by hand", j -> j.getAsJsonObject("manual").addProperty("xp_multiplier", 0));
        assertRefused("forging", f, "a fractional XP multiplier", j -> j.getAsJsonObject("manual").addProperty("xp_multiplier", 1.5));
        assertRefused("forging", f, "an extra option with no room to grow", j -> j.getAsJsonObject("manual").addProperty("extra_option_from", 1));
        assertRefused("forging", f, "an extra option chance over 1", j -> j.getAsJsonObject("manual").addProperty("max_extra_option_chance", 1.1));
        for (String chance : new String[]{"base", "per_smithing_level", "per_dexterity", "max", "manual_from"}) {
            assertRefused("forging", f, "a negative " + chance, j -> j.getAsJsonObject("great_success").addProperty(chance, -0.1));
            assertRefused("forging", f, chance + " over 1", j -> j.getAsJsonObject("great_success").addProperty(chance, 1.1));
            assertRefused("forging", f, chance + " that is no number", j -> j.getAsJsonObject("great_success").addProperty(chance, Double.NaN));
            assertRefused("forging", f, "no " + chance, j -> j.getAsJsonObject("great_success").remove(chance));
        }
        assertRefused("forging", f, "a precise hand that makes it worse", j -> j.getAsJsonObject("great_success").addProperty("manual_multiplier", 0.5));
        assertRefused("forging", f, "a chance over certain by hand", j -> j.getAsJsonObject("great_success").addProperty("manual_multiplier", 13));
    }

    @Test
    void smeltingRefusesBadNumbers() throws IOException {
        Codec<SmeltingBalance> s = SmeltingBalance.CODEC;
        for (String rate : new String[]{"heat_per_tick", "cool_per_tick", "idle_cool_per_tick", "heating_fuel_ticks"}) {
            assertRefused("smelting", s, rate + " of 0", j -> j.getAsJsonObject("heat").addProperty(rate, 0));
            assertRefused("smelting", s, "a fractional " + rate, j -> j.getAsJsonObject("heat").addProperty(rate, 1.5));
        }
        assertRefused("smelting", s, "a negative chance per level", j -> j.getAsJsonObject("auto").addProperty("extra_chance_per_level", -0.01));
        assertRefused("smelting", s, "an automatic chance over 1", j -> j.getAsJsonObject("auto").addProperty("max_extra_chance", 1.1));
        assertRefused("smelting", s, "no XP by hand", j -> j.getAsJsonObject("manual").addProperty("xp_multiplier", 0));
        assertRefused("smelting", s, "an extra ingot with no room to grow", j -> j.getAsJsonObject("manual").addProperty("extra_from", 1));
        assertRefused("smelting", s, "a manual chance over 1", j -> j.getAsJsonObject("manual").addProperty("max_extra_chance", 1.1));
        assertRefused("smelting", s, "slag where the extra ingot already starts", j -> j.getAsJsonObject("manual").addProperty("slag_below", 0.71));
        assertRefused("smelting", s, "a slag chance that is no number", j -> j.getAsJsonObject("manual").addProperty("max_slag_chance", Double.NaN));
        assertRefused("smelting", s, "no heat", j -> j.remove("heat"));
    }

    @Test
    void apprenticeWorkAndGrowthRefuseBadNumbers() throws IOException {
        Codec<ApprenticeBalance> a = ApprenticeBalance.CODEC;
        assertRefused("apprentice", a, "a fail chance over 1", j -> j.getAsJsonObject("work").addProperty("max_fail_chance", 1.1));
        assertRefused("apprentice", a, "a least fail chance above the most", j -> j.getAsJsonObject("work").addProperty("min_fail_chance", 0.31));
        assertRefused("apprentice", a, "practice that makes him worse", j -> j.getAsJsonObject("work").addProperty("fail_chance_per_level", -0.01));
        assertRefused("apprentice", a, "a penalty that helps", j -> j.getAsJsonObject("work").addProperty("rating_penalty", 1));
        assertRefused("apprentice", a, "a craftsman penalty that is no number", j -> j.getAsJsonObject("work").addProperty("craftsman_rating_penalty", Double.NaN));
        assertRefused("apprentice", a, "fractional ticks saved", j -> j.getAsJsonObject("work").addProperty("ticks_saved_per_level", 2.5));
        assertRefused("apprentice", a, "negative starting XP", j -> j.getAsJsonObject("growth").addProperty("starting_xp", -1));
        assertRefused("apprentice", a, "a grade that unlearns", j -> j.getAsJsonObject("growth").getAsJsonObject("normal").addProperty("xp_multiplier", -1));
        assertRefused("apprentice", a, "a level cap of 0", j -> j.getAsJsonObject("growth").getAsJsonObject("normal").addProperty("level_cap", 0));
        assertRefused("apprentice", a, "a fractional level cap", j -> j.getAsJsonObject("growth").getAsJsonObject("semi_named").addProperty("level_cap", 70.5));
        assertRefused("apprentice", a, "a missing grade", j -> j.getAsJsonObject("growth").remove("named"));
        JsonObject older = shipped("apprentice");
        older.remove("work");
        older.remove("growth");
        assertEquals(ApprenticeBalance.DEFAULT, parse(a, older).getOrThrow(), "a file from before the groups still loads");
    }

    @Test
    void skillMasteryRefusesBadNumbers() throws IOException {
        Codec<SkillMasteryBalance> s = SkillMasteryBalance.CODEC;
        assertRefused("skill_mastery", s, "a first step of 0", j -> j.addProperty("first_step_uses", 0));
        assertRefused("skill_mastery", s, "a fractional first step", j -> j.addProperty("first_step_uses", 99.5));
        assertRefused("skill_mastery", s, "steps that shrink", j -> j.addProperty("growth", 0.9));
        assertRefused("skill_mastery", s, "steps that outgrow an int", j -> j.addProperty("growth", 2.1));
    }

    @Test
    void theLegendTitleRefusesBadNumbers() throws IOException {
        Codec<LegendTitleBalance> l = LegendTitleBalance.CODEC;
        assertRefused("legend_title", l, "a chance over 1", j -> j.addProperty("resist_chance", 1.1));
        assertRefused("legend_title", l, "a chance that is no number", j -> j.addProperty("resist_chance", Double.NaN));
        assertRefused("legend_title", l, "no wait between saves", j -> j.addProperty("save_cooldown_seconds", 0));
        assertRefused("legend_title", l, "a fractional wait", j -> j.addProperty("save_cooldown_seconds", 0.5));
        assertRefused("legend_title", l, "a missing wait", j -> j.remove("save_cooldown_seconds"));
    }

    @Test
    void bestiaryRefusesBadNumbers() throws IOException {
        Codec<BestiaryBalance> b = BestiaryBalance.CODEC;
        assertRefused("bestiary", b, "no species needed", j -> j.addProperty("element_species", 0));
        assertRefused("bestiary", b, "too many species", j -> j.addProperty("element_species", 101));
        assertRefused("bestiary", b, "half a species", j -> j.addProperty("element_species", 7.5));
        assertRefused("bestiary", b, "a negative margin", j -> j.addProperty("even_min", -1));
        assertRefused("bestiary", b, "an even margin above the hard one", j -> j.addProperty("even_min", 7));
        assertRefused("bestiary", b, "an even share above the hard one", j -> j.addProperty("even_percent", 21));
        assertRefused("bestiary", b, "a share above 100", j -> j.addProperty("hard_percent", 101));
        assertRefused("bestiary", b, "a study of no time", j -> j.addProperty("study_ticks", 0));
        assertRefused("bestiary", b, "a study over a minute", j -> j.addProperty("study_ticks", 1201));
        assertRefused("bestiary", b, "a missing number", j -> j.remove("hard_min"));
    }

    @Test
    void trainingRefusesBadNumbers() throws IOException {
        Codec<TrainingBalance> t = TrainingBalance.CODEC;
        assertRefused("training_dummy", t, "a round with no time", j -> j.addProperty("round_seconds", 0));
        assertRefused("training_dummy", t, "a round over five minutes", j -> j.addProperty("round_seconds", TrainingBalance.MAX_ROUND_SECONDS + 1));
        assertRefused("training_dummy", t, "a fractional round", j -> j.addProperty("round_seconds", 1.5));
        assertRefused("training_dummy", t, "no rounds allowed", j -> j.addProperty("max_active_rounds", 0));
        assertRefused("training_dummy", t, "no profiles", j -> j.add("profiles", new com.google.gson.JsonArray()));
        assertRefused("training_dummy", t, "the same profile twice", j -> j.getAsJsonArray("profiles").add(j.getAsJsonArray("profiles").get(0)));
        assertRefused("training_dummy", t, "armor past the attribute's limit",
                j -> j.getAsJsonArray("profiles").get(1).getAsJsonObject().addProperty("armor", 31));
        assertRefused("training_dummy", t, "toughness past the attribute's limit",
                j -> j.getAsJsonArray("profiles").get(1).getAsJsonObject().addProperty("armor_toughness", 21));
        assertRefused("training_dummy", t, "an id that is not an id",
                j -> j.getAsJsonArray("profiles").get(0).getAsJsonObject().addProperty("id", "Not An Id"));
        assertRefused("training_dummy", t, "an element that is not an id",
                j -> j.getAsJsonArray("profiles").get(2).getAsJsonObject().addProperty("element", "Not An Id"));
    }

    @Test
    void surpriseHitRefusesBadNumbers() throws IOException {
        Codec<SurpriseHitBalance> c = SurpriseHitBalance.CODEC;
        assertRefused("surprise_hit", c, "a negative wait", j -> j.addProperty("repeat_seconds", -1));
        assertRefused("surprise_hit", c, "more than an hour", j -> j.addProperty("repeat_seconds", 3601));
        assertRefused("surprise_hit", c, "a fractional wait", j -> j.addProperty("repeat_seconds", 1.5));
        assertRefused("surprise_hit", c, "a missing number", j -> j.remove("repeat_seconds"));
    }

    @Test
    void dangerNoticeRefusesBadNumbersAndLoadsAnOverride() throws IOException {
        Codec<DangerNoticeBalance> c = DangerNoticeBalance.CODEC;
        assertRefused("danger_notice", c, "a negative margin", j -> j.addProperty("amber_min_levels", -1));
        assertRefused("danger_notice", c, "a fractional margin", j -> j.addProperty("red_min_levels", 6.5));
        assertRefused("danger_notice", c, "a red margin below the amber one", j -> j.addProperty("red_min_levels", 2));
        assertRefused("danger_notice", c, "a red percentage below the amber one", j -> j.addProperty("red_percent", 4));
        assertRefused("danger_notice", c, "more than a minute to enter", j -> j.addProperty("enter_seconds", 61));
        assertRefused("danger_notice", c, "a negative wait", j -> j.addProperty("repeat_seconds", -1));
        assertRefused("danger_notice", c, "a missing number", j -> j.remove("amber_percent"));

        JsonObject json = shipped("danger_notice");
        json.addProperty("enter_seconds", 10);
        json.addProperty("repeat_seconds", 60);
        assertEquals(new DangerNoticeBalance(3, 5, 6, 20, 10, 60), parse(c, json).getOrThrow());
    }

    @Test
    void theTroutsOddsGrowWithTheLevelUpToTheirLimit() {
        FishingBalance.RareFish trout = FishingBalance.DEFAULT.spottedTrout();
        double[][] approved = {{0, 0.01}, {25, 0.02}, {50, 0.03}, {75, 0.04}, {100, 0.05}, {1000, 0.05}, {-1, 0.01}};
        for (double[] point : approved) {
            assertEquals(point[1], trout.chance((int) point[0]), 1e-12, "level " + point[0]);
        }
        for (int level = 1; level <= 200; level++) {
            assertTrue(trout.chance(level) >= trout.chance(level - 1), "never worse at level " + level);
        }
    }

    @Test
    void masteriesRefuseBadNumbers() throws IOException {
        for (String field : new String[]{"cap_without_mastery", "masteries", "free_changes", "change_cost"}) {
            assertRefused("profession_mastery", MasteryBalance.CODEC, "a negative " + field, j -> j.addProperty(field, -1));
            assertRefused("profession_mastery", MasteryBalance.CODEC, "a fractional " + field, j -> j.addProperty(field, 1.5));
            assertRefused("profession_mastery", MasteryBalance.CODEC, "no " + field, j -> j.remove(field));
        }
        assertRefused("profession_mastery", MasteryBalance.CODEC, "a cap of 0", j -> j.addProperty("cap_without_mastery", 0));
    }

    @Test
    void fishingRefusesBadNumbers() throws IOException {
        Codec<FishingBalance> f = FishingBalance.CODEC;
        for (String share : new String[]{"base_chance", "chance_per_level", "max_chance"}) {
            assertRefused("fishing", f, "a negative " + share, j -> j.getAsJsonObject("spotted_trout").addProperty(share, -0.01));
            assertRefused("fishing", f, share + " over 1", j -> j.getAsJsonObject("spotted_trout").addProperty(share, 1.01));
            assertRefused("fishing", f, share + " that is no number", j -> j.getAsJsonObject("spotted_trout").addProperty(share, Double.NaN));
            assertRefused("fishing", f, "no " + share, j -> j.getAsJsonObject("spotted_trout").remove(share));
        }
        assertRefused("fishing", f, "a limit under the start", j -> j.getAsJsonObject("spotted_trout").addProperty("max_chance", 0.005));
        assertRefused("fishing", f, "a biome that is not a tag", j -> j.getAsJsonObject("spotted_trout").addProperty("biomes", "minecraft:river"));
        assertRefused("fishing", f, "food that feeds nothing", j -> j.getAsJsonObject("cooked_trout").addProperty("nutrition", 0));
        assertRefused("fishing", f, "food over the whole bar", j -> j.getAsJsonObject("cooked_trout").addProperty("nutrition", 21));
        assertRefused("fishing", f, "negative saturation", j -> j.getAsJsonObject("raw_trout").addProperty("saturation_modifier", -0.1));
        assertRefused("fishing", f, "an endless effect", j -> j.getAsJsonObject("cooked_trout").addProperty("water_breathing_seconds", 601));
    }

    /** The trial table at the edges of each level: the level, the rank (0 for none, then in order) and its chance. */
    private static final double[][] RANKS = {{-1, 0, 0}, {0, 0, 0}, {1, 1, 8}, {24, 1, 8}, {25, 2, 18}, {49, 2, 18}, {50, 3, 28}, {74, 3, 28}, {75, 3, 38},
            {99, 3, 38}, {100, 4, 45}, {1000, 4, 45}};

    /** How many of a thousand even rolls have the rank of {@code row}, after checking that none has another. */
    private static double share(double[] row, java.util.function.DoubleFunction<java.util.Optional<MaterialRank>> rank) {
        List<MaterialRank> found = java.util.stream.IntStream.range(0, 1000).mapToObj(i -> rank.apply((i + 0.5) / 1000)).flatMap(java.util.Optional::stream).toList();
        assertTrue(found.stream().allMatch(one -> one.ordinal() + 1 == row[1]), "only the rank of the milestone at level " + row[0]);
        return found.size() / 10.0;
    }

    /** The table, and what a perfect cut does to it: up to five points more, from the first level that has a chance. */
    @Test
    void plankRanksFollowTheLevelAndThePrecision() {
        WoodcuttingBalance.Quality quality = WoodcuttingBalance.DEFAULT.quality();
        for (double[] row : RANKS) {
            int level = (int) row[0];
            for (double precision : new double[]{0, 0.2, 0.6, 1, 50}) {
                double expected = row[2] == 0 ? 0 : row[2] + 5 * Math.min(1, precision);
                assertEquals(expected, share(row, roll -> quality.rank(level, precision, roll)), 1e-9, "level " + level + ", precision " + precision);
            }
        }
        var sure = new WoodcuttingBalance.Quality(20, List.of(new RankBand(1, MaterialRank.FINE, 95)));
        assertTrue(sure.rank(1, 1, 0.9999).isPresent() && sure.rank(0, 1, 0).isEmpty(), "certain at most, and none without a level");
    }

    @Test
    void woodcuttingRefusesBadNumbers() throws IOException {
        Codec<WoodcuttingBalance> w = WoodcuttingBalance.CODEC;
        assertRefused("woodcutting", w, "a negative chance", j -> band(j, 1).addProperty("chance", -8));
        assertRefused("woodcutting", w, "a chance over certain", j -> band(j, 4).addProperty("chance", 101));
        assertRefused("woodcutting", w, "a chance that is no number", j -> band(j, 0).addProperty("chance", Double.NaN));
        assertRefused("woodcutting", w, "a chance at level 0", j -> band(j, 0).addProperty("level", 0));
        assertRefused("woodcutting", w, "levels out of order", j -> band(j, 2).addProperty("level", 1));
        assertRefused("woodcutting", w, "a rank that does not exist", j -> band(j, 0).addProperty("rank", "epic"));
        assertRefused("woodcutting", w, "a level with a lower rank than the one before", j -> band(j, 4).addProperty("rank", "select"));
        assertRefused("woodcutting", w, "a level with worse odds than the one before", j -> band(j, 4).addProperty("chance", 37));
        assertRefused("woodcutting", w, "no bands", j -> j.getAsJsonObject("quality").remove("bands"));
        assertRefused("woodcutting", w, "a negative precision bonus", j -> j.getAsJsonObject("quality").addProperty("precision_bonus", -1));
        assertRefused("woodcutting", w, "a precision bonus over 20", j -> j.getAsJsonObject("quality").addProperty("precision_bonus", 21));
        assertRefused("woodcutting", w, "no strikes", j -> j.getAsJsonObject("cutting").addProperty("strikes", 0));
        assertRefused("woodcutting", w, "a mark outside its turn", j -> j.getAsJsonObject("cutting").addProperty("hit_at", 40));
        assertRefused("woodcutting", w, "a turn that opens after the mark", j -> j.getAsJsonObject("cutting").addProperty("opens_at", 26));
        assertRefused("woodcutting", w, "a good zone inside the perfect one", j -> j.getAsJsonObject("cutting").addProperty("good_ticks", 3));
        assertRefused("woodcutting", w, "making up for too much lag", j -> j.getAsJsonObject("cutting").addProperty("max_delay_ticks", 21));
        assertRefused("woodcutting", w, "no cuts at all", j -> j.getAsJsonObject("cutting").addProperty("max_active_cuts", 0));
        assertRefused("woodcutting", w, "planks that make the forge worse", j -> j.getAsJsonObject("forge_skill").addProperty("fine", -1));
        assertRefused("woodcutting", w, "a rank with no points", j -> j.getAsJsonObject("forge_skill").remove("select"));
        assertRefused("woodcutting", w, "a rank worth less than the one before", j -> j.getAsJsonObject("forge_skill").addProperty("masterwork", 5));
        assertRefused("woodcutting", w, "a wood that is no id", j -> j.getAsJsonObject("woods").addProperty("Oak Log", "minecraft:oak_planks"));
    }

    @Test
    void potatoRanksFollowTheEarnedLevel() {
        for (double[] row : RANKS) {
            assertEquals(row[2], share(row, roll -> FarmingBalance.DEFAULT.potato().rank((int) row[0], roll)), 1e-9, "level " + row[0]);
        }
    }

    @Test
    void farmingRefusesBadNumbers() throws IOException {
        Codec<FarmingBalance> f = FarmingBalance.CODEC;
        assertRefused("farming", f, "a chance that is no number", j -> potatoBand(j, 1).addProperty("chance", Double.NaN));
        assertRefused("farming", f, "a chance at level 0", j -> potatoBand(j, 0).addProperty("level", 0));
        assertRefused("farming", f, "levels out of order", j -> potatoBand(j, 2).addProperty("level", 1));
        assertRefused("farming", f, "a level with worse odds than the one before", j -> potatoBand(j, 2).addProperty("chance", 5));
        assertRefused("farming", f, "no bands", j -> j.getAsJsonObject("potato").remove("bands"));
        for (double bad : new double[]{-0.1, 1.01, Double.NaN}) {
            assertRefused("farming", f, "extra saturation of " + bad, j -> j.getAsJsonObject("potato").getAsJsonObject("baked_extra_saturation").addProperty("masterwork", bad));
        }
        assertRefused("farming", f, "no extra saturation", j -> j.getAsJsonObject("potato").remove("baked_extra_saturation"));
        assertRefused("farming", f, "no potato", j -> j.remove("potato"));
        assertRefused("farming", f, "a negative rest", j -> j.addProperty("ranked_harvest_cue_rest_seconds", -1));
        for (String time : new String[]{"night_vision_seconds", "bitter_night_vision_seconds", "steep_seconds", "point_seconds"}) {
            for (Number bad : new Number[]{0, -5, 2.5, 3601, Double.NaN}) {
                assertRefused("farming", f, time + " of " + bad, j -> j.getAsJsonObject("mountain_thyme_infusion").addProperty(time, bad));
            }
            assertRefused("farming", f, "no " + time, j -> j.getAsJsonObject("mountain_thyme_infusion").remove(time));
        }
        assertRefused("farming", f, "a bitter infusion better than a good one",
                j -> j.getAsJsonObject("mountain_thyme_infusion").addProperty("bitter_night_vision_seconds", 31));
        JsonObject longer = shipped("farming");
        longer.getAsJsonObject("mountain_thyme_infusion").addProperty("night_vision_seconds", 45);
        assertEquals(45, parse(f, longer).getOrThrow().infusion().nightVisionSeconds(), "an override loads");
        JsonObject older = shipped("farming");
        older.remove("ranked_harvest_cue_rest_seconds");
        older.remove("mountain_thyme_infusion");
        assertEquals(FarmingBalance.DEFAULT, parse(f, older).getOrThrow(), "a file from before the sound and the infusion still loads");
    }

    private static JsonObject potatoBand(JsonObject json, int index) {
        return json.getAsJsonObject("potato").getAsJsonArray("bands").get(index).getAsJsonObject();
    }

    @Test
    void stewRanksFollowTheLevelThePotatoAndThePrecision() {
        CookingBalance.Quality quality = CookingBalance.DEFAULT.quality();
        double[] potatoes = {0, 2.5, 5, 7.5, 10};
        for (double[] row : RANKS) {
            int level = (int) row[0];
            for (int potato = 0; potato < potatoes.length; potato++) {
                MaterialRank rank = potato == 0 ? null : MaterialRank.values()[potato - 1];
                for (double precision : new double[]{0, 0.2, 0.6, 1, 50}) {
                    double expected = row[2] == 0 ? 0 : row[2] + potatoes[potato] + 10 * Math.min(1, precision);
                    assertEquals(expected, quality.chance(level, rank, precision), 1e-9, "level " + level + ", potato " + potato + ", precision " + precision);
                    assertEquals(expected, share(row, roll -> quality.rank(level, rank, precision, roll)), 0.1, "the rolls agree");
                    assertTrue(expected <= 65, "never above 65");
                }
            }
        }
        assertEquals(65, quality.chance(100, MaterialRank.MASTERWORK, 1), 1e-9, "the most there is");
        var limited = new CookingBalance.Quality(50, quality.potatoBonus(), 65, quality.bands());
        assertEquals(65, limited.chance(75, MaterialRank.MASTERWORK, 1), 1e-9, "the limit holds with bigger bonuses");
        assertTrue(limited.rank(75, MaterialRank.MASTERWORK, 1, 0.6499).isPresent() && limited.rank(75, MaterialRank.MASTERWORK, 1, 0.65).isEmpty());
        assertEquals(0, limited.chance(0, MaterialRank.MASTERWORK, 1), "and level 0 has none");
    }

    @Test
    void cookingRefusesBadNumbers() throws IOException {
        Codec<CookingBalance> c = CookingBalance.CODEC;
        String stew = "fish_and_vegetable_stew";
        assertRefused("cooking", c, "a potato in the list", j -> j.getAsJsonObject(stew).getAsJsonObject("ingredients").addProperty("minecraft:potato", 1));
        assertRefused("cooking", c, "none of an ingredient", j -> j.getAsJsonObject(stew).getAsJsonObject("ingredients").addProperty("minecraft:salmon", 0));
        assertRefused("cooking", c, "no food", j -> j.getAsJsonObject(stew).remove("food"));
        assertRefused("cooking", c, "no healing time", j -> j.getAsJsonObject(stew).remove("recovery"));
        assertRefused("cooking", c, "an ordinary stew that heals for longer than a ranked one", j -> j.getAsJsonObject(stew).getAsJsonObject("recovery").addProperty("ordinary_ticks", 151));
        assertRefused("cooking", c, "a better stew that heals for less", j -> j.getAsJsonObject(stew).getAsJsonObject("recovery").getAsJsonObject("ranked_ticks").addProperty("masterwork", 249));
        assertRefused("cooking", c, "a pot that takes no time", j -> j.addProperty("automatic_ticks", 0));
        for (double bad : new double[]{0, -1, 11, Double.NaN}) {
            assertRefused("cooking", c, "a heat step of " + bad, j -> j.getAsJsonObject("by_hand").addProperty("heat_step", bad));
        }
        assertRefused("cooking", c, "a band upside down", j -> j.getAsJsonObject("by_hand").addProperty("heat_from", 80));
        assertRefused("cooking", c, "ready before it opens", j -> j.getAsJsonObject("by_hand").addProperty("ready_from", 200));
        assertRefused("cooking", c, "an end before it is late", j -> j.getAsJsonObject("by_hand").addProperty("ends_at", 260));
        assertRefused("cooking", c, "a heat that never counts", j -> j.getAsJsonObject("by_hand").addProperty("heat_counts_at", 200));
        assertRefused("cooking", c, "a negative precision bonus", j -> j.getAsJsonObject("quality").addProperty("precision_bonus", -1));
        assertRefused("cooking", c, "a limit under the odds of the last level", j -> j.getAsJsonObject("quality").addProperty("max_chance", 44));
        assertRefused("cooking", c, "a limit over 100", j -> j.getAsJsonObject("quality").addProperty("max_chance", 101));
        assertRefused("cooking", c, "a better potato worth less", j -> j.getAsJsonObject("quality").getAsJsonObject("potato_bonus").addProperty("masterwork", 1));
        assertRefused("cooking", c, "a rank with no bonus", j -> j.getAsJsonObject("quality").getAsJsonObject("potato_bonus").remove("fine"));
    }

    @Test
    void tailoringRefusesBadNumbers() throws IOException {
        Codec<TailoringBalance> t = TailoringBalance.CODEC;
        assertRefused("tailoring", t, "negative armor", j -> j.getAsJsonObject("cloth_tunic").addProperty("armor", -1));
        assertRefused("tailoring", t, "more armor than the bar holds", j -> j.getAsJsonObject("cloth_tunic").addProperty("armor", 31));
        assertRefused("tailoring", t, "half a point of armor", j -> j.getAsJsonObject("cloth_tunic").addProperty("armor", 1.5));
        assertRefused("tailoring", t, "a garment that breaks at once", j -> j.getAsJsonObject("cloth_tunic").addProperty("durability", 0));
        assertRefused("tailoring", t, "negative enchantability", j -> j.getAsJsonObject("cloth_tunic").addProperty("enchantability", -1));
        assertRefused("tailoring", t, "no tunic", j -> j.remove("cloth_tunic"));
    }

    @Test
    void theBagRefusesBadSizes() throws IOException {
        Codec<MaterialsBagBalance> b = MaterialsBagBalance.CODEC;
        assertRefused("materials_bag", b, "no rows", j -> j.addProperty("rows", 0));
        assertRefused("materials_bag", b, "more rows than a window shows", j -> j.addProperty("rows", 7));
        assertRefused("materials_bag", b, "half a row", j -> j.addProperty("rows", 1.5));
        assertRefused("materials_bag", b, "no size", j -> j.remove("rows"));
    }

    private static JsonObject band(JsonObject woodcutting, int index) {
        return woodcutting.getAsJsonObject("quality").getAsJsonArray("bands").get(index).getAsJsonObject();
    }

    @Test
    void coreRefusesBadNumbers() throws IOException {
        Codec<Balance> p = Balance.CODEC;
        assertRefused("progression", p, "more than 100 points per level", j -> j.addProperty("stat_points_per_level", 101));
        assertRefused("progression", p, "negative points per level", j -> j.addProperty("stat_points_per_level", -1));
        assertRefused("progression", p, "fractional points per level", j -> j.addProperty("stat_points_per_level", 10.5));
        assertRefused("progression", p, "a kill XP multiplier above 100", j -> j.addProperty("kill_xp_multiplier", 100.5));
        assertRefused("progression", p, "a negative XP per attack damage", j -> j.addProperty("kill_xp_per_attack_damage", -0.1));
        assertRefused("progression", p, "a negative XP per armor", j -> j.addProperty("kill_xp_per_armor", -1));
        assertRefused("progression", p, "a spawner multiplier above 1", j -> j.addProperty("spawner_xp_multiplier", 1.01));
        assertRefused("progression", p, "an XP base of 0", j -> j.addProperty("xp_base", 0));
        assertRefused("progression", p, "a fractional XP base", j -> j.addProperty("xp_base", 50.5));
        assertRefused("progression", p, "XP per level above 100000", j -> j.addProperty("xp_per_level", 100_001));
        assertRefused("progression", p, "a base mana above 10000", j -> j.addProperty("base_mana", 10_001));
        assertRefused("progression", p, "a negative mana per intelligence", j -> j.addProperty("mana_per_intelligence", -2.5));
        assertRefused("progression", p, "a base regen above 1000", j -> j.addProperty("base_mana_regen", 1_000.5));
        assertRefused("progression", p, "a regen per intelligence above 100", j -> j.addProperty("mana_regen_per_intelligence", 101));
        assertRefused("progression", p, "more than 100 starting points", j -> j.addProperty("starting_stat_points", 101));
        assertRefused("progression", p, "fractional starting points", j -> j.addProperty("starting_stat_points", 2.5));
        assertRefused("progression", p, "a combat wait above 60 seconds", j -> j.addProperty("branch_change_combat_seconds", 61));
        assertRefused("progression", p, "a negative combat wait", j -> j.addProperty("branch_change_combat_seconds", -1));
        assertRefused("progression", p, "a fractional combat wait", j -> j.addProperty("branch_change_combat_seconds", 2.5));
        // Just over a limit, but equal to it once rounded to a float: refused as the old config refused it.
        assertRefused("progression", p, "a base mana just above 10000", j -> j.addProperty("base_mana", 10_000.0001));
        assertRefused("progression", p, "mana per intelligence just above 1000", j -> j.addProperty("mana_per_intelligence", 1_000.00001));
        assertRefused("progression", p, "a base regen just above 1000", j -> j.addProperty("base_mana_regen", 1_000.00001));
        assertRefused("progression", p, "a regen per intelligence just above 100", j -> j.addProperty("mana_regen_per_intelligence", 100.000001));
        assertRefused("progression", p, "a missing value", j -> j.remove("xp_base"));
        assertRefused("passive_xp", PassiveXpBalance.CODEC, "a negative level", j -> j.addProperty("full_xp_until_level", -1));
        assertRefused("passive_xp", PassiveXpBalance.CODEC, "a level 0 for 1 XP", j -> j.addProperty("one_xp_from_level", 0));
        assertRefused("passive_xp", PassiveXpBalance.CODEC, "a level beyond the limit", j -> j.addProperty("one_xp_from_level", PassiveXpBalance.MAX_LEVEL + 1));
        assertRefused("passive_xp", PassiveXpBalance.CODEC, "a fractional level", j -> j.addProperty("full_xp_until_level", 10.5));
        assertRefused("form_xp", FormXpBalance.CODEC, "a negative weight", j -> j.addProperty("healing_weight", -0.25));
        assertRefused("form_xp", FormXpBalance.CODEC, "a weight above the limit", j -> j.addProperty("control_weight", FormXpBalance.MAX_WEIGHT + 0.5));
        assertRefused("form_xp", FormXpBalance.CODEC, "a missing weight", j -> j.remove("protection_weight"));
        assertRefused("form_xp", FormXpBalance.CODEC, "a text", j -> j.addProperty("healing_weight", "more"));
        assertRefused("skill_cast", SkillBalance.CODEC, "a pause above the limit", j -> j.addProperty("global_cooldown_ticks", SkillBalance.MAX_TICKS + 1));
        assertRefused("skill_cast", SkillBalance.CODEC, "a negative pause", j -> j.addProperty("global_cooldown_ticks", -1));
        assertRefused("skill_cast", SkillBalance.CODEC, "a fractional pause", j -> j.addProperty("global_cooldown_ticks", 10.5));
    }

    @Test
    void coreAcceptsTheEdgesOfItsRanges() throws IOException {
        JsonObject json = shipped("progression");
        json.addProperty("stat_points_per_level", 0);
        json.addProperty("spawner_xp_multiplier", 1);
        json.addProperty("xp_base", 1);
        json.addProperty("base_mana", 0);
        Balance edges = parse(Balance.CODEC, json).getOrThrow();
        assertEquals(0, edges.statPointsPerLevel());
        assertEquals(1.0, edges.spawnerXpMultiplier());
        JsonObject oneStep = shipped("passive_xp");
        oneStep.addProperty("one_xp_from_level", 5); // not above full_xp_until_level: a single step, as before
        assertEquals(5, parse(PassiveXpBalance.CODEC, oneStep).getOrThrow().oneXpFromLevel());
    }

    @Test
    void outsideRefusesBadZonesAndNumbers() throws IOException {
        Codec<OutsideBalance> c = OutsideBalance.CODEC;
        assertRefused("outside", c, "a loot share above 1", j -> j.getAsJsonObject("rewards").getAsJsonObject("end").addProperty("loot", 1.1));
        assertRefused("outside", c, "a negative XP share", j -> j.getAsJsonObject("rewards").getAsJsonObject("nether").addProperty("xp", -0.1));
        assertRefused("outside", c, "no End rewards", j -> j.getAsJsonObject("rewards").remove("end"));
        assertRefused("outside", c, "a negative cap", j -> j.addProperty("starter_cap_above_player", -1));
        assertRefused("outside", c, "a fractional cap", j -> j.addProperty("starter_cap_above_player", 2.5));
        assertRefused("outside", c, "a Nether range upside down", j -> j.getAsJsonObject("nether").addProperty("min_level", 31));
        assertRefused("outside", c, "an End range from level 0", j -> j.getAsJsonObject("end").addProperty("min_level", 0));
        assertRefused("outside", c, "no overworld band", j -> j.add("overworld", new com.google.gson.JsonArray()));
        assertRefused("outside", c, "a first band away from spawn", j -> j.getAsJsonArray("overworld").get(0).getAsJsonObject().addProperty("from_blocks", 10));
        assertRefused("outside", c, "bands out of order", j -> j.getAsJsonArray("overworld").get(2).getAsJsonObject().addProperty("from_blocks", 500));
        assertRefused("outside", c, "a band upside down", j -> j.getAsJsonArray("overworld").get(1).getAsJsonObject().addProperty("max_level", 4));
        assertRefused("outside", c, "a missing Nether", j -> j.remove("nether"));
    }

    @Test
    void covadongaRefusesBadNumbers() throws IOException {
        Codec<CovadongaBalance> c = CovadongaBalance.CODEC;
        assertRefused("covadonga", c, "a negative pause", j -> j.addProperty("walk_pause_seconds", -1));
        assertRefused("covadonga", c, "a walk too short", j -> j.addProperty("walk_max_seconds", CovadongaBalance.MIN_WALK - 1));
        assertRefused("covadonga", c, "a leash too short", j -> j.addProperty("walk_leash_blocks", CovadongaBalance.MIN_LEASH - 1));
        assertRefused("covadonga", c, "no speed", j -> j.addProperty("walk_speed", 0));
        assertRefused("covadonga", c, "a fixture radius beyond the limit",
                j -> j.addProperty("fixture_radius_blocks", CovadongaBalance.MAX_FIXTURE_RADIUS + 1));
        assertRefused("covadonga", c, "a missing pause", j -> j.remove("walk_pause_seconds"));
        assertRefused("covadonga", c, "a negative board margin", j -> j.addProperty("board_margin_blocks", -1));
        assertRefused("covadonga", c, "a board margin beyond the limit", j -> j.addProperty("board_margin_blocks", CovadongaBalance.MAX_BOARD_MARGIN + 1));
        assertRefused("covadonga", c, "no stuck timings", j -> j.remove("stuck"));
        assertRefused("covadonga", c, "a recalculation at 0 s", j -> j.getAsJsonObject("stuck").addProperty("recalculate_seconds", 0));
        assertRefused("covadonga", c, "an alternative before the recalculation",
                j -> j.getAsJsonObject("stuck").addProperty("alternative_seconds", 2));
        assertRefused("covadonga", c, "a skip before the alternative", j -> j.getAsJsonObject("stuck").addProperty("skip_seconds", 6));
        assertRefused("covadonga", c, "a skip beyond the limit",
                j -> j.getAsJsonObject("stuck").addProperty("skip_seconds", CovadongaBalance.Stuck.MAX_SECONDS + 1));
        assertRefused("covadonga", c, "no posting timings", j -> j.remove("posting"));
        assertRefused("covadonga", c, "a posting animation too long",
                j -> j.getAsJsonObject("posting").addProperty("animation_seconds", CovadongaBalance.Posting.MAX_ANIMATION + 1));
        assertRefused("covadonga", c, "a posting fallback too short",
                j -> j.getAsJsonObject("posting").addProperty("fallback_seconds", CovadongaBalance.Posting.MIN_FALLBACK - 1));
        assertRefused("covadonga", c, "a posting fallback too long",
                j -> j.getAsJsonObject("posting").addProperty("fallback_seconds", CovadongaBalance.Posting.MAX_FALLBACK + 1));
        assertRefused("covadonga", c, "no explorer trail", j -> j.remove("explorer"));
        assertRefused("covadonga", c, "a notice radius too short",
                j -> j.getAsJsonObject("explorer").addProperty("notice_radius_blocks", CovadongaBalance.Explorer.MIN_RADIUS - 1));
        assertRefused("covadonga", c, "a call radius beyond the limit",
                j -> j.getAsJsonObject("explorer").addProperty("call_radius_blocks", CovadongaBalance.Explorer.MAX_RADIUS + 1));
        assertRefused("covadonga", c, "a clearing too small",
                j -> j.getAsJsonObject("explorer").addProperty("clearing_radius_blocks", CovadongaBalance.Explorer.MIN_CLEARING - 1));
        assertRefused("covadonga", c, "a leash inside the clearing", j -> j.getAsJsonObject("explorer").addProperty("leash_blocks", 12.0));
        assertRefused("covadonga", c, "no time to count as clear", j -> j.getAsJsonObject("explorer").addProperty("clear_seconds", 0));
        assertRefused("covadonga", c, "a quiet time too short",
                j -> j.getAsJsonObject("explorer").addProperty("respawn_quiet_seconds", CovadongaBalance.Explorer.MIN_QUIET - 1));
        assertRefused("covadonga", c, "howls too often",
                j -> j.getAsJsonObject("explorer").addProperty("howl_interval_seconds", CovadongaBalance.Explorer.MIN_HOWL - 1));
        assertEquals(60, CovadongaBalance.DEFAULT.explorer().clearTicks());
        assertEquals(12_000L, CovadongaBalance.DEFAULT.explorer().respawnQuietTicks());
        CovadongaBalance.Stuck stuck = CovadongaBalance.DEFAULT.stuck();
        assertEquals(CovadongaBalance.Step.NONE, stuck.step(59));
        assertEquals(CovadongaBalance.Step.RECALCULATE, stuck.step(60));
        assertEquals(CovadongaBalance.Step.ALTERNATIVE, stuck.step(120));
        assertEquals(CovadongaBalance.Step.SKIP, stuck.step(200));
        assertEquals(CovadongaBalance.Step.NONE, stuck.step(201));
        assertEquals(80, CovadongaBalance.DEFAULT.walkPauseTicks());
        assertEquals(4800, CovadongaBalance.DEFAULT.walkMaxTicks());
    }

    @Test
    void altamiraRefusesBadNumbersAndPlacesTheKeeperAboveThePlayer() throws IOException {
        Codec<AltamiraBalance> c = AltamiraBalance.CODEC;
        assertRefused("altamira", c, "a health multiplier below 1", j -> j.addProperty("health_multiplier", 0.5));
        assertRefused("altamira", c, "a negative level gap", j -> j.addProperty("levels_above_player", -1));
        assertRefused("altamira", c, "a burst too often", j -> j.addProperty("burst_interval_seconds", AltamiraBalance.MIN_INTERVAL - 1));
        assertRefused("altamira", c, "a burst of no radius", j -> j.addProperty("burst_radius", 0));
        assertRefused("altamira", c, "a radius beyond the limit", j -> j.addProperty("burst_radius", AltamiraBalance.MAX_RADIUS + 1));
        assertRefused("altamira", c, "negative damage", j -> j.addProperty("burst_damage", -1));
        assertRefused("altamira", c, "a slowness beyond the limit", j -> j.addProperty("burst_slow_amplifier", AltamiraBalance.MAX_SLOW_AMPLIFIER + 1));
        assertRefused("altamira", c, "a missing radius", j -> j.remove("burst_radius"));
        AltamiraBalance shipped = AltamiraBalance.DEFAULT;
        assertEquals(1 + shipped.levelsAbovePlayer(), shipped.keeperLevel(1));
        assertEquals(Math.max(1, shipped.levelsAbovePlayer()), shipped.keeperLevel(0), "with no player near");
        assertEquals(30 + shipped.levelsAbovePlayer(), shipped.keeperLevel(30));
    }

    @Test
    void mobRefusesBadNumbers() throws IOException {
        Codec<MobBalance> c = MobBalance.CODEC;
        assertRefused("mob", c, "a fractional level spread", j -> j.addProperty("level_spread", 2.5));
        assertRefused("mob", c, "a level spread above 100", j -> j.addProperty("level_spread", 101));
        assertRefused("mob", c, "an elite chance above 1", j -> j.addProperty("elite_chance", 1.1));
        assertRefused("mob", c, "an elite XP multiplier below 1", j -> j.addProperty("elite_xp_multiplier", 0.5));
        assertRefused("mob", c, "a drop decay below 0.5", j -> j.addProperty("elite_drop_decay", 0.4));
        assertRefused("mob", c, "an NPC level of 0", j -> j.addProperty("mencia_level", 0));
        assertRefused("mob", c, "a fractional NPC level", j -> j.addProperty("smith_level", 15.5));
        assertRefused("mob", c, "a missing number", j -> j.remove("health_per_level"));
    }

    @Test
    void stunShieldApprenticeAndStoryRefuseBadNumbers() throws IOException {
        assertRefused("shield", ShieldBalance.CODEC, "a delay below 0", j -> j.addProperty("raise_ticks", -1));
        assertRefused("shield", ShieldBalance.CODEC, "a delay over the vanilla one", j -> j.addProperty("raise_ticks", 6));
        assertRefused("stun", StunBalance.CODEC, "a life fraction below 0.01", j -> j.addProperty("life_fraction", 0.005));
        assertRefused("stun", StunBalance.CODEC, "a stun over a minute", j -> j.addProperty("duration_seconds", StunBalance.MAX_SECONDS + 1));
        assertRefused("stun", StunBalance.CODEC, "a fractional immunity", j -> j.addProperty("immunity_seconds", 10.5));
        Codec<ApprenticeBalance> a = ApprenticeBalance.CODEC;
        assertRefused("apprentice", a, "a free wage", j -> j.addProperty("daily_wage", 0));
        assertRefused("apprentice", a, "a fractional contract price", j -> j.addProperty("contract_price", 21.5));
        assertRefused("apprentice", a, "a fastest piece slower than the slowest (no longer swapped)", j -> {
            j.addProperty("slowest_seconds_per_piece", 10);
            j.addProperty("fastest_seconds_per_piece", 30);
        });
        assertRefused("apprentice", a, "grade chances that pass 1 (no longer cut)", j -> {
            j.addProperty("named_chance", 0.6);
            j.addProperty("semi_named_chance", 0.5);
        });
        Codec<ContestBalance> c = ContestBalance.CODEC;
        assertRefused("story", c, "a contest of 0 minutes", j -> j.addProperty("contest_minutes", 0));
        assertRefused("story", c, "a score above the top", j -> j.addProperty("rival_max_score", ContestBalance.MAX_SCORE + 1));
        assertRefused("story", c, "a minimum score above the maximum (no longer swapped)", j -> {
            j.addProperty("rival_min_score", 300);
            j.addProperty("rival_max_score", 150);
        });
        assertRefused("story", c, "a missing score", j -> j.remove("rival_max_score"));
    }


    @Test
    void enhancementRefusesBadNumbersAndAMissingRank() throws IOException {
        Codec<EnhanceBalance> c = EnhanceBalance.CODEC;
        assertRefused("enhancement", c, "a chance above 1", j -> j.addProperty("base_chance", 1.5));
        assertRefused("enhancement", c, "a negative minimum chance", j -> j.addProperty("min_chance", -0.1));
        assertRefused("enhancement", c, "a fractional level loss", j -> j.addProperty("normal_stone_fail_loss", 2.5));
        assertRefused("enhancement", c, "a level loss above the top level", j -> j.addProperty("normal_stone_fail_loss", 11));
        assertRefused("enhancement", c, "a high bonus from level 0", j -> j.addProperty("bonus_high_from_level", 0));
        assertRefused("enhancement", c, "a missing rank", j -> j.getAsJsonObject("chance_factors").remove("ancestral"));
        assertRefused("enhancement", c, "an unknown rank", j -> j.getAsJsonObject("chance_factors").addProperty("divine", 0.5));
        assertRefused("enhancement", c, "a minimum gain above the maximum", j -> {
            j.addProperty("ancient_scroll_min_gain", 3);
            j.addProperty("ancient_scroll_max_gain", 2);
        });
        assertRefused("enhancement", c, "a missing field", j -> j.remove("chance_per_dexterity"));
    }

    @Test
    void rarityRefusesBadNumbers() throws IOException {
        Codec<RarityBalance> c = RarityBalance.CODEC;
        assertRefused("rarity", c, "a negative weight", j -> j.getAsJsonObject("weight").addProperty("rare", -1));
        assertRefused("rarity", c, "all weights at 0", j -> {
            for (String r : new String[]{"common", "rare", "epic", "exceptional", "unique", "legendary", "ancestral", "mythic"}) {
                j.getAsJsonObject("weight").addProperty(r, 0);
            }
        });
        assertRefused("rarity", c, "a rating without a weight", j -> j.getAsJsonObject("weight").remove("mythic"));
        assertRefused("rarity", c, "a rating without an attack bonus", j -> j.getAsJsonObject("attack_bonus").remove("exceptional"));
        assertRefused("rarity", c, "a rating without an option count", j -> j.getAsJsonObject("option_count").remove("common"));
        assertRefused("rarity", c, "a rating without a hammer bonus", j -> j.getAsJsonObject("hammer_bonus").remove("unique"));
        assertRefused("rarity", c, "an unknown rating", j -> j.getAsJsonObject("weight").addProperty("divine", 1));
        assertRefused("rarity", c, "a negative attack bonus", j -> j.getAsJsonObject("attack_bonus").addProperty("rare", -1));
        assertRefused("rarity", c, "a fractional option count", j -> j.getAsJsonObject("option_count").addProperty("rare", 1.5));
        assertRefused("rarity", c, "too many options", j -> j.getAsJsonObject("option_count").addProperty("mythic", 6));
        assertRefused("rarity", c, "a negative hammer bonus", j -> j.getAsJsonObject("hammer_bonus").addProperty("epic", -2));
        assertRefused("rarity", c, "a skill scale below 1", j -> j.addProperty("skill_scale", 0.5));
        assertRefused("rarity", c, "a fractional pity start", j -> j.addProperty("pity_start", 30.5));
        assertRefused("rarity", c, "a pity start out of range", j -> j.addProperty("pity_start", 10_001));
        assertRefused("rarity", c, "a pity switch that is not true or false", j -> j.addProperty("pity_enabled", "yes"));
        assertRefused("rarity", c, "a pity cap out of range", j -> j.addProperty("pity_cap", 10_001));
    }

    @Test
    void bowRarityRefusesBadNumbers() throws IOException {
        Codec<BowRarityBalance> c = BowRarityBalance.CODEC;
        assertRefused("bow_rarity", c, "a negative arrow damage", j -> j.getAsJsonObject("arrow_damage").addProperty("rare", -1));
        assertRefused("bow_rarity", c, "a rating without arrow damage", j -> j.getAsJsonObject("arrow_damage").remove("mythic"));
        assertRefused("bow_rarity", c, "a fractional option count", j -> j.getAsJsonObject("option_count").addProperty("unique", 1.5));
        assertRefused("bow_rarity", c, "too many options", j -> j.getAsJsonObject("option_count").addProperty("mythic", 6));
    }

    @Test
    void swordRarityRefusesBadNumbers() throws IOException {
        Codec<SwordRarityBalance> c = SwordRarityBalance.CODEC;
        assertRefused("sword_rarity", c, "a negative attack bonus", j -> j.getAsJsonObject("attack_bonus").addProperty("rare", -1));
        assertRefused("sword_rarity", c, "a rating without an attack bonus", j -> j.getAsJsonObject("attack_bonus").remove("mythic"));
        assertRefused("sword_rarity", c, "a fractional option count", j -> j.getAsJsonObject("option_count").addProperty("unique", 1.5));
        assertRefused("sword_rarity", c, "too many options", j -> j.getAsJsonObject("option_count").addProperty("mythic", 6));
    }

    @Test
    void equipLevelRefusesBadLevelsAndIds() throws IOException {
        Codec<EquipLevelBalance> c = EquipLevelBalance.CODEC;
        assertRefused("equip_level", c, "a material level of 0", j -> j.getAsJsonObject("material_level").addProperty("iron", 0));
        assertRefused("equip_level", c, "a level above the top", j -> j.addProperty("other_material_level", 501));
        assertRefused("equip_level", c, "a fractional level", j -> j.getAsJsonObject("rating_extra").addProperty("rare", 2.5));
        assertRefused("equip_level", c, "a missing rank", j -> j.getAsJsonObject("rating_extra").remove("epic"));
        assertRefused("equip_level", c, "an invalid item id", j -> j.getAsJsonObject("item_level").addProperty("Mitofus:Bad Sword", 8));
        assertRefused("equip_level", c, "an invalid material name", j -> j.getAsJsonObject("material_level").addProperty("Iron Ore", 5));
        // A material not in the map still uses other_material_level, so a new one can be added freely.
        JsonObject json = shipped("equip_level");
        json.getAsJsonObject("material_level").addProperty("copper", 4);
        EquipLevelBalance parsed = parse(c, json).getOrThrow();
        assertEquals(4, parsed.materialLevel().get("copper"));
        assertEquals(5, parsed.otherMaterialLevel());
    }

    @Test
    void appraisalRefusesBadNumbers() throws IOException {
        Codec<AppraisalBalance> c = AppraisalBalance.CODEC;
        assertRefused("appraisal", c, "a minimum above the maximum (no longer swapped)", j -> {
            j.addProperty("min_data", 10);
            j.addProperty("max_data", 6);
        });
        assertRefused("appraisal", c, "no data at all", j -> j.addProperty("min_data", 0));
        assertRefused("appraisal", c, "more data than a piece has", j -> j.addProperty("max_data", 65));
        assertRefused("appraisal", c, "a fractional cooldown", j -> j.addProperty("eye_cooldown_ticks", 20.5));
        assertRefused("appraisal", c, "a cooldown over a minute", j -> j.addProperty("eye_cooldown_ticks", 1201));
    }

    @Test
    void tradeRefusesNumbersOutOfRange() throws IOException {
        assertRefused("trade", TradeBalance.CODEC, "a price of 0", j -> j.getAsJsonObject("base_price").addProperty("rare", 0));
        assertRefused("trade", TradeBalance.CODEC, "a price above a million", j -> j.getAsJsonObject("base_price").addProperty("rare", 1_000_001));
        assertRefused("trade", TradeBalance.CODEC, "a missing rating", j -> j.getAsJsonObject("base_price").remove("ancestral"));
        assertRefused("trade", TradeBalance.CODEC, "a material multiplier above 100", j -> j.getAsJsonObject("material_multiplier").addProperty("iron", 100.5));
        assertRefused("trade", TradeBalance.CODEC, "an item multiplier below 0", j -> j.getAsJsonObject("item_multiplier").addProperty("mitofus:wolfram_sword", -1));
        assertRefused("trade", TradeBalance.CODEC, "a share above 1", j -> j.addProperty("sell_share", 1.5));
        assertRefused("trade", TradeBalance.CODEC, "a saturation floor above 1", j -> j.addProperty("saturation_floor", 1.1));
        assertRefused("trade", TradeBalance.CODEC, "a bonus above 10", j -> j.addProperty("level_bonus", 10.5));
        assertRefused("trade", TradeBalance.CODEC, "a margin above 1000", j -> j.addProperty("impossible_margin", 1001));
        assertRefused("trade", TradeBalance.CODEC, "a pressure cap of 0", j -> j.addProperty("pressure_cap", 0));
        assertRefused("trade", TradeBalance.CODEC, "a sale limit below 21", j -> j.addProperty("max_sell_gold", 20));
        assertRefused("trade", TradeBalance.CODEC, "a sale limit above 33333", j -> j.addProperty("max_sell_gold", 33_334));
        assertRefused("trade", TradeBalance.CODEC, "a missing number", j -> j.remove("sell_share"));
    }

    @Test
    void offerRefusesNumbersOutOfRange() throws IOException {
        assertRefused("commodity", CommodityBalance.CODEC, "a free good", j -> j.addProperty("unit_copper", 0));
        assertRefused("commodity", CommodityBalance.CODEC, "a negative price", j -> j.addProperty("unit_copper", -12));
        assertRefused("commodity", CommodityBalance.CODEC, "a price past the limit", j -> j.addProperty("unit_copper", 3_000_000_000L));
        assertRefused("commodity", CommodityBalance.CODEC, "a fractional price", j -> j.addProperty("unit_copper", 12.5));
        assertRefused("commodity", CommodityBalance.CODEC, "a negative limit", j -> j.addProperty("daily_units", -1));
        assertRefused("commodity", CommodityBalance.CODEC, "too high a limit", j -> j.addProperty("daily_units", CommodityBalance.MAX_DAILY_UNITS + 1));
        assertRefused("commodity", CommodityBalance.CODEC, "a tag instead of an item", j -> j.addProperty("item", "#minecraft:fishes"));
        assertRefused("commodity", CommodityBalance.CODEC, "no item", j -> j.remove("item"));
        assertRefused("offer", OfferBalance.CODEC, "a multiplier below 1", j -> j.addProperty("buy_multiplier", 0.5));
        assertRefused("offer", OfferBalance.CODEC, "too many pieces per rank", j -> j.addProperty("offer_per_rank", OfferBalance.MAX_OFFER_PER_RANK + 1));
        assertRefused("offer", OfferBalance.CODEC, "an unknown rating", j -> j.addProperty("offer_max_rating", "divine"));
        assertRefused("offer", OfferBalance.CODEC, "an empty item list", j -> j.add("offer_items", new com.google.gson.JsonArray()));
    }

    @Test
    void storageSmithShopAndCoachRefuseNumbersOutOfRange() throws IOException {
        assertRefused("storage", StorageBalance.CODEC, "a negative cost", j -> j.addProperty("row3_iron", -1));
        assertRefused("storage", StorageBalance.CODEC, "a cost above the limit", j -> j.addProperty("open_iron", StorageBalance.MAX_IRON + 1));
        assertRefused("smith_shop", SmithShopBalance.CODEC, "a price of 0", j -> j.addProperty("stone_price", 0));
        assertRefused("smith_shop", SmithShopBalance.CODEC, "a free bow", j -> j.addProperty("bow_price", 0));
        assertRefused("smith_shop", SmithShopBalance.CODEC, "an unknown bow rating", j -> j.addProperty("bow_rating", "shiny"));
        assertRefused("smith_shop", SmithShopBalance.CODEC, "a free sword", j -> j.addProperty("sword_price", 0));
        assertRefused("smith_shop", SmithShopBalance.CODEC, "a missing sword rating", j -> j.remove("sword_rating"));
        assertRefused("smith_shop", SmithShopBalance.CODEC, "a stock above the limit", j -> j.addProperty("stone_stock", SmithShopBalance.MAX_STOCK + 1));
        assertRefused("smith_shop", SmithShopBalance.CODEC, "a mithril sale above a stack", j -> j.addProperty("mithril_sale_gold", 65));
        assertRefused("coach", CoachBalance.CODEC, "a trip longer than a minute", j -> j.addProperty("travel_seconds", 61));
        assertRefused("coach", CoachBalance.CODEC, "a fare of 0", j -> j.addProperty("base_iron", 0));
        assertRefused("guide", GuideBalance.CODEC, "a hint every second", j -> j.addProperty("k_hint_interval_seconds", 1));
        assertRefused("guide", GuideBalance.CODEC, "negative hints", j -> j.addProperty("k_hint_times", -1));
        assertRefused("portal", PortalBalance.CODEC, "crossing at once", j -> j.addProperty("portal_ticks", 0));
        assertRefused("portal", PortalBalance.CODEC, "no room for the smallest arch", j -> j.addProperty("max_opening_blocks", 5));
    }

    @Test
    void wholeNumbersOnlyInEveryIntegerField() throws IOException {
        // 3.7 would have been cut down to 3 by a plain int codec.
        assertRefused("trade", TradeBalance.CODEC, "a fractional price", j -> j.getAsJsonObject("base_price").addProperty("rare", 3.7));
        assertRefused("trade", TradeBalance.CODEC, "a fractional margin", j -> j.addProperty("impossible_margin", 50.5));
        assertRefused("trade", TradeBalance.CODEC, "a fractional recovery", j -> j.addProperty("recovery_per_day", 2.2));
        assertRefused("trade", TradeBalance.CODEC, "a fractional pressure cap", j -> j.addProperty("pressure_cap", 37.1));
        assertRefused("trade", TradeBalance.CODEC, "a fractional sale limit", j -> j.addProperty("max_sell_gold", 3333.5));
        assertRefused("offer", OfferBalance.CODEC, "a fractional offer size", j -> j.addProperty("offer_per_rank", 6.5));
        assertRefused("storage", StorageBalance.CODEC, "a fractional cost", j -> j.addProperty("row4_iron", 100.25));
        assertRefused("smith_shop", SmithShopBalance.CODEC, "a fractional stock", j -> j.addProperty("blessed_stock", 3.5));
        assertRefused("smith_shop", SmithShopBalance.CODEC, "a fractional price", j -> j.addProperty("eye_price", 9.99));
        assertRefused("coach", CoachBalance.CODEC, "a fractional fare", j -> j.addProperty("base_iron", 500.5));
        assertRefused("coach", CoachBalance.CODEC, "a number beyond an int", j -> j.addProperty("surcharge_per_100_blocks", 3_000_000_000L));
        assertRefused("storage", StorageBalance.CODEC, "a text", j -> j.addProperty("open_iron", "thirty"));
    }

    @Test
    void aWholeNumberWrittenWithADecimalPointIsStillAccepted() throws IOException {
        JsonObject json = shipped("coach");
        json.addProperty("base_iron", 600.0);
        assertEquals(600, parse(CoachBalance.CODEC, json).getOrThrow().baseIron());
    }
}
