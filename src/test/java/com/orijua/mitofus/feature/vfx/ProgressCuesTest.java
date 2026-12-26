package com.orijua.mitofus.feature.vfx;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The cues of talents, skill mastery and quest acceptance: one short sound each, with nothing drawn, and each its own sound. */
class ProgressCuesTest {
    private static final Path CUES = Path.of("src/main/resources/assets/mitofus/vfx");
    private static final List<String> PROGRESS = List.of("talent/bought", "talent/variant", "mastery/rank_up", "quest/accepted", "quest/refused");

    @Test
    void everyProgressCueIsOneSoundOfItsOwn() throws IOException {
        Set<String> events = new TreeSet<>();
        for (String id : PROGRESS) {
            JsonObject cue = JsonParser.parseString(Files.readString(CUES.resolve(id + ".json"))).getAsJsonObject();
            assertEquals(Set.of("sound"), cue.keySet(), id + " only sounds");
            JsonArray sounds = cue.getAsJsonArray("sound");
            assertEquals(1, sounds.size(), id + " plays one sound");
            events.add(sounds.get(0).getAsJsonObject().get("event").getAsString());
        }
        assertEquals(PROGRESS.size(), events.size(), "outcomes that sound the same: " + events);
    }
}
