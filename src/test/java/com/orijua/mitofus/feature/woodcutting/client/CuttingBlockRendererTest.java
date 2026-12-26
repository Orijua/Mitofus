package com.orijua.mitofus.feature.woodcutting.client;

import com.orijua.mitofus.feature.woodcutting.client.CuttingBlockRenderer.Piece;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The log on the cutting block: whole, two halves, four quarters, always the same amount of wood in the middle of the block. */
class CuttingBlockRendererTest {
    private static final float EPSILON = 1e-5f;
    /** Where the stump under the log starts, in blocks. */
    private static final float STUMP = 1 / 16f;

    @Test
    void eachStrikeSplitsTheLogOnceMore() {
        assertEquals(1, CuttingBlockRenderer.pieces(0).size());
        assertEquals(2, CuttingBlockRenderer.pieces(1).size());
        assertEquals(4, CuttingBlockRenderer.pieces(2).size());
        assertEquals(CuttingBlockRenderer.pieces(2), CuttingBlockRenderer.pieces(9), "a longer cut stays in quarters");
    }

    @Test
    void thePiecesAreTheWholeLogApartAndCentred() {
        for (int strikes = 0; strikes <= 3; strikes++) {
            List<Piece> pieces = CuttingBlockRenderer.pieces(strikes);
            float area = 0;
            float x = 0;
            float z = 0;
            for (Piece piece : pieces) {
                area += piece.width() * piece.depth();
                x += (piece.x() + piece.width() / 2) / pieces.size();
                z += (piece.z() + piece.depth() / 2) / pieces.size();
                assertTrue(piece.x() >= STUMP && piece.z() >= STUMP && piece.x() + piece.width() <= 1 - STUMP && piece.z() + piece.depth() <= 1 - STUMP,
                        "over the stump after " + strikes);
                for (Piece other : pieces) {
                    assertTrue(piece == other || apart(piece.x(), piece.width(), other.x(), other.width())
                            || apart(piece.z(), piece.depth(), other.z(), other.depth()), "a visible gap after " + strikes);
                }
            }
            assertEquals(0.25f, area, EPSILON, "as much wood after " + strikes);
            assertEquals(0.5f, x, EPSILON);
            assertEquals(0.5f, z, EPSILON);
        }
    }

    private static boolean apart(float a, float aSize, float b, float bSize) {
        return a + aSize + 0.05f < b || b + bSize + 0.05f < a;
    }
}
