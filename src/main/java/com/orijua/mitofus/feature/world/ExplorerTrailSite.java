package com.orijua.mitofus.feature.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Where the wolf-pack trail beyond Covadonga's smoke camp lies and what it is made of (#563): a clearing, a raised rock ledge
 * for the explorer at its far edge, and stone cairns with a torn cloth strip from the camp toward it. Like the camp's
 * ({@link CovadongaCampSite}), the place and the blocks live apart from the encounter ({@link ExplorerTrail}), so a later site
 * can replace them.
 * <p>
 * Local coordinates: the clearing's centre is (0, 0, 0), y 0 being the first block above its ground, and +z points away from
 * the camp (the trail goes on). The spots are tried in a fixed order beyond the camp, on its side of the village. A spot must be
 * loaded, nearly flat, dry and clear of the village; a block only goes where there is air or loose plants
 * ({@link CovadongaCampSite#free}); the site is never left half built, and with no spot that fits the world has no trail.
 */
public final class ExplorerTrailSite {
    /** The flat part of the clearing, in blocks each way from the centre: room to fight the pack. */
    static final int FLAT = 5;
    /** How far the site keeps from every piece of the village. */
    static final int VILLAGE_MARGIN = 4;
    /** The ledge's top, in blocks above the clearing's floor: out of a wolf's jump. */
    public static final int LEDGE_TOP = 3;
    /** The ledge's columns (x, z), at the clearing's far edge. */
    static final List<BlockPos> LEDGE = ledge();
    /** Where the explorer stands on the ledge (its middle) and in the clearing once the trail is clear. */
    public static final BlockPos EXPLORER_LEDGE = new BlockPos(0, LEDGE_TOP, 8);
    public static final BlockPos EXPLORER_GROUND = new BlockPos(0, 0, 5);
    /**
     * The pack's spots: two pairs, one on each side. The wolves of a pair are close enough to call each other, the pairs are
     * too far apart; from the middle a player is within notice of all four.
     */
    public static final List<BlockPos> WOLF_SPOTS = List.of(
            new BlockPos(-5, 0, -3), new BlockPos(-5, 0, 3), new BlockPos(5, 0, -3), new BlockPos(5, 0, 3));
    /** How far beyond the camp the clearing may be, nearest first, and the turns off the camp's line tried at each distance. */
    static final int[] DISTANCES = {48, 60, 72};
    static final int[] TURNS = {0, 25, -25, 50, -50};
    /** The cairns, as fractions of the way from the camp to the clearing; a site needs at least {@link #MIN_CAIRNS}. */
    static final double[] CAIRNS = {0.3, 0.55, 0.8};
    static final int MIN_CAIRNS = 2;
    /** Sideways shifts tried for a cairn whose spot is taken. */
    private static final int[] CAIRN_SHIFTS = {0, 1, -1, 2, -2};

    private ExplorerTrailSite() {
    }

    /** A site that fits: the clearing's centre on its floor, how its local coordinates turn, and the cairns' ground blocks. */
    public record Placement(BlockPos centre, Rotation rotation, List<BlockPos> cairns) {
        /** Where {@code local} is in the world. */
        public BlockPos world(BlockPos local) {
            return centre.offset(local.rotate(rotation));
        }
    }

    /** What the search found; {@code waiting} while the next spot to try is not loaded yet. */
    public record Search(Optional<Placement> placement, boolean waiting) {
    }

    private static List<BlockPos> ledge() {
        List<BlockPos> columns = new ArrayList<>();
        for (int z = 7; z <= 9; z++) {
            for (int x = -1; x <= 1; x++) {
                columns.add(new BlockPos(x, 0, z));
            }
        }
        return List.copyOf(columns);
    }

    /**
     * The clearing's centres to try, in order (x and z; y is unknown): beyond {@code camp}, going on along the line from
     * {@code village} to it, nearest first and straight ahead first.
     */
    public static List<BlockPos> spots(BlockPos village, BlockPos camp) {
        double heading = Math.atan2(camp.getZ() - village.getZ(), camp.getX() - village.getX());
        List<BlockPos> spots = new ArrayList<>();
        for (int distance : DISTANCES) {
            for (int turn : TURNS) {
                double angle = heading + Math.toRadians(turn);
                spots.add(new BlockPos(camp.getX() + (int) Math.round(Math.cos(angle) * distance), 0,
                        camp.getZ() + (int) Math.round(Math.sin(angle) * distance)));
            }
        }
        return spots;
    }

    /** How a site at {@code centre} turns: its +z points away from {@code camp}. */
    public static Rotation rotation(BlockPos camp, BlockPos centre) {
        Direction away = Direction.getNearest(centre.getX() - camp.getX(), 0, centre.getZ() - camp.getZ());
        return switch (away) {
            case WEST -> Rotation.CLOCKWISE_90;
            case NORTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    /** Tries the spots beyond {@code camp} that keep clear of {@code village}'s pieces (see {@link #find(ServerLevel, BlockPos, List)}). */
    public static Search find(ServerLevel level, StructureStart village, BlockPos landing, BlockPos camp) {
        List<BlockPos> spots = spots(landing, camp).stream().filter(spot -> clearOfVillage(village, spot)).toList();
        return find(level, camp, spots);
    }

    /** Tries {@code spots} in order: the first that fits, or none; waits while the next one to try is not loaded. */
    public static Search find(ServerLevel level, BlockPos camp, List<BlockPos> spots) {
        for (BlockPos spot : spots) {
            if (!loaded(level, camp, spot)) {
                return new Search(Optional.empty(), true);
            }
            Optional<Placement> placement = fits(level, camp, spot);
            if (placement.isPresent()) {
                return new Search(placement, false);
            }
        }
        return new Search(Optional.empty(), false);
    }

    /** Whether the site around {@code spot} keeps clear of every piece of {@code village} (and its margin). */
    public static boolean clearOfVillage(StructureStart village, BlockPos spot) {
        int reach = 10 + VILLAGE_MARGIN; // the ledge's far side is 9 blocks out
        BoundingBox area = new BoundingBox(spot.getX() - reach, Integer.MIN_VALUE / 2, spot.getZ() - reach,
                spot.getX() + reach, Integer.MAX_VALUE / 2, spot.getZ() + reach);
        return village.getPieces().stream().noneMatch(piece -> piece.getBoundingBox().intersects(area));
    }

    /** Whether the clearing, the ledge and the way back to the camp are loaded. */
    static boolean loaded(ServerLevel level, BlockPos camp, BlockPos spot) {
        for (int dx : new int[]{-10, 10}) {
            for (int dz : new int[]{-10, 10}) {
                if (!level.isLoaded(new BlockPos(spot.getX() + dx, level.getMinBuildHeight(), spot.getZ() + dz))) {
                    return false;
                }
            }
        }
        for (double fraction : CAIRNS) {
            if (!level.isLoaded(along(camp, spot, fraction).atY(level.getMinBuildHeight()))) {
                return false;
            }
        }
        return true;
    }

    private static BlockPos along(BlockPos from, BlockPos to, double fraction) {
        return new BlockPos((int) Math.round(from.getX() + (to.getX() - from.getX()) * fraction), 0,
                (int) Math.round(from.getZ() + (to.getZ() - from.getZ()) * fraction));
    }

    /**
     * The site at {@code spot} if it fits: the flat part of the clearing is within one block of the centre's height, dry,
     * with nothing solid to stand in; every column of the ledge has dry ground within one block of that height and room up
     * to the explorer's head; and at least {@link #MIN_CAIRNS} cairns fit on the way from the camp.
     */
    public static Optional<Placement> fits(ServerLevel level, BlockPos camp, BlockPos spot) {
        int floor = height(level, spot.getX(), spot.getZ());
        BlockPos centre = new BlockPos(spot.getX(), floor, spot.getZ());
        Placement probe = new Placement(centre, rotation(camp, centre), List.of());
        for (int dx = -FLAT; dx <= FLAT; dx++) {
            for (int dz = -FLAT; dz <= FLAT; dz++) {
                BlockPos column = probe.world(new BlockPos(dx, 0, dz));
                int height = height(level, column.getX(), column.getZ());
                BlockPos ground = new BlockPos(column.getX(), height - 1, column.getZ());
                if (Math.abs(height - floor) > 1 || !ground(level, ground) || !passable(level, ground.above())
                        || !passable(level, ground.above(2))) {
                    return Optional.empty();
                }
            }
        }
        for (BlockPos local : LEDGE) {
            BlockPos column = probe.world(local);
            int height = height(level, column.getX(), column.getZ());
            if (Math.abs(height - floor) > 1 || !ground(level, new BlockPos(column.getX(), height - 1, column.getZ()))) {
                return Optional.empty();
            }
            for (int y = height; y <= floor + LEDGE_TOP + 1; y++) {
                if (!CovadongaCampSite.free(level.getBlockState(new BlockPos(column.getX(), y, column.getZ())))) {
                    return Optional.empty();
                }
            }
        }
        List<BlockPos> cairns = new ArrayList<>();
        for (double fraction : CAIRNS) {
            cairn(level, camp, centre, along(camp, centre, fraction)).ifPresent(cairns::add);
        }
        if (cairns.size() < MIN_CAIRNS) {
            return Optional.empty();
        }
        return Optional.of(new Placement(centre, probe.rotation(), List.copyOf(cairns)));
    }

    /** The ground block of a cairn near {@code at} (shifted sideways when its spot is taken), or none. */
    private static Optional<BlockPos> cairn(ServerLevel level, BlockPos camp, BlockPos centre, BlockPos at) {
        Direction side = Direction.getNearest(centre.getX() - camp.getX(), 0, centre.getZ() - camp.getZ()).getClockWise();
        for (int shift : CAIRN_SHIFTS) {
            BlockPos column = at.relative(side, shift);
            int height = height(level, column.getX(), column.getZ());
            BlockPos ground = new BlockPos(column.getX(), height - 1, column.getZ());
            if (cairnFits(level, ground, towardCamp(camp, centre))) {
                return Optional.of(ground);
            }
        }
        return Optional.empty();
    }

    /** The side of a cairn that faces back to the camp, where its cloth strip hangs. */
    static Direction towardCamp(BlockPos camp, BlockPos centre) {
        return Direction.getNearest(camp.getX() - centre.getX(), 0, camp.getZ() - centre.getZ());
    }

    private static boolean cairnFits(ServerLevel level, BlockPos ground, Direction facing) {
        return ground(level, ground) && CovadongaCampSite.free(level.getBlockState(ground.above()))
                && CovadongaCampSite.free(level.getBlockState(ground.above(2)))
                && CovadongaCampSite.free(level.getBlockState(ground.above(2).relative(facing)));
    }

    private static int height(ServerLevel level, int x, int z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
    }

    private static boolean passable(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty();
    }

    private static boolean ground(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty();
    }

    /** Puts the ledge and the cairns up (checked with {@link #fits} first). */
    public static void build(ServerLevel level, BlockPos camp, Placement placement) {
        int top = placement.centre().getY() + LEDGE_TOP - 1;
        for (BlockPos local : LEDGE) {
            BlockPos column = placement.world(local);
            for (int y = height(level, column.getX(), column.getZ()); y <= top; y++) {
                BlockPos pos = new BlockPos(column.getX(), y, column.getZ());
                level.setBlock(pos, rock(pos, y == top), Block.UPDATE_ALL);
            }
        }
        Direction facing = towardCamp(camp, placement.centre());
        for (BlockPos ground : placement.cairns()) {
            level.setBlock(ground.above(), Blocks.COBBLESTONE.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(ground.above(2), Blocks.MOSSY_COBBLESTONE.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(ground.above(2).relative(facing),
                    Blocks.LIGHT_GRAY_WALL_BANNER.defaultBlockState().setValue(WallBannerBlock.FACING, facing), Block.UPDATE_ALL);
        }
    }

    /** Mixed mossy stone for the ledge, always the same for the same place; its top is mossy, the way wild rock is. */
    private static BlockState rock(BlockPos pos, boolean top) {
        int mix = Math.floorMod(pos.getX() * 31 + pos.getY() * 17 + pos.getZ() * 7, 5);
        if (top) {
            return mix < 2 ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : Blocks.STONE.defaultBlockState();
        }
        return mix == 0 ? Blocks.ANDESITE.defaultBlockState() : mix == 1 ? Blocks.COBBLESTONE.defaultBlockState()
                : Blocks.STONE.defaultBlockState();
    }
}
