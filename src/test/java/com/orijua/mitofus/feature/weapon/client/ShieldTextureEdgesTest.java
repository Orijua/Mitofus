package com.orijua.mitofus.feature.weapon.client;

import com.mojang.blaze3d.platform.NativeImage;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * The thin edges of the vanilla shield plate (12 x 22 x 1) sit at the full rectangle's border, whatever outline the front is
 * drawn with. An edge pixel painted where the front beside it is see-through shows as a line floating off the shield.
 */
class ShieldTextureEdgesTest {
    private static final Path SHIELDS = Path.of("src/main/resources/assets/mitofus/textures/entity/shield");

    @Test
    void noPlateEdgeIsDrawnAwayFromTheFront() throws IOException {
        List<Path> shields;
        try (var files = Files.list(SHIELDS)) {
            // The frontier_* files are banner pattern masks, not shields.
            shields = files.filter(file -> !file.getFileName().toString().startsWith("frontier_")).toList();
        }
        assertFalse(shields.isEmpty());
        for (Path file : shields) {
            try (InputStream in = Files.newInputStream(file); NativeImage shield = NativeImage.read(in)) {
                assertEquals(64, shield.getWidth(), file.toString());
                for (int x = 0; x < 12; x++) {
                    assertEdge(shield, file, 1 + x, 0, 1 + x, 1);
                    assertEdge(shield, file, 13 + x, 0, 1 + x, 22);
                }
                for (int y = 1; y <= 22; y++) {
                    assertEdge(shield, file, 0, y, 1, y);
                    assertEdge(shield, file, 13, y, 12, y);
                }
            }
        }
    }

    private static void assertEdge(NativeImage shield, Path file, int edgeX, int edgeY, int frontX, int frontY) {
        assertFalse(opaque(shield, edgeX, edgeY) && !opaque(shield, frontX, frontY),
                () -> file.getFileName() + ": edge pixel " + edgeX + "," + edgeY + " floats beside see-through front pixel " + frontX + "," + frontY);
    }

    private static boolean opaque(NativeImage image, int x, int y) {
        return (image.getPixelRGBA(x, y) >>> 24) != 0;
    }
}
