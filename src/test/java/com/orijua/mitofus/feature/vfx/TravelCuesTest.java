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

/** The cues of a coach trip and of the helmet: one short sound each, with nothing drawn, and each outcome its own sound. */
class TravelCuesTest {
    private static final Path CUES = Path.of("src/main/resources/assets/mitofus/vfx");
    private static final List<String> TRAVEL = List.of("coach/departure", "coach/arrival", "coach/refused", "helmet/entered", "helmet/left");

    @Test
    void everyTravelCueIsOneSoundOfItsOwn() throws IOException {
        Set<String> events = new TreeSet<>();
        for (String id : TRAVEL) {
            JsonObject cue = JsonParser.parseString(Files.readString(CUES.resolve(id + ".json"))).getAsJsonObject();
            assertEquals(Set.of("sound"), cue.keySet(), id + " only sounds");
            JsonArray sounds = cue.getAsJsonArray("sound");
            assertEquals(1, sounds.size(), id + " plays one sound");
            events.add(sounds.get(0).getAsJsonObject().get("event").getAsString());
        }
        assertEquals(TRAVEL.size(), events.size(), "outcomes that sound the same: " + events);
    }
}
