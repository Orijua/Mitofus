/*
 * SPDX-License-Identifier: MPL-2.0
 * Copyright (c) 2026 Orijua
 *
 * This Source Code Form is subject to the terms of the
 * Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file,
 * You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.orijua.mitofus.feature.vfx;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The shipped cue files and every {@code vfx} reference in the data, checked without starting the game. */
class VfxResourcesTest {
    private static final Path RESOURCES = Path.of("src/main/resources");
    private static final Path CUES = RESOURCES.resolve("assets/mitofus/vfx");
    private static final Set<String> CUE_KEYS = Set.of("layers", "sound", "aura", "sequence", "pose", "held_look_ticks", "lean");
    private static final Set<String> LAYER_KEYS = Set.of("type", "particle", "texture", "shape", "points", "count", "spread",
            "speed", "offset_y", "secondary", "essential_count", "style", "duration", "inner", "tilt", "camera");
    private static final Set<String> SHAPES = Set.of("point", "line", "arc", "ring");
    private static final Set<String> TYPES = Set.of("particles", "trail", "screen", "camera", "follow", "text", "ground_chips");
    private static final Path PARTICLES = RESOURCES.resolve("assets/mitofus/particles");
    /** The cues named in code: the defaults the effect types fall back to, the final class reveal (VfxEvents), the weights of a hit (HitWeight), the weak hit (MatchupCues), the Bone Lord's ground zone, finished orders (TradeFeedback) and two item options. */
    private static final List<String> DEFAULTS = List.of("mitofus:default_area_damage", "mitofus:default_projectile", "mitofus:default_self_buff",
            "mitofus:finisher", "mitofus:melee_crit", "mitofus:ranged_crit", "mitofus:hit_weight/light",
            "mitofus:hit_weight/medium", "mitofus:hit_weight/heavy", "mitofus:final_class/reveal", "mitofus:matchup/weak",
            "mitofus:shadow_zone_warning", "mitofus:shadow_zone_active", "mitofus:shadow_zone_pulse",
            "mitofus:trade/done", "mitofus:trade/refused", "mitofus:option/heal_allies", "mitofus:option/cleanse");

    /** Also named in code: the healing on a kill (TraitEvents), the surprise hit (SurpriseHits) and the statuses that newly land (StatusService). */
    private static final List<String> PROCS = List.of("mitofus:heal_on_kill", "mitofus:surprise_hit", "mitofus:status/shock", "mitofus:status/bleed",
            "mitofus:status/curse", "mitofus:status/slow", "mitofus:status/weaken");

