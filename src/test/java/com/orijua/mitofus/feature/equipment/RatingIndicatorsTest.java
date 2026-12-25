package com.orijua.mitofus.feature.equipment;

import com.orijua.mitofus.Mitofus;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RatingIndicatorsTest {
    private static final Path ASSETS = Path.of("src", "main", "resources", "assets", "mitofus");

    /** An aura from Epic, light on its own only from Legendary, and two crossing lights on every enchanted piece with an aura. */
    @ParameterizedTest
    @CsvSource({
            "COMMON,      false, false, false",
            "RARE,        true,  false, false",
            "EPIC,        true,  true,  false",
            "EXCEPTIONAL, true,  true,  false",
            "UNIQUE,      true,  true,  false",
            "LEGENDARY,   true,  true,  true",
            "ANCESTRAL,   true,  true,  true",
            "MYTHIC,      true,  true,  true"})
    void eachRatingHasItsOwnFrameAuraAndLight(ItemRating rating, boolean frame, boolean aura, boolean gleam) {
        String name = rating.getSerializedName();
        assertEquals(when(frame, "rating/" + name), RatingIndicators.frame(rating));
        assertEquals(aura, RatingIndicators.hasAura(rating));
        assertEquals(when(gleam, "textures/misc/gleam_" + name + ".png"), RatingIndicators.gleam(rating, false));
        assertEquals(when(aura, "textures/misc/gleam_" + name + "_enchanted.png"), RatingIndicators.gleam(rating, true));
        assertEquals(when(aura, "textures/misc/wave_" + name + ".png"), RatingIndicators.wave(rating, false));
        assertEquals(when(aura, "textures/misc/wave_" + name + "_enchanted.png"), RatingIndicators.wave(rating, true));
    }

    @ParameterizedTest
    @EnumSource(ItemRating.class)
    void everyDeclaredTextureExistsInItsFormat(ItemRating rating) throws Exception {
        Optional<ResourceLocation> frame = RatingIndicators.frame(rating);
        if (frame.isPresent()) {
            BufferedImage image = read("textures/gui/sprites/" + frame.get().getPath() + ".png", 18, 18);
            for (int x = 0; x < 18; x++) {
                for (int y = 0; y < 18; y++) {
                    int alpha = image.getRGB(x, y) >>> 24;
                    assertTrue(alpha == 0 || alpha == 255, rating + " frame has crisp edges");
                    boolean center = x >= 3 && x <= 14 && y >= 3 && y <= 14;
                    // The corner crystals of Mythic end on the first pixel of the centre.
                    boolean corner = (x == 3 || x == 14) && (y == 3 || y == 14);
                    assertTrue(!center || corner || alpha == 0, rating + " frame leaves the icon area clear");
                }
            }
        }
        for (boolean enchanted : new boolean[]{false, true}) {
            opaque(RatingIndicators.gleam(rating, enchanted), 128, 32);
            opaque(RatingIndicators.wave(rating, enchanted), 64, 64);
        }
    }

    /** The light is added to what is under it, so it is colour on black. */
    private static void opaque(Optional<ResourceLocation> texture, int width, int height) throws Exception {
        if (texture.isPresent()) {
            BufferedImage image = read(texture.get().getPath(), width, height);
            for (int i = 0; i < width * height; i++) {
                assertEquals(255, image.getRGB(i % width, i / width) >>> 24, texture.get() + " is opaque");
            }
        }
    }

    private static Optional<ResourceLocation> when(boolean expected, String path) {
        return expected ? Optional.of(Mitofus.id(path)) : Optional.empty();
    }

    private static BufferedImage read(String path, int width, int height) throws Exception {
        Path file = ASSETS.resolve(path);
        assertTrue(Files.isRegularFile(file), "missing " + file);
        BufferedImage image = ImageIO.read(file.toFile());
        assertEquals(width, image.getWidth(), path);
        assertEquals(height, image.getHeight(), path);
        return image;
    }
}
