package com.orijua.mitofus.core.client;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class TitleScreenPackTest {
    private static List<String> select(String... selected) {
        List<String> packs = new ArrayList<>(List.of(selected));
        TitleScreenPack.select(packs);
        return packs;
    }

    @Test
    void goesUnderThePlayersPacksAndOverTheMods() {
        assertEquals(List.of(TitleScreenPack.ID), select());
        assertEquals(List.of(TitleScreenPack.ID, "file/mine.zip"), select("file/mine.zip"));
        assertEquals(List.of("mod_resources", TitleScreenPack.ID, "file/mine.zip"), select("mod_resources", "file/mine.zip"));
    }

    @Test
    void anAlreadySelectedPackStaysWhereThePlayerPutIt() {
        assertEquals(List.of("file/mine.zip", TitleScreenPack.ID), select("file/mine.zip", TitleScreenPack.ID));
    }

    @Test
    void hasTheSixSquareFacesAndTheEditionLine() throws Exception {
        for (int face = 0; face < 6; face++) {
            BufferedImage image = image("background/panorama_" + face);
            assertEquals(1024, image.getWidth());
            assertEquals(1024, image.getHeight());
        }
        BufferedImage edition = image("edition");
        assertEquals(128, edition.getWidth());
        assertEquals(16, edition.getHeight());
    }

    private static BufferedImage image(String name) throws Exception {
        String path = "/" + TitleScreenPack.LOCATION.getPath() + "/assets/minecraft/textures/gui/title/" + name + ".png";
        try (var in = TitleScreenPackTest.class.getResourceAsStream(path)) {
            assertNotNull(in, path);
            return ImageIO.read(in);
        }
    }
}
