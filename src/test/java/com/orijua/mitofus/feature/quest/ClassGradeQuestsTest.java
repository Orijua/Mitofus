package com.orijua.mitofus.feature.quest;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every main class can climb its grades: the archer, cleric and mage have the swordsman's grade quests (same grades, job variants,
 * goals and rewards), given to their own class. Forms are not grade rewards for them: each final class unlocks its forms by its quest.
 */
class ClassGradeQuestsTest {
    private static final Path QUESTS = Path.of("src/main/resources/data/mitofus/mitofus/quest");
    private static final Path LANG = Path.of("src/main/resources/assets/mitofus/lang");
    private static final List<String> CLASSES = List.of("archer", "cleric", "mage");

    @Test
    void everyClassHasTheSwordsmanGradeQuests() throws IOException {
        Set<String> template = suffixes("swordsman");
        assertTrue(template.contains("adept") && template.contains("grand_master"), "swordsman template missing: " + template);
        JsonObject en = read(LANG.resolve("en_us.json"));
        JsonObject es = read(LANG.resolve("es_es.json"));
        for (String classId : CLASSES) {
            assertEquals(template, suffixes(classId), classId + " grade quests differ from the swordsman's");
            for (String suffix : template) {
                JsonObject swordsman = read(QUESTS.resolve("grade_swordsman_" + suffix + ".json"));
                String id = "grade_" + classId + "_" + suffix;
                JsonObject quest = read(QUESTS.resolve(id + ".json"));
                assertEquals("mitofus:" + classId, quest.get("required_class").getAsString(), id);
                for (String key : new String[]{"giver", "grade_quest", "goal", "xp_reward", "item_rewards"}) {
                    assertEquals(swordsman.get(key), quest.get(key), id + " " + key);
                }
                assertFalse(quest.has("form_reward"), id + " gives a form");
                for (String key : new String[]{"quest.mitofus." + id, "quest.mitofus." + id + ".desc"}) {
                    assertTrue(en.has(key) && es.has(key), "missing text " + key);
                }
            }
        }
    }

    private static Set<String> suffixes(String classId) throws IOException {
        String prefix = "grade_" + classId + "_";
        try (Stream<Path> stream = Files.list(QUESTS)) {
            return stream.map(path -> path.getFileName().toString())
                    .filter(name -> name.startsWith(prefix) && name.endsWith(".json"))
                    .map(name -> name.substring(prefix.length(), name.length() - ".json".length()))
                    .collect(TreeSet::new, Set::add, Set::addAll);
        }
    }

    private static JsonObject read(Path file) throws IOException {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