    @Test
    void everyReferencedCueHasAFile() throws IOException {
        TreeSet<String> missing = new TreeSet<>();
        List<String> referenced = new ArrayList<>(DEFAULTS);
        referenced.addAll(PROCS);
        try (Stream<Path> files = Files.walk(RESOURCES.resolve("data"))) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                collect(JsonParser.parseString(Files.readString(file)), referenced);
            }
        }
        for (String id : referenced) {
            String[] parts = id.split(":", 2);
            if (!Files.isRegularFile(RESOURCES.resolve("assets/" + parts[0] + "/vfx/" + parts[1] + ".json"))) {
                missing.add(id);
            }
        }
        assertTrue(missing.isEmpty(), "cues named in data or code without a file in assets/<namespace>/vfx: " + missing);
    }

    /** Every hit cue a skill names is one of the shared impacts, which sound once per cast, and each has its own sound. */
    @Test
    void everySkillImpactHasItsOwnSound() throws IOException {
        TreeSet<String> hits = new TreeSet<>();
        try (Stream<Path> files = Files.list(RESOURCES.resolve("data/mitofus/mitofus/skill"))) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                for (JsonElement effect : JsonParser.parseString(Files.readString(file)).getAsJsonObject().getAsJsonArray("effects")) {
                    JsonObject vfx = effect.getAsJsonObject().getAsJsonObject("vfx");
                    if (vfx != null && vfx.has("hit")) {
                        hits.add(vfx.get("hit").getAsString());
                    }
                }
            }
        }
        TreeSet<String> shared = new TreeSet<>();
        ImpactSounds.CUES.forEach(cue -> shared.add(cue.toString()));
        assertEquals(shared, hits, "the shared impact cues are the ones the skills name");
        TreeMap<String, String> cueOfSound = new TreeMap<>();
        for (String hit : hits) {
            JsonObject cue = JsonParser.parseString(Files.readString(CUES.resolve(hit.split(":", 2)[1] + ".json"))).getAsJsonObject();
            assertTrue(cue.has("sound") && cue.getAsJsonArray("sound").size() == 1, hit + " has one sound");
            String other = cueOfSound.put(cue.getAsJsonArray("sound").get(0).toString(), hit);
            assertEquals(null, other, hit + " sounds the same as " + other);
        }
    }

    /** The shell clank already has its shield sound: it looks like a steel impact and adds no sound of its own. */
    @Test
    void theTarascaShellClankStaysASilentSteelImpact() throws IOException {
        JsonObject clank = JsonParser.parseString(Files.readString(CUES.resolve("tarasca_clank.json"))).getAsJsonObject();
        JsonObject steel = JsonParser.parseString(Files.readString(CUES.resolve("steel_impact.json"))).getAsJsonObject();
        assertFalse(clank.has("sound"));
        assertEquals(steel.get("layers"), clank.get("layers"));
    }

    @Test
    void flameSlashUsesItsCueAndNotTheLegacyParticle() throws IOException {
        JsonObject effect = JsonParser.parseString(Files.readString(RESOURCES.resolve("data/mitofus/mitofus/skill/flame_slash.json")))
                .getAsJsonObject().getAsJsonArray("effects").get(0).getAsJsonObject();
        assertEquals("mitofus:flame_slash", effect.getAsJsonObject("vfx").get("cast").getAsString());
        assertFalse(effect.has("particle"));
    }

    @Test
    void cueFilesOnlyUseKnownFieldsAndShapes() throws IOException {
        TreeSet<String> problems = new TreeSet<>();
        try (Stream<Path> files = Files.walk(CUES)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                String name = CUES.relativize(file).toString().replace('\\', '/');
                JsonObject cue = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                cue.keySet().stream().filter(key -> !CUE_KEYS.contains(key)).forEach(key -> problems.add(name + ": unknown field " + key));
                if (!cue.has("layers") && !cue.has("sound") && !cue.has("aura") && !cue.has("sequence") && !cue.has("lean")) {
                    problems.add(name + ": no layers, no sound, no aura, no sequence and no lean");
                }
                if (cue.has("sequence")) {
                    for (JsonElement beat : cue.getAsJsonObject("sequence").getAsJsonArray("beats")) {
                        String[] id = beat.getAsJsonObject().get("cue").getAsString().split(":", 2);
                        if (!Files.isRegularFile(RESOURCES.resolve("assets/" + id[0] + "/vfx/" + id[1] + ".json"))) {
                            problems.add(name + ": beat cue " + String.join(":", id) + " has no file");
                        }
                    }
                }
                if (cue.has("pose") && !poseExists(cue.get("pose").getAsString())) {
                    problems.add(name + ": pose " + cue.get("pose").getAsString() + " is in no player_animations file");
                }
                if (cue.has("aura")) {
                    JsonObject aura = cue.getAsJsonObject("aura");
                    if (aura.has("overlay")) {
                        String[] texture = aura.getAsJsonObject("overlay").get("texture").getAsString().split(":", 2);
                        if (!Files.isRegularFile(RESOURCES.resolve("assets/" + texture[0] + "/" + texture[1]))) {
                            problems.add(name + ": overlay texture " + String.join(":", texture) + " has no file");
                        }
                    }
                    if (aura.has("pulse")) {
                        String[] pulse = aura.get("pulse").getAsString().split(":", 2);
                        if (!Files.isRegularFile(RESOURCES.resolve("assets/" + pulse[0] + "/vfx/" + pulse[1] + ".json"))) {
                            problems.add(name + ": pulse cue " + String.join(":", pulse) + " has no file");
                        }
                    }
                }
                if (cue.has("layers")) {
                    for (JsonElement element : cue.getAsJsonArray("layers")) {
                        JsonObject layer = element.getAsJsonObject();
                        layer.keySet().stream().filter(key -> !LAYER_KEYS.contains(key)).forEach(key -> problems.add(name + ": unknown layer field " + key));
                        String type = layer.has("type") ? layer.get("type").getAsString() : "particles";
                        if (!TYPES.contains(type)) {
                            problems.add(name + ": unknown layer type " + type);
                        } else if ((type.equals("particles") || type.equals("follow")) && !layer.has("particle")) {
                            problems.add(name + ": a " + type + " layer without particle");
                        } else if ((type.equals("trail") || type.equals("screen") || type.equals("text")) && !layer.has("texture")) {
                            problems.add(name + ": a " + type + " layer without texture");
                        } else if (type.equals("camera") && !layer.has("camera")) {
                            problems.add(name + ": a camera layer without camera");
                        } else if (type.equals("screen")) {
                            String[] id = layer.get("texture").getAsString().split(":", 2);
                            int frames = layer.has("duration") ? layer.get("duration").getAsInt() : 4;
                            for (int i = 0; i < frames; i++) {
                                if (!Files.isRegularFile(RESOURCES.resolve("assets/" + id[0] + "/textures/gui/vfx/" + id[1] + "_" + i + ".png"))) {
                                    problems.add(name + ": impact frame " + id[1] + "_" + i + ".png is missing");
                                }
                            }
                        } else if (type.equals("text")) {
                            String[] id = layer.get("texture").getAsString().split(":", 2);
                            if (!Files.isRegularFile(RESOURCES.resolve("assets/" + id[0] + "/font/" + id[1] + ".json"))) {
                                problems.add(name + ": text font " + String.join(":", id) + " has no file");
                            }
                        } else if (type.equals("particles") || type.equals("follow") || type.equals("trail")) {
                            String particle = type.equals("trail") ? layer.get("texture").getAsString()
                                    : layer.getAsJsonObject("particle").get("type").getAsString();
                            if (particle.startsWith("mitofus:") && !Files.isRegularFile(PARTICLES.resolve(particle.substring(8) + ".json"))) {
                                problems.add(name + ": Mitofus particle " + particle + " has no particles/<id>.json");
                            }
                        }
                        if (layer.has("shape") && !SHAPES.contains(layer.get("shape").getAsString())) {
                            problems.add(name + ": unknown shape " + layer.get("shape").getAsString());
                        }
                    }
                }
            }
        }
        assertTrue(problems.isEmpty(), "cue problems: " + problems);
    }

    /** The font, its sheet and the letters the code joins agree, and the sheet draws every letter of both words. */
    @Test
    void theCriticalLettersDrawTheWordInBothLanguages() throws IOException {
        var providers = JsonParser.parseString(Files.readString(RESOURCES.resolve("assets/mitofus/font/critical.json")))
                .getAsJsonObject().getAsJsonArray("providers");
        assertEquals(-2, providers.get(0).getAsJsonObject().getAsJsonObject("advances").get(String.valueOf(VfxRules.LETTER_JOINER)).getAsInt());
        JsonObject letters = providers.get(1).getAsJsonObject();
        assertEquals(VfxRules.CRITICAL_LETTERS, letters.getAsJsonArray("chars").get(0).getAsString());
        assertEquals("minecraft:default", providers.get(2).getAsJsonObject().get("id").getAsString(), "other letters use the normal font");

        var sheet = javax.imageio.ImageIO.read(RESOURCES.resolve("assets/mitofus/textures/font/critical.png").toFile());
        assertEquals(letters.get("height").getAsInt(), sheet.getHeight());
        int cell = sheet.getWidth() / VfxRules.CRITICAL_LETTERS.length();
        assertEquals(sheet.getWidth(), cell * VfxRules.CRITICAL_LETTERS.length(), "one equal cell per letter");
        for (int i = 0; i < VfxRules.CRITICAL_LETTERS.length(); i++) {
            int[] pixels = sheet.getRGB(i * cell, 0, cell, sheet.getHeight(), null, 0, cell);
            assertTrue(java.util.Arrays.stream(pixels).anyMatch(argb -> argb >>> 24 != 0), "no drawing for " + VfxRules.CRITICAL_LETTERS.charAt(i));
        }
        for (Map.Entry<String, String> word : Map.of("en_us", "Critical!", "es_es", "¡Crítico!").entrySet()) {
            String text = JsonParser.parseString(Files.readString(RESOURCES.resolve("assets/mitofus/lang/" + word.getKey() + ".json")))
                    .getAsJsonObject().get("vfx.mitofus.critical").getAsString();
            assertEquals(word.getValue(), text);
            assertTrue(text.chars().allMatch(letter -> VfxRules.CRITICAL_LETTERS.indexOf(letter) >= 0), text + " uses only drawn letters");
        }
    }

    @Test
    void everyMitofusParticleListsFramesThatExist() throws IOException {
        TreeSet<String> missing = new TreeSet<>();
        try (Stream<Path> files = Files.list(PARTICLES)) {
            for (Path file : files.toList()) {
                JsonObject description = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                assertTrue(description.getAsJsonArray("textures").size() > 0, file.getFileName() + " lists no textures");
                for (JsonElement texture : description.getAsJsonArray("textures")) {
                    String[] id = texture.getAsString().split(":", 2);
                    if (!Files.isRegularFile(RESOURCES.resolve("assets/" + id[0] + "/textures/particle/" + id[1] + ".png"))) {
                        missing.add(file.getFileName() + " -> " + texture.getAsString());
                    }
                }
            }
        }
        assertTrue(missing.isEmpty(), "particle frames without a texture: " + missing);
    }

    /** A drawn slash samples its sheet by frame: a sheet of another size would show slices of two frames at once. */
    @Test
    void everyDrawnSlashHasASheetWithAllItsFrames() throws IOException {
        int sheets = 0;
        try (Stream<Path> files = Files.walk(RESOURCES.resolve("assets/mitofus/vfx"))) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                JsonObject cue = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                for (JsonElement element : cue.has("layers") ? cue.getAsJsonArray("layers") : new JsonArray()) {
                    JsonObject layer = element.getAsJsonObject();
                    if (layer.has("style") && layer.get("style").getAsString().startsWith("slash")) {
                        String texture = layer.get("texture").getAsString().split(":", 2)[1];
                        BufferedImage sheet = ImageIO.read(RESOURCES.resolve("assets/mitofus/textures/particle/" + texture + ".png").toFile());
                        assertEquals(128, sheet.getWidth(), texture);
                        assertEquals(24 * VfxRules.SLASH_FRAMES, sheet.getHeight(), texture);
                        sheets++;
                    }
                }
            }
        }
        assertEquals(4, sheets, "the four form cuts");
    }

    /** The pose a cast cue plays and the skills that cast it. */
    private record PosedCast(String pose, Set<String> skills) {
    }

    /**
     * Skill poses (#332, #342, #458, #692): every cast cue that carries a pose, which pose, and which skills cast it. Each posed
     * cue is its skill's own, so that no other skill sharing a look gains the gesture; the three earlier poses keep the casts
     * they were approved with. The four form cuts have gestures made for them (the two water cuts share one); the last two
     * reuse the gesture of a skill with the same straight blow.
     */
    private static final Map<String, PosedCast> POSED_CASTS = Map.ofEntries(
            Map.entry("mitofus:heavy_strike", new PosedCast("mitofus:heavy_strike", Set.of("heavy_strike"))),
            Map.entry("mitofus:sweeping_strike", new PosedCast("mitofus:sweeping_strike", Set.of("heavy_strike_sweep", "sancho_link"))),
            Map.entry("mitofus:flame_slash", new PosedCast("mitofus:flame_slash", Set.of("flame_slash", "blazing_cut"))),
            Map.entry("mitofus:shield_bash", new PosedCast("mitofus:shield_bash", Set.of("shield_bash"))),
            Map.entry("mitofus:holy_smite", new PosedCast("mitofus:holy_smite", Set.of("holy_smite"))),
            Map.entry("mitofus:healing_light", new PosedCast("mitofus:healing_light", Set.of("healing_light"))),
            Map.entry("mitofus:sanctuary", new PosedCast("mitofus:sanctuary", Set.of("sanctuary"))),
            Map.entry("mitofus:aimed_shot", new PosedCast("mitofus:aimed_shot", Set.of("aimed_shot"))),
            Map.entry("mitofus:leap_back", new PosedCast("mitofus:leap_back", Set.of("leap_back"))),
            Map.entry("mitofus:flame_bolt", new PosedCast("mitofus:flame_bolt", Set.of("flame_bolt"))),
            Map.entry("mitofus:stone_burst", new PosedCast("mitofus:stone_burst", Set.of("stone_burst"))),
            Map.entry("mitofus:tide_cut", new PosedCast("mitofus:tide_cut", Set.of("tide_cut"))),
            Map.entry("mitofus:abyss_cut", new PosedCast("mitofus:tide_cut", Set.of("abyss_cut"))),
            Map.entry("mitofus:radiant_cut", new PosedCast("mitofus:radiant_cut", Set.of("radiant_cut"))),
            Map.entry("mitofus:shadow_slash", new PosedCast("mitofus:shadow_slash", Set.of("shadow_slash"))),
            Map.entry("mitofus:heavy_strike_counter", new PosedCast("mitofus:flame_bolt", Set.of("heavy_strike_counter"))),
            Map.entry("mitofus:shield_bash_rampart", new PosedCast("mitofus:shield_bash", Set.of("shield_bash_rampart"))));

    @Test
    void onlyTheChosenSkillsCastACueWithAPose() throws IOException {
        TreeMap<String, PosedCast> posed = new TreeMap<>();
        try (Stream<Path> files = Files.list(RESOURCES.resolve("data/mitofus/mitofus/skill"))) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                String skill = file.getFileName().toString().replace(".json", "");
                for (JsonElement effect : JsonParser.parseString(Files.readString(file)).getAsJsonObject().getAsJsonArray("effects")) {
                    JsonObject vfx = effect.getAsJsonObject().getAsJsonObject("vfx");
                    if (vfx == null || !vfx.has("cast")) {
                        continue;
                    }
                    String cast = vfx.get("cast").getAsString();
                    String[] id = cast.split(":", 2);
                    Path cue = RESOURCES.resolve("assets/" + id[0] + "/vfx/" + id[1] + ".json");
                    JsonObject json = Files.isRegularFile(cue) ? JsonParser.parseString(Files.readString(cue)).getAsJsonObject() : new JsonObject();
                    if (json.has("pose")) {
                        posed.computeIfAbsent(cast, key -> new PosedCast(json.get("pose").getAsString(), new TreeSet<>())).skills().add(skill);
                    }
                }
            }
        }
        assertEquals(new TreeMap<>(POSED_CASTS), posed, "the pose each cast cue plays and the skills that cast it");
    }

    @Test
    void theFourPilotSkillsNameTheirCastAndHitCues() throws IOException {
        for (String skill : List.of("heavy_strike", "heavy_strike_sweep", "heavy_strike_counter", "flame_slash", "tide_cut", "abyss_cut",
                "storm_strike", "skysplit_strike", "thunder_dash", "sky_dash", "stone_strike", "mountain_strike", "radiant_cut",
                "shadow_slash", "blazing_cut", "rending_slash", "sancho_link", "bisection")) {
            JsonObject vfx = JsonParser.parseString(Files.readString(RESOURCES.resolve("data/mitofus/mitofus/skill/" + skill + ".json")))
                    .getAsJsonObject().getAsJsonArray("effects").get(0).getAsJsonObject().getAsJsonObject("vfx");
            assertTrue(vfx != null && vfx.has("cast") && vfx.has("hit"), skill + " names a cast and a hit cue");
        }
    }

    @Test
    void mitofusDataGivesMitofusSlowedAndWeakenedNotTheVanillaOnes() throws IOException {
        TreeSet<String> vanilla = new TreeSet<>();
        try (Stream<Path> files = Files.walk(RESOURCES.resolve("data/mitofus"))) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                String text = Files.readString(file);
                if (text.contains("\"minecraft:slowness\"") || text.contains("\"minecraft:weakness\"")) {
                    vanilla.add(RESOURCES.relativize(file).toString());
                }
            }
        }
        assertTrue(vanilla.isEmpty(), "Mitofus content giving vanilla Slowness or Weakness: " + vanilla);
    }

    /** Every string under a "vfx" object, anywhere in a data file. */
    /** Player Animation Library names an animation by namespace plus its name inside the file, not by file name. */
    private static boolean poseExists(String pose) throws IOException {
        String[] id = pose.split(":", 2);
        Path folder = RESOURCES.resolve("assets/" + id[0] + "/player_animations");
        if (!Files.isDirectory(folder)) {
            return false;
        }
        try (Stream<Path> files = Files.list(folder)) {
            for (Path file : files.filter(p -> p.toString().endsWith(".json")).toList()) {
                JsonObject animations = JsonParser.parseString(Files.readString(file)).getAsJsonObject().getAsJsonObject("animations");
                if (animations != null && animations.has(id[1])) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void collect(JsonElement json, List<String> into) {
        if (json.isJsonArray()) {
            json.getAsJsonArray().forEach(element -> collect(element, into));
        } else if (json.isJsonObject()) {
            JsonObject object = json.getAsJsonObject();
            for (String key : object.keySet()) {
                JsonElement value = object.get(key);
                if (key.equals("vfx") && value.isJsonObject()) {
                    for (var entry : value.getAsJsonObject().entrySet()) {
                        if (entry.getValue().isJsonArray()) {
                            // aura_steps: each step names its cue; boss_aura: a list of cues.
                            entry.getValue().getAsJsonArray().forEach(step -> into.add(step.isJsonObject()
                                    ? step.getAsJsonObject().get("cue").getAsString() : step.getAsString()));
                        } else {
                            into.add(entry.getValue().getAsString());
                        }
                    }
                } else {
                    collect(value, into);
                }
            }
        }
    }
}
