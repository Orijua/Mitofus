package com.orijua.mitofus.feature.board;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The 3x2 commission board's shape (#426), shared by the block's outline and the generated models. It is drawn on the
 * board's 48x32 front texture: {@code t} runs left to right across the front as seen from in front of it, {@code y} up from
 * the ground, {@code z} from the front (0) to the back (16) of the one-block depth. Each of the six blocks takes its third of
 * the width and its half of the height.
 */
public final class BoardGeometry {
    /** The front texture's size in pixels. */
    public static final int WIDTH = 48;
    public static final int HEIGHT = 32;

    /** What a piece is made of, for its faces other than the front. */
    public enum Material { ROOF, POST, WOOD }

    /** A piece of the whole board, in front-texture pixels. */
    public record Piece(int t1, int t2, int y1, int y2, int z1, int z2, Material material) {
    }

    /**
     * A piece's part inside one block, in model coordinates of a board facing north (the front on the north face), with the
     * front face's UVs on the 48x32 texture (in Minecraft's 0-16 UV units).
     */
    public record Element(float x1, float y1, float z1, float x2, float y2, float z2, Material material,
                          float u1, float v1, float u2, float v2) {
    }

    /** Slate roof, two spruce posts, the notice panel and a cross bar below it. */
    public static final List<Piece> PIECES = List.of(
            new Piece(1, 47, 24, 28, 4, 12, Material.ROOF),
            new Piece(3, 6, 0, 24, 6, 10, Material.POST),
            new Piece(42, 45, 0, 24, 6, 10, Material.POST),
            new Piece(6, 42, 6, 22, 7, 9, Material.WOOD),
            new Piece(6, 42, 2, 4, 7, 9, Material.WOOD));

    private static final Map<CommissionBoardBlock.Column, Map<Direction, VoxelShape>> LOWER = shapes(false);
    private static final Map<CommissionBoardBlock.Column, Map<Direction, VoxelShape>> UPPER = shapes(true);

    private BoardGeometry() {
    }

    /** The parts of the pieces that fall in the block at {@code column} and {@code upper} half. */
    public static List<Element> elements(CommissionBoardBlock.Column column, boolean upper) {
        int left = column.ordinal() * 16;
        int bottom = upper ? 16 : 0;
        List<Element> elements = new ArrayList<>();
        for (Piece piece : PIECES) {
            int t1 = Math.max(piece.t1(), left);
            int t2 = Math.min(piece.t2(), left + 16);
            int y1 = Math.max(piece.y1(), bottom);
            int y2 = Math.min(piece.y2(), bottom + 16);
            if (t1 >= t2 || y1 >= y2) {
                continue;
            }
            // Seen from the front (north), the texture's left is the block's east (x = 16).
            elements.add(new Element(16 - (t2 - left), y1 - bottom, piece.z1(), 16 - (t1 - left), y2 - bottom, piece.z2(),
                    piece.material(), t1 * 16f / WIDTH, (HEIGHT - y2) * 16f / HEIGHT, t2 * 16f / WIDTH, (HEIGHT - y1) * 16f / HEIGHT));
        }
        return elements;
    }

    /** The outline of one of the six blocks of a board facing {@code facing}. */
    public static VoxelShape shape(CommissionBoardBlock.Column column, boolean upper, Direction facing) {
        return (upper ? UPPER : LOWER).get(column).get(facing);
    }

    private static Map<CommissionBoardBlock.Column, Map<Direction, VoxelShape>> shapes(boolean upper) {
        Map<CommissionBoardBlock.Column, Map<Direction, VoxelShape>> shapes = new EnumMap<>(CommissionBoardBlock.Column.class);
        for (CommissionBoardBlock.Column column : CommissionBoardBlock.Column.values()) {
            Map<Direction, VoxelShape> byFacing = new EnumMap<>(Direction.class);
            for (Direction facing : Direction.Plane.HORIZONTAL) {
                VoxelShape shape = Shapes.empty();
                for (Element e : elements(column, upper)) {
                    shape = Shapes.or(shape, rotated(e, facing));
                }
                byFacing.put(facing, shape);
            }
            shapes.put(column, byFacing);
        }
        return shapes;
    }

    /** A north-facing element turned as the block state turns the model for {@code facing}. */
    private static VoxelShape rotated(Element e, Direction facing) {
        float x1 = e.x1();
        float x2 = e.x2();
        float z1 = e.z1();
        float z2 = e.z2();
        return switch (facing) {
            case SOUTH -> Block.box(16 - x2, e.y1(), 16 - z2, 16 - x1, e.y2(), 16 - z1);
            case EAST -> Block.box(16 - z2, e.y1(), x1, 16 - z1, e.y2(), x2);
            case WEST -> Block.box(z1, e.y1(), 16 - x2, z2, e.y2(), 16 - x1);
            default -> Block.box(x1, e.y1(), z1, x2, e.y2(), z2);
        };
    }
}
