package com.orijua.mitofus.feature.portal;

import com.orijua.mitofus.feature.portal.ArchShape.Cell;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ArchShapeTest {
    /** Rows from the top; '#' is frame, '.' is open, anything else is another block. The search starts at the lowest open cell. */
    private static Optional<Set<Cell>> opening(int max, String... rows) {
        Cell start = null;
        for (int row = 0; row < rows.length; row++) {
            if (rows[row].indexOf('.') >= 0) {
                start = new Cell(rows[row].indexOf('.'), rows.length - 1 - row);
            }
        }
        return ArchShape.opening(start, max, cell -> at(rows, cell) == '.', cell -> at(rows, cell) == '#');
    }

    private static char at(String[] rows, Cell cell) {
        int row = rows.length - 1 - cell.up();
        return row < 0 || row >= rows.length || cell.across() < 0 || cell.across() >= rows[row].length() ? '.' : rows[row].charAt(cell.across());
    }

    @Test
    void aClosedArchOfAnyShapeIsFound() {
        assertEquals(6, opening(64, " ## ", "#..#", "#..#", "#..#", " ## ").orElseThrow().size(), "the smallest, without corners");
        assertEquals(13, opening(64, " ### ", "##.##", "#...#", "#...#", "#...#", "#...#", "#####").orElseThrow().size(), "a pointed one");
    }

    @Test
    void whatIsNotAnArchIsNot() {
        assertTrue(opening(64, " ## ", "#..#", "#...", "#..#", " ## ").isEmpty(), "open on a side");
        assertTrue(opening(64, " ## ", "#..#", "#..x", "#..#", " ## ").isEmpty(), "closed with another block");
        assertTrue(opening(64, "####", "#..#", "#..#", "####").isEmpty(), "too low");
        assertTrue(opening(64, "###", "#.#", "#.#", "#.#", "###").isEmpty(), "too narrow");
        assertTrue(opening(5, " ## ", "#..#", "#..#", "#..#", " ## ").isEmpty(), "larger than allowed");
    }
}
