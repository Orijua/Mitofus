package com.orijua.mitofus.core.save;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.orijua.mitofus.feature.vrhelmet.VrHelmetState;
import com.orijua.mitofus.feature.economy.Purse;
import com.orijua.mitofus.feature.storage.Storage;
import com.orijua.mitofus.feature.equipment.RarityPity;
import com.orijua.mitofus.feature.economy.OfferBought;
import com.orijua.mitofus.feature.economy.TradeSaturation;
import com.orijua.mitofus.feature.view.LearnedToday;
import com.orijua.mitofus.feature.effect.PassiveOverrides;
import com.orijua.mitofus.feature.equipment.RarityPity;
import com.orijua.mitofus.feature.mob.MobLevel;
import com.orijua.mitofus.feature.npc.WorkshopEntry;
import com.orijua.mitofus.feature.progression.PlayerClasses;
import com.orijua.mitofus.feature.progression.PlayerIdentity;
import com.orijua.mitofus.feature.progression.PlayerStats;
import com.orijua.mitofus.feature.progression.XpRate;
import com.orijua.mitofus.feature.quest.PlayerQuests;
import com.orijua.mitofus.feature.quest.goal.PlayerCounters;
import com.orijua.mitofus.feature.skill.PlayerSkills;
import com.orijua.mitofus.feature.skill.SkillMastery;
import com.orijua.mitofus.feature.eibar.ContestState;
import net.minecraft.core.UUIDUtil;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.TagParser;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Guards the players' saved data: one fixture per save version ({@code saves/v<N>.snbt}, the saved shape of every
 * attachment with non-default values) is loaded with today's codecs. A codec change that can no longer read an old
 * save fails here, without starting the game; the game test SaveTests checks the same through the real attachments.
 * See {@link SaveMigrations} for the rules.
 */
class SavedDataCompatibilityTest {
    /**
     * The disk codec of every attachment, by its registered name. Keep in step with core.registry.ModAttachments: the
     * game test SaveTests fails if an attachment has no sample in the fixture, and this test if a sample has no codec here.
     */
    private static final Map<String, Codec<?>> CODECS = Map.ofEntries(
            Map.entry("player_stats", PlayerStats.CODEC),
            Map.entry("player_skills", PlayerSkills.CODEC),
            Map.entry("skill_mastery", SkillMastery.CODEC),
            Map.entry("mana", Codec.FLOAT),
            Map.entry("trade_saturation", TradeSaturation.CODEC),
            Map.entry("player_identity", PlayerIdentity.CODEC),
            Map.entry("player_classes", PlayerClasses.CODEC),
            Map.entry("player_professions", com.orijua.mitofus.feature.progression.PlayerProfessions.CODEC),
            Map.entry("catch_log", com.orijua.mitofus.feature.fishing.PlayerCatchLog.CODEC),
            Map.entry("player_counters", PlayerCounters.CODEC),
            Map.entry("player_quests", PlayerQuests.CODEC),
            Map.entry("apprentices", UUIDUtil.CODEC.listOf()),
            Map.entry("apprentice_sales", com.orijua.mitofus.feature.economy.ApprenticeSales.CODEC),
            Map.entry("commodity_sales", com.orijua.mitofus.feature.economy.CommoditySales.CODEC),
            Map.entry("player_legends", com.orijua.mitofus.feature.combination.PlayerLegends.CODEC),
            Map.entry("workshop", WorkshopEntry.CODEC.listOf()),
            Map.entry("view", Codec.INT),
            Map.entry("view_learned", LearnedToday.CODEC),
            Map.entry("bestiary", com.orijua.mitofus.feature.bestiary.PlayerBestiary.CODEC),
            Map.entry("talents_found", UUIDUtil.CODEC.listOf()),
            Map.entry("heard_rumors", ResourceLocation.CODEC.listOf()),
            Map.entry("velasco_contest", ContestState.CODEC),
            Map.entry("vrhelmet", VrHelmetState.CODEC),
            Map.entry("storage", Storage.CODEC),
            Map.entry("materials_bag", com.orijua.mitofus.feature.bag.MaterialsBag.CODEC),
            Map.entry("purse", Purse.CODEC),
            Map.entry("rarity_pity", RarityPity.CODEC),
            Map.entry("unreadable_attachments", CompoundTag.CODEC),
            Map.entry("xp_rate", XpRate.CODEC),
            Map.entry("starter_vrhelmet_given", Codec.BOOL),
            Map.entry("guide", com.orijua.mitofus.feature.guide.GuideState.CODEC),
            Map.entry("offer_bought", OfferBought.CODEC),
            Map.entry("save_version", Codec.INT),
            Map.entry("from_spawner", Codec.BOOL),
            Map.entry("mob_level", MobLevel.CODEC),
            Map.entry("passive_overrides", PassiveOverrides.CODEC),
            Map.entry("player_forms", com.orijua.mitofus.feature.form.PlayerForms.CODEC),
            Map.entry("form_look", com.orijua.mitofus.feature.form.FormLook.CODEC),
            Map.entry("boss_look", com.orijua.mitofus.feature.mob.BossLook.CODEC));

