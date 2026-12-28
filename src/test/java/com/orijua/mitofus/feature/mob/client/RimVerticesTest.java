package com.orijua.mitofus.feature.mob.client;

import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class RimVerticesTest {
    @Test
    void aFaceGrowsOnEverySideAndMovesOut() {
        Vector3f[] face = {new Vector3f(0, 0, 1), new Vector3f(1, 0, 1), new Vector3f(1, 2, 1), new Vector3f(0, 2, 1)};
        Vector3f[] grown = RimVertices.grow(face, new Vector3f(0, 0, 1), 0.5f);
        assertCorner(-0.5f, -0.5f, 1.5f, grown[0]);
        assertCorner(1.5f, -0.5f, 1.5f, grown[1]);
        assertCorner(1.5f, 2.5f, 1.5f, grown[2]);
        assertCorner(-0.5f, 2.5f, 1.5f, grown[3]);
    }

    @Test
    void aFaceWithNoWidthStaysFinite() {
        Vector3f[] face = {new Vector3f(0, 0, 1), new Vector3f(0, 0, 1), new Vector3f(0, 2, 1), new Vector3f(0, 2, 1)};
        assertCorner(0, -0.5f, 1.5f, RimVertices.grow(face, new Vector3f(0, 0, 1), 0.5f)[0]);
    }

    private static void assertCorner(float x, float y, float z, Vector3f corner) {
        assertEquals(x, corner.x, 1.0E-5f);
        assertEquals(y, corner.y, 1.0E-5f);
        assertEquals(z, corner.z, 1.0E-5f);
    }
}
