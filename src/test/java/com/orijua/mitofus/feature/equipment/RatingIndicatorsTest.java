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

    @ParameterizedTest
    @CsvSource({
            "COMMON,      false, false",
            "RARE,        true,  false",
            "EPIC,        true,  true",
            "EXCEPTIONAL, true,  true",
            "UNIQUE,      true,  true",
            "LEGENDARY,   true,  true",
            "ANCESTRAL,   true,  true",
            "MYTHIC,      true,  true"})
    void eachRatingHasItsOwnFrameAndGlints(ItemRating rating, boolean frame, boolean glint) {
        String name = rating.getSerializedName();
        assertEquals(when(frame, "rating/" + name), RatingIndicators.frame(rating));
        assertEquals(when(glint, "textures/misc/glint_" + name + ".png"), RatingIndicators.glint(rating, false));
        assertEquals(when(glint, "textures/misc/glint_" + name + "_enchanted.png"), RatingIndicators.glint(rating, true));
    }

    @ParameterizedTest
    @EnumSource(ItemRating.class)
    void everyDeclaredTextureExistsInItsFormat(ItemRating rating) throws Exception {
        Optional<ResourceLocation> frame = RatingIndicators.frame(rating);
        if (frame.isPresent()) {
            BufferedImage image = read("textures/gui/sprites/" + frame.get().getPath() + ".png", 18);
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
            Optional<ResourceLocation> glint = RatingIndicators.glint(rating, enchanted);
            if (glint.isPresent()) {
                BufferedImage image = read(glint.get().getPath(), 128);
                for (int i = 0; i < 128 * 128; i++) {
                    assertEquals(255, image.getRGB(i % 128, i / 128) >>> 24, glint.get() + " is opaque");
                }
            }
        }
    }

    private static Optional<ResourceLocation> when(boolean expected, String path) {
        return expected ? Optional.of(Mitofus.id(path)) : Optional.empty();
    }

    private static BufferedImage read(String path, int size) throws Exception {
        Path file = ASSETS.resolve(path);
        assertTrue(Files.isRegularFile(file), "missing " + file);
        BufferedImage image = ImageIO.read(file.toFile());
        assertEquals(size, image.getWidth(), path);
        assertEquals(size, image.getHeight(), path);
        return image;
    }
}
