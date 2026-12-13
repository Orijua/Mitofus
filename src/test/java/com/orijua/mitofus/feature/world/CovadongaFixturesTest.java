package com.orijua.mitofus.feature.world;

import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The board, signs and corners of the welcome fit the village as generated (#426). */
class CovadongaFixturesTest {
    private static final Map<String, TemplateBuilder> PIECES = Covadonga.pieces();

    /** On an untouched village every fixture has a free spot: air, standing on the template's floor or on its own parts. */
    @Test
    void everyFixtureFitsSomeSpotInANewVillage() {
        for (CovadongaFixtures.Fixture fixture : CovadongaFixtures.all()) {
            TemplateBuilder piece = PIECES.get(fixture.template());
            assertNotNull(piece, fixture.name() + " on a Covadonga piece");
            assertTrue(fixture.candidates().stream().anyMatch(parts -> fits(piece, parts)), fixture.name() + " has a free spot");
        }
    }

    /** A workshop's sign hangs on the wall beside its door, at eye height, never on the ground (#426 test, 2026-12-13). */
    @Test
    void aWorkshopSignHangsBesideItsDoor() {
        for (CovadongaFixtures.Fixture fixture : CovadongaFixtures.all()) {
            if (!fixture.name().endsWith("_sign") || fixture.name().equals("square_sign")) {
                continue;
            }
            TemplateBuilder piece = PIECES.get(fixture.template());
            CovadongaFixtures.Part first = fixture.candidates().getFirst().getFirst();
            assertTrue(first.onWall(), fixture.name() + " hangs on a wall");
            assertEquals(2, first.local().getY(), fixture.name() + " at eye height");
            assertTrue(fits(piece, fixture.candidates().getFirst()), fixture.name() + " fits its first spot");
        }
    }

    /** The board's first spot is free, so a new village gets it where it was designed. */
    @Test
    void theBoardFitsItsFirstSpot() {
        CovadongaFixtures.Fixture board = CovadongaFixtures.all().getFirst();
        assertTrue(fits(PIECES.get(board.template()), board.candidates().getFirst()));
    }

    private static boolean fits(TemplateBuilder piece, List<CovadongaFixtures.Part> parts) {
        for (CovadongaFixtures.Part part : parts) {
            BlockPos at = part.local();
            if (!"minecraft:air".equals(piece.blockAt(at.getX(), at.getY(), at.getZ()))) {
                return false;
            }
            if (part.onWall()) {
                // Hangs on the front wall, one block north of it in the template.
                String wall = piece.blockAt(at.getX(), at.getY(), at.getZ() - 1);
                if (wall == null || wall.equals("minecraft:air") || wall.contains("pane") || wall.contains("door")) {
                    return false;
                }
                continue;
            }
            boolean onPart = parts.stream().anyMatch(other -> other.local().equals(at.below()));
            String below = piece.blockAt(at.getX(), at.getY() - 1, at.getZ());
            if (!onPart && (below == null || below.equals("minecraft:air"))) {
                return false;
            }
        }
        return true;
    }

    /** The board, a sign at each workshop and on the square, the tailor's corner and the fisher's rack. */
    @Test
    void theWelcomeHasItsBoardSignsAndCorners() {
        Set<String> names = CovadongaFixtures.all().stream().map(CovadongaFixtures.Fixture::name).collect(Collectors.toSet());
        assertEquals(Set.of(CovadongaFixtures.BOARD, "square_sign", "smithy_sign", "tavern_sign", "mine_sign", "stall_sign",
                "hermitage_sign", "tailor_corner", "fisher_rack"), names);
        CovadongaFixtures.Fixture board = CovadongaFixtures.all().getFirst();
        assertTrue(board.candidates().size() >= 3, "the board has other spots on the square");
    }

    /** The walk has a stop for each of the five current jobs (every job file but the legendary one). */
    @Test
    void theWalkStopsAtEveryCurrentJob() throws Exception {
        Path jobs = Path.of("src/main/resources/data/mitofus/mitofus/job");
        Set<String> current;
        try (Stream<Path> files = Files.list(jobs)) {
            current = files.map(file -> file.getFileName().toString().replace(".json", ""))
                    .filter(job -> !job.startsWith("legendary_")).collect(Collectors.toSet());
        }
        assertEquals(Set.of("blacksmith", "tailor", "farmer", "woodcutter", "fisher"), current);
        assertEquals(current, Set.copyOf(CovadongaFixtures.JOB_STOPS));
        assertEquals(5, CovadongaFixtures.JOB_STOPS.size());
    }
}
