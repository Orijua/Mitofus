package com.orijua.mitofus.datagen;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/** An item with a flat icon and a 3D model throws crumbs of its icon: its loader reads them only from the outer model. */
class ItemModelParticleTest {
    private static final Path MODELS = Path.of("src/generated/resources/assets/mitofus/models/item");

    @Test
    void everyIconAnd3dModelHasTheCrumbsOfItsIcon() throws IOException {
        List<Path> files;
        try (Stream<Path> found = Files.list(MODELS)) {
            files = found.filter(file -> file.toString().endsWith(".json")).sorted().toList();
        }
        int checked = 0;
        for (Path file : files) {
            JsonObject model = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            if (!model.has("loader") || !"neoforge:separate_transforms".equals(model.get("loader").getAsString())) {
                continue;
            }
            checked++;
            String name = file.getFileName().toString();
            JsonObject textures = model.getAsJsonObject("textures");
            assertNotNull(textures, name + " has no textures");
            assertNotNull(textures.get("particle"), name + " has no particle");
            String particle = textures.get("particle").getAsString();
            String icon = model.getAsJsonObject("perspectives").getAsJsonObject("gui").getAsJsonObject("textures").get("layer0").getAsString();
            assertEquals(icon, particle, name);
            String[] id = particle.split(":"); // the ranked potatoes use the game's own texture
            assertNotNull(getClass().getResource("/assets/" + id[0] + "/textures/" + id[1] + ".png"), name + ": no texture " + particle);
        }
        assertFalse(checked == 0, "no model with the loader was found");
    }
}
