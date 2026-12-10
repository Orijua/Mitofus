package com.orijua.mitofus.feature.skill;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.orijua.mitofus.feature.effect.EffectType;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EffectTypeTest {
    private static final Path SKILLS = Path.of("src/main/resources/data/mitofus/mitofus/skill");

    @Test
    void damagingKindsAreClassified() {
        assertTrue(EffectType.AREA_DAMAGE.dealsDamage());
        assertTrue(EffectType.PROJECTILE.dealsDamage());
        assertFalse(EffectType.SELF_BUFF.dealsDamage());
    }

    @Test
    void everyKindAnswers() {
        Map<EffectType, Boolean> expected = Map.of(
                EffectType.AREA_DAMAGE, true,
                EffectType.PROJECTILE, true,
                EffectType.STONE_SKIN, false,
                EffectType.SELF_BUFF, false,
                EffectType.AREA_BUFF, false,
                EffectType.ARROW_SHOT, true,
                EffectType.LEAP, false);
        assertEquals(expected.keySet(), Set.of(EffectType.values()), "a new kind must be classified in dealsDamage() and here");
        for (Map.Entry<EffectType, Boolean> entry : expected.entrySet()) {
            assertEquals(entry.getValue(), entry.getKey().dealsDamage(), entry.getKey() + " dealsDamage()");
        }
    }

    @Test
    void theShippedSkillsAreClassified() throws IOException {
        Map<String, Boolean> expected = Map.of(
                "rending_slash", true, "sancho_link", true, "bisection", true, "flame_bolt", true,
                "iron_guard", false, "blacksmith_rage", false, "heavy_strike", true,
                "war_cry", false, "mana_shield", false);
        // The form skills (attack and ultimate of every form) all start with an area attack.
        java.util.Map<String, Boolean> expectedAll = new HashMap<>(expected);
        for (String form : List.of("flame_slash", "inferno_burst", "tide_cut", "great_wave", "blazing_cut", "firestorm_burst", "stone_strike", "quake", "sky_dash", "skysplit_strike", "thunder_dash", "storm_strike", "abyss_cut", "abyssal_wave", "radiant_cut", "sunburst", "mountain_strike", "great_quake", "shadow_slash", "eclipse")) {
            expectedAll.put(form, true);
        }
        // The Heavy Strike variants (talent-chosen) hit like the base skill.
        expectedAll.put("heavy_strike_sweep", true);
        expectedAll.put("heavy_strike_counter", true);
        // The cleric: a self heal and a counter that hits.
        expectedAll.put("healing_light", false);
        expectedAll.put("shield_bash", true);
        // The branch trees: archer shots and traps, cleric smite and auras, mage spells.
        for (String hit : List.of("aimed_shot", "deadeye_shot", "mirror_arrow", "piercing_shot", "leap_back", "caltrops", "holy_smite", "shield_bash_rampart", "tide_lance", "thunderbolt", "stone_burst", "storm_ring")) {
            expectedAll.put(hit, true);
        }
        expectedAll.put("renewal", false);
        expectedAll.put("sanctuary", false);
        expected = expectedAll;
        Map<String, EffectType> found = new HashMap<>();
        List<Path> files;
        try (Stream<Path> stream = Files.list(SKILLS)) {
            files = stream.filter(path -> path.toString().endsWith(".json")).toList();
        }
        for (Path file : files) {
            JsonObject skill;
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                skill = JsonParser.parseReader(reader).getAsJsonObject();
            }
            String type = skill.getAsJsonArray("effects").get(0).getAsJsonObject().get("type").getAsString();
            EffectType kind = null;
            for (EffectType candidate : EffectType.values()) {
                if (candidate.getSerializedName().equals(type)) {
                    kind = candidate;
                }
            }
            assertTrue(kind != null, file.getFileName() + " has an unknown effect type " + type);
            String id = file.getFileName().toString().replace(".json", "");
            found.put(id, kind);
        }
        assertEquals(expected.keySet(), found.keySet(), "a new skill must be classified here (does it hurt others?)");
        for (Map.Entry<String, Boolean> entry : expected.entrySet()) {
            assertEquals(entry.getValue(), found.get(entry.getKey()).dealsDamage(), entry.getKey() + " dealsDamage()");
        }
    }
}
