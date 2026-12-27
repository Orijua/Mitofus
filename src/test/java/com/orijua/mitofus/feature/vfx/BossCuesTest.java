package com.orijua.mitofus.feature.vfx;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.mob.BossSupport;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The cues of a boss's blow and of its turning points: a landed blow shows at every intensity and never touches the screen. */
class BossCuesTest {
    private static final Path CUES = Path.of("src/main/resources/assets/mitofus/vfx");
    private static final List<String> ELEMENTS = List.of("fire", "water", "earth", "lightning", "light", "shadow");
    private static final Set<String> SCREEN_LAYERS = Set.of("screen", "camera", "text");

    private static JsonObject cue(String id) throws IOException {
        return JsonParser.parseString(Files.readString(CUES.resolve(id + ".json"))).getAsJsonObject();
    }

    private static void assertReadableHit(String id) throws IOException {
        boolean essential = false;
        for (JsonElement element : cue(id).getAsJsonArray("layers")) {
            JsonObject layer = element.getAsJsonObject();
            assertFalse(layer.has("type") && SCREEN_LAYERS.contains(layer.get("type").getAsString()), id + " has a screen effect");
            essential |= layer.has("essential_count") && layer.get("essential_count").getAsInt() > 0;
        }
        assertTrue(essential, id + " shows at every intensity");
    }

    @Test
    void everyElementHasABossImpactThatSoundsOncePerBlow() throws IOException {
        for (String element : ELEMENTS) {
            var impact = BossSupport.impactCue(Mitofus.id(element));
            assertReadableHit(impact.getPath());
            assertTrue(ImpactSounds.CUES.contains(impact), impact + " sounds once for several players");
        }
    }

    /** The freeze damage already plays its own sound on the player. */
    @Test
    void theFrostHitIsReadableAndSilent() throws IOException {
        assertReadableHit("altamira_frost_hit");
        assertFalse(cue("altamira_frost_hit").has("sound"));
    }

    /** The zone's outline already shows the change, so its opening only sounds; the end of the daze shows and sounds. */
    @Test
    void theTurningPointsSoundOnce() throws IOException {
        assertEquals(Set.of("sound"), cue("shadow_zone_open").keySet());
        assertEquals(1, cue("shadow_zone_open").getAsJsonArray("sound").size());
        assertReadableHit("tarasca_recover");
        assertEquals(1, cue("tarasca_recover").getAsJsonArray("sound").size());
    }

    /** What tells the player that the Cuélebre is stuck, that its breath hurts or that a gap has closed. */
    @Test
    void theCuelebresCuesShowAtEveryIntensity() throws IOException {
        for (String id : List.of("breath", "wing_beat", "stuck", "rubble", "petrified", "bounce")) {
            assertReadableHit("cuelebre/" + id);
        }
    }
}
