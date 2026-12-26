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
import static org.junit.jupiter.api.Assertions.assertFalse;

/** The cues of the professions: one sound each, all different, and none of them the almost silent amethyst chime. */
class ProfessionCuesTest {
    private static final Path CUES = Path.of("src/main/resources/assets/mitofus/vfx/profession");
    private static final List<String> PROFESSION = List.of("ranked_harvest", "rare_catch", "rare_fish_discovered", "garment_made", "milestone");

    @Test
    void everyProfessionCueIsOneSoundOfItsOwn() throws IOException {
        Set<String> events = new TreeSet<>();
        for (String id : PROFESSION) {
            JsonObject cue = JsonParser.parseString(Files.readString(CUES.resolve(id + ".json"))).getAsJsonObject();
            JsonArray sounds = cue.getAsJsonArray("sound");
            assertEquals(1, sounds.size(), id + " plays one sound");
            events.add(sounds.get(0).getAsJsonObject().get("event").getAsString());
        }
        assertFalse(events.contains("minecraft:block.amethyst_block.chime"), "nobody hears it over the work itself");
        assertEquals(PROFESSION.size(), events.size(), "outcomes that sound the same: " + events);
    }
}
