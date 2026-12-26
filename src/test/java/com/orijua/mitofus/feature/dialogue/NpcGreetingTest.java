package com.orijua.mitofus.feature.dialogue;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which windows greet and the shipped greeting cues, checked without starting the game. */
class NpcGreetingTest {
    private static final Path RESOURCES = Path.of("src/main/resources");
    private static final int KEEPER = 7;
    private static final int COACHMAN = 8;

    private final NpcGreeting greeting = new NpcGreeting();

    @Test
    void aWindowTheServerSendsAgainDoesNotGreet() {
        greeting.click(COACHMAN);
        assertTrue(greeting.answersClick(COACHMAN), "the window the click asked for");
        assertFalse(greeting.answersClick(COACHMAN), "the fares sent again after a stale price");
        greeting.click(COACHMAN);
        assertTrue(greeting.answersClick(COACHMAN), "opened again on purpose");
    }

    @Test
    void severalClicksBeforeTheAnswerGreetOnce() {
        greeting.click(KEEPER);
        greeting.click(KEEPER);
        assertTrue(greeting.answersClick(KEEPER));
        assertFalse(greeting.answersClick(KEEPER));
    }

    @Test
    void aClickOnlyCountsForItsNpc() {
        assertFalse(greeting.answersClick(KEEPER), "nothing was clicked");
        greeting.click(KEEPER);
        assertFalse(greeting.answersClick(COACHMAN));
        assertTrue(greeting.answersClick(KEEPER), "another window does not use up the click");
    }

    /** One cue for each NPC with dialogue data and no other, and each is a single sound with nothing drawn. */
    @Test
    void everyDialogueProfileHasOneSoundOnlyCue() throws IOException {
        Set<String> npcs = new TreeSet<>();
        try (Stream<Path> files = Files.list(RESOURCES.resolve("data/mitofus/mitofus/dialogue"))) {
            for (Path file : files.toList()) {
                npcs.add(read(file).get("npc").getAsString().replace("mitofus:", "") + ".json");
            }
        }
        Set<String> cues = new TreeSet<>();
        try (Stream<Path> files = Files.list(RESOURCES.resolve("assets/mitofus/vfx/greeting"))) {
            for (Path file : files.toList()) {
                cues.add(file.getFileName().toString());
                JsonObject cue = read(file);
                assertEquals(Set.of("sound"), cue.keySet(), file + " only sounds");
                JsonArray sounds = cue.getAsJsonArray("sound");
                assertEquals(1, sounds.size(), file + " plays one sound");
                assertTrue(sounds.get(0).getAsJsonObject().get("event").getAsString().startsWith("minecraft:"), file + " uses a vanilla sound");
            }
        }
        assertEquals(npcs, cues);
    }

    private static JsonObject read(Path file) throws IOException {
        return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
    }
}
