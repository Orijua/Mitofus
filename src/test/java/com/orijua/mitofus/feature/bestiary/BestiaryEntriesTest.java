package com.orijua.mitofus.feature.bestiary;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** The shipped entries: one per species, and every fact they point to is written (LangKeysTest then checks both languages). */
class BestiaryEntriesTest {
    @Test
    void everyFactIsWrittenAndNoSpeciesRepeats() throws IOException {
        JsonObject lang = JsonParser.parseString(Files.readString(Path.of("src/main/resources/assets/mitofus/lang/en_us.json"))).getAsJsonObject();
        Set<String> species = new HashSet<>();
        try (Stream<Path> files = Files.list(Path.of("src/main/resources/data/mitofus/mitofus/bestiary_entry"))) {
            for (Path file : files.toList()) {
                JsonObject entry = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                assertTrue(species.add(entry.get("species").getAsString()), file + ": repeated species");
                for (String fact : List.of("habitat", "resources", "breeding")) {
                    if (entry.has(fact)) {
                        String key = entry.getAsJsonObject(fact).get("translate").getAsString();
                        assertTrue(lang.has(key), file + ": missing " + key);
                    }
                }
            }
        }
        assertTrue(species.size() >= 8, "enough written entries to reach the first unlock");
    }
}