    /**
     * Attachments that existed in an older save version and were removed since: their fixtures stay but are not loaded.
     * Removing one needs a migration step if its data must move somewhere.
     */
    private static final Set<String> REMOVED = Set.of("fatigue", "fatigue_grace", "fatigue_forced_out", "fatigue_away_since",
            "character_vault", "vrhelmet_tier", "rested_seconds", "rested_cooldown", "mitofus_deaths", "mitofus_death_kept", "residence", "phone_given");

    @Test
    void thereIsAFixtureForEverySaveVersion() {
        for (int version = SaveMigrations.BASELINE; version <= SaveMigrations.CURRENT; version++) {
            assertNotNull(SavedDataCompatibilityTest.class.getResourceAsStream("/saves/v" + version + ".snbt"),
                    "saves/v" + version + ".snbt is missing: raising the save version needs the fixture of the new shape");
        }
    }

    @Test
    void theCurrentFixtureCoversEveryAttachment() throws Exception {
        CompoundTag fixture = fixture(SaveMigrations.CURRENT);

        assertEquals(new TreeSet<>(CODECS.keySet()), new TreeSet<>(fixture.getAllKeys()));
    }

    @Test
    void everyOldSaveStillLoads() throws Exception {
        List<String> failures = new ArrayList<>();
        for (int version = SaveMigrations.BASELINE; version <= SaveMigrations.CURRENT; version++) {
            CompoundTag fixture = fixture(version);
            for (String name : fixture.getAllKeys()) {
                if (REMOVED.contains(name)) {
                    continue;
                }
                Codec<?> codec = CODECS.get(name);
                if (codec == null) {
                    failures.add("v" + version + " " + name + ": no codec (if the attachment was removed, list it in REMOVED)");
                    continue;
                }
                DataResult<?> result = codec.parse(NbtOps.INSTANCE, fixture.get(name));
                if (result.error().isPresent()) {
                    failures.add("v" + version + " " + name + ": " + result.error().get().message());
                }
            }
        }

        assertTrue(failures.isEmpty(), "saved data that no longer loads:\n" + String.join("\n", failures));
    }

    /**
     * Loading the current fixture and saving it again gives the same data: the fixture really is today's shape (no
     * field of it is ignored) and nothing is lost in a save and load.
     */
    @Test
    void theCurrentFixtureSurvivesALoadAndSave() throws Exception {
        CompoundTag fixture = fixture(SaveMigrations.CURRENT);
        List<String> failures = new ArrayList<>();
        for (String name : fixture.getAllKeys()) {
            Tag saved = roundTrip(CODECS.get(name), fixture.get(name));
            if (!fixture.get(name).equals(saved)) {
                failures.add(name + ": fixture " + fixture.get(name) + " but saved again as " + saved);
            }
        }

        assertTrue(failures.isEmpty(), "the fixture is not today's saved shape:\n" + String.join("\n", failures));
    }

    // ---- Partial, extra and extreme saves (the fixtures above are always complete) ----

    /** A field a newer version added is ignored by an older reader: the save loads and the field is not written back. */
    @Test
    void anUnknownExtraFieldIsIgnored() throws Exception {
        CompoundTag stats = fixture(SaveMigrations.CURRENT).getCompound("player_stats").copy();
        stats.putInt("field_from_the_future", 99);

        PlayerStats loaded = PlayerStats.CODEC.parse(NbtOps.INSTANCE, stats).getOrThrow();

        assertEquals(12, loaded.level());
        assertTrue(!((CompoundTag) roundTrip(PlayerStats.CODEC, stats)).contains("field_from_the_future"));
    }

