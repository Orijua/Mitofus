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
                // Hangs on the south face of the block behind it: a solid block of the building.
                String wall = piece.blockAt(at.getX(), at.getY(), at.getZ() - 1);
                if (wall == null || !SOLID_WALL.matcher(wall).find()) {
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

    /** Blocks a building's front is made of that a sign can hang on (not glass, doors, fences or air). */
    private static final java.util.regex.Pattern SOLID_WALL = java.util.regex.Pattern.compile("(planks|_log|stone|bricks|cobblestone|terracotta)");

    /** No workshop sign stands on the ground: each hangs on its building, beside the door (#426, after the client test). */
    @Test
    void workshopSignsHangOnTheirBuilding() {
        for (CovadongaFixtures.Fixture fixture : CovadongaFixtures.all()) {
            if (fixture.name().endsWith("_sign") && !fixture.name().equals("square_sign")) {
                assertTrue(fixture.candidates().stream().flatMap(List::stream).allMatch(CovadongaFixtures.Part::onWall),
                        fixture.name() + " hangs on a wall");
                assertTrue(fits(PIECES.get(fixture.template()), fixture.candidates().getFirst()),
                        fixture.name() + " fits its first spot beside the door");
            }
        }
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

    /** The walk has a stop for each job with a workplace in the village: all but the alchemist and the cook, who have none yet, and the legendary ones. */
    @Test
    void theWalkStopsAtEveryCurrentJob() throws Exception {
        Path jobs = Path.of("src/main/resources/data/mitofus/mitofus/job");
        Set<String> current;
        try (Stream<Path> files = Files.list(jobs)) {
            current = files.map(file -> file.getFileName().toString().replace(".json", ""))
                    .filter(job -> !job.startsWith("legendary_") && !Set.of("alchemist", "cook").contains(job)).collect(Collectors.toSet());
        }
        assertEquals(Set.of("blacksmith", "tailor", "farmer", "woodcutter", "fisher"), current);
        assertEquals(current, Set.copyOf(CovadongaFixtures.JOB_STOPS));
        assertEquals(5, CovadongaFixtures.JOB_STOPS.size());
    }
}
