package com.orijua.mitofus.feature.weapon.client;

import com.mojang.blaze3d.platform.NativeImage;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The frontier motifs on the round and heart-shaped shields: shrunk to sit whole inside the plate, never cut. */
class ShieldPatternTexturesTest {
    private static final Path SHIELDS = Path.of("src/main/resources/assets/mitofus/textures/entity/shield");
    private static final List<String> MOTIFS = List.of("frontier_castle", "frontier_tower", "frontier_moon", "frontier_wheat");

    private static NativeImage read(String name) throws IOException {
        try (InputStream in = Files.newInputStream(SHIELDS.resolve(name + ".png"))) {
            return NativeImage.read(in);
        }
    }

    private static int count(NativeImage image) {
        int opaque = 0;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if ((image.getPixelRGBA(x, y) >>> 24) != 0) {
                    opaque++;
                }
            }
        }
        return opaque;
    }

    @Test
    void motifsSitWholeInsideTheRodelaAndAdarga() throws IOException {
        for (String shieldName : List.of("taifa_rodela", "leather_adarga")) {
            try (NativeImage shield = read(shieldName)) {
                for (String motif : MOTIFS) {
                    try (NativeImage pattern = read(motif)) {
                        NativeImage layer = ShieldPatternTextures.fit(pattern, shield);
                        if (layer == null) {
                            // Already whole inside the plate: the plain clip keeps every pixel.
                            try (NativeImage clipped = ShieldPatternTextures.clip(pattern, shield)) {
                                assertEquals(count(pattern), count(clipped), motif + " is whole on " + shieldName);
                            }
                            continue;
                        }
                        try (layer) {
                            int scale = ShieldPatternTextures.FIT_RESOLUTION;
                            assertEquals(pattern.getWidth() * scale, layer.getWidth());
                            int drawn = count(layer);
                            // No motif pixel off the plate.
                            for (int y = 0; y < layer.getHeight(); y++) {
                                for (int x = 0; x < layer.getWidth(); x++) {
                                    if ((layer.getPixelRGBA(x, y) >>> 24) != 0) {
                                        int shieldPixel = shield.getPixelRGBA(x * shield.getWidth() / layer.getWidth(),
                                                y * shield.getHeight() / layer.getHeight());
                                        assertTrue((shieldPixel >>> 24) != 0, motif + " stays on " + shieldName);
                                    }
                                }
                            }
                            // Shrunk, not thinned to a sliver: at least 40% of its size in each direction (16% of its area).
                            int full = count(pattern) * scale * scale;
                            assertTrue(drawn >= full * 16 / 100 && drawn < full, motif + " on " + shieldName + ": " + drawn + " of " + full);
                        }
                    }
                }
            }
        }
    }

    @Test
    void theCastleIsShrunkOnTheRodelaButNotOnThePavise() throws IOException {
        try (NativeImage castle = read("frontier_castle");
             NativeImage rodela = read("taifa_rodela");
             NativeImage pavise = read("wall_pavise_worn")) {
            NativeImage onRodela = ShieldPatternTextures.fit(castle, rodela);
            assertNotNull(onRodela, "the castle is cut by the round plate at full size");
            onRodela.close();
            assertNull(ShieldPatternTextures.fit(castle, pavise), "the square pavise keeps the castle at full size");
        }
    }
}
