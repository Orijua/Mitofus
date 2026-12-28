package com.orijua.mitofus.feature.portal;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;

/**
 * The opening of an upright arch, seen flat: any shape works while frame blocks close it on its four sides (corners do not
 * matter) and it has room for a 2 wide, 3 tall door. Pure: the world is read through the two predicates.
 */
public final class ArchShape {
    public static final int MIN_WIDTH = 2;
    public static final int MIN_HEIGHT = 3;

    /** A place in the arch's plane: {@code across} it and {@code up}. */
    public record Cell(int across, int up) {
        Cell[] sides() {
            return new Cell[]{new Cell(across + 1, up), new Cell(across - 1, up), new Cell(across, up + 1), new Cell(across, up - 1)};
        }
    }

    private ArchShape() {
    }

    /** The whole opening around {@code start}, or empty if it is open somewhere, larger than {@code max} or too small. */
    public static Optional<Set<Cell>> opening(Cell start, int max, Predicate<Cell> open, Predicate<Cell> frame) {
        if (!open.test(start)) {
            return Optional.empty();
        }
        Set<Cell> found = new HashSet<>(Set.of(start));
        Deque<Cell> pending = new ArrayDeque<>(found);
        while (!pending.isEmpty()) {
            for (Cell side : pending.pop().sides()) {
                if (found.contains(side)) {
                    continue;
                }
                if (open.test(side)) {
                    found.add(side);
                    pending.push(side);
                    if (found.size() > max) {
                        return Optional.empty();
                    }
                } else if (!frame.test(side)) {
                    return Optional.empty();
                }
            }
        }
        return found.stream().anyMatch(cell -> door(found, cell)) ? Optional.of(found) : Optional.empty();
    }

    private static boolean door(Set<Cell> cells, Cell corner) {
        for (int across = 0; across < MIN_WIDTH; across++) {
            for (int up = 0; up < MIN_HEIGHT; up++) {
                if (!cells.contains(new Cell(corner.across() + across, corner.up() + up))) {
                    return false;
                }
            }
        }
        return true;
    }
}
