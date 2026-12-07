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

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The shipped cue files and every {@code vfx} reference in the data, checked without starting the game. */
class VfxResourcesTest {
    private static final Path RESOURCES = Path.of("src/main/resources");
    private static final Path CUES = RESOURCES.resolve("assets/mitofus/vfx");
    private static final Set<String> CUE_KEYS = Set.of("layers", "sound");
    private static final Set<String> LAYER_KEYS = Set.of("type", "particle", "shape", "points", "count", "spread", "speed",
            "offset_y", "secondary", "essential_count");
    private static final Set<String> SHAPES = Set.of("point", "line");
    /** The default cues the effect types fall back to (VfxEvents). */
    private static final List<String> DEFAULTS = List.of("mitofus:default_area_damage", "mitofus:default_projectile", "mitofus:default_self_buff");

    @Test
    void everyReferencedCueHasAFile() throws IOException {
        TreeSet<String> missing = new TreeSet<>();
        List<String> referenced = new ArrayList<>(DEFAULTS);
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
        try (Stream<Path> files = Files.list(CUES)) {
            for (Path file : files.toList()) {
                String name = file.getFileName().toString();
                JsonObject cue = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                cue.keySet().stream().filter(key -> !CUE_KEYS.contains(key)).forEach(key -> problems.add(name + ": unknown field " + key));
                if (!cue.has("layers") && !cue.has("sound")) {
                    problems.add(name + ": no layers and no sound");
                }
                if (cue.has("layers")) {
                    for (JsonElement element : cue.getAsJsonArray("layers")) {
                        JsonObject layer = element.getAsJsonObject();
                        layer.keySet().stream().filter(key -> !LAYER_KEYS.contains(key)).forEach(key -> problems.add(name + ": unknown layer field " + key));
                        if (!layer.has("particle")) {
                            problems.add(name + ": a layer without particle");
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

    /** Every string under a "vfx" object, anywhere in a data file. */
    private static void collect(JsonElement json, List<String> into) {
        if (json.isJsonArray()) {
            json.getAsJsonArray().forEach(element -> collect(element, into));
        } else if (json.isJsonObject()) {
            JsonObject object = json.getAsJsonObject();
            for (String key : object.keySet()) {
                JsonElement value = object.get(key);
                if (key.equals("vfx") && value.isJsonObject()) {
                    value.getAsJsonObject().entrySet().forEach(entry -> into.add(entry.getValue().getAsString()));
                } else {
                    collect(value, into);
                }
            }
        }
    }
}