    /**
     * A required field that is missing makes the whole value fail to parse. In the game the attachment then goes back
     * to its default (the player starts that data again), which is the accepted behaviour: if it should be tolerated,
     * that is a change of the codec (optionalFieldOf with a default), not of this test.
     */
    @Test
    void aMissingRequiredFieldFailsToParse() throws Exception {
        CompoundTag stats = fixture(SaveMigrations.CURRENT).getCompound("player_stats").copy();
        stats.remove("level");

        assertTrue(PlayerStats.CODEC.parse(NbtOps.INSTANCE, stats).error().isPresent());
    }

    /**
     * A Zombie Plague hunt that was active before it moved to the commission board (#426) loads with its run untouched: the
     * baseline it stored when accepted and the zombie kills since, 3 of the quest's 5, are what the board will count on.
     */
    @Test
    void aHuntActiveBeforeTheBoardKeepsItsProgress() throws Exception {
        CompoundTag fixture = fixture(SaveMigrations.CURRENT);
        PlayerQuests quests = PlayerQuests.CODEC.parse(NbtOps.INSTANCE, fixture.get("player_quests")).getOrThrow();
        PlayerCounters counters = PlayerCounters.CODEC.parse(NbtOps.INSTANCE, fixture.get("player_counters")).getOrThrow();
        ResourceLocation hunt = ResourceLocation.fromNamespaceAndPath("mitofus", "zombie_plague");

        assertTrue(quests.isActive(hunt));
        assertEquals(3, counters.get("kills/minecraft:zombie") - quests.active().get(hunt), "3 zombies since it was accepted");
        assertEquals(2, quests.timesCompleted().get(hunt), "earlier completions stay");
        String json = java.nio.file.Files.readString(java.nio.file.Path.of("src/main/resources/data/mitofus/mitofus/quest/zombie_plague.json"));
        assertTrue(json.contains("\"count\": 5") && json.contains("\"board\": true"), "still a 5-zombie hunt, now on the board");
    }

    @Test
    void aVrHelmetStateFromAnOlderSaveLoadsAndKeepsItsSpots() throws Exception {
        // Older saves also hold the body (vrhelmet) and its yaw: they are ignored, the exit and the last save stay.
        VrHelmetState loaded = VrHelmetState.CODEC.parse(NbtOps.INSTANCE, fixture(SaveMigrations.CURRENT).getCompound("vrhelmet")).getOrThrow();

        assertTrue(loaded.exit().isPresent());
        assertTrue(loaded.lastSave().isPresent());
    }

    @Test
    void aVrHelmetStateInAnUnknownDimensionStillLoads() throws Exception {
        CompoundTag state = fixture(SaveMigrations.CURRENT).getCompound("vrhelmet").copy();
        CompoundTag exit = state.getCompound("exit").copy();
        exit.putString("dimension", "some_removed_mod:nowhere");
        state.put("exit", exit);

        VrHelmetState loaded = VrHelmetState.CODEC.parse(NbtOps.INSTANCE, state).getOrThrow();

        assertEquals("some_removed_mod:nowhere", loaded.exit().orElseThrow().dimension().location().toString());
    }

    private static Tag sample(String name) throws Exception {
        try (InputStream in = SavedDataCompatibilityTest.class.getResourceAsStream("/saves/samples/" + name + ".snbt")) {
            assertNotNull(in, "saves/samples/" + name + ".snbt is missing");
            return TagParser.parseTag(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    private static <T> Tag roundTrip(Codec<T> codec, Tag tag) {
        T value = codec.parse(NbtOps.INSTANCE, tag).getOrThrow();
        return codec.encodeStart(NbtOps.INSTANCE, value).getOrThrow();
    }

    private static CompoundTag fixture(int version) throws Exception {
        try (InputStream in = SavedDataCompatibilityTest.class.getResourceAsStream("/saves/v" + version + ".snbt")) {
            assertNotNull(in, "saves/v" + version + ".snbt is missing");
            return TagParser.parseTag(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
