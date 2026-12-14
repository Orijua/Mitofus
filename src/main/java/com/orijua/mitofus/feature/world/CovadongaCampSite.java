package com.orijua.mitofus.feature.world;

import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.List;
import java.util.Optional;

/**
 * Where Covadonga's smoke camp stands and what it is made of (#437): the provisional look of the encounter, kept apart from
 * the encounter itself ({@link CovadongaCamp}) so it can be replaced without touching the bandit, the reward or the respawn.
 * <p>
 * The sites are tried in a fixed order beside the far end of the main street, past the hermitage. A site must be loaded,
 * nearly flat, dry, clear of every piece of the village, with room for the fight. A block of the camp only goes where there is
 * air or loose grass or snow ({@link #free}); nothing else is ever replaced, and the camp is never left half built.
 */
public final class CovadongaCampSite {
    /** The fight's clearing around the fire, in blocks each way: nearly flat ground with room to stand. */
    static final int CLEARING = 3;
    /** How far the camp's ground keeps from every piece of the village (beyond the clearing). */
    static final int VILLAGE_MARGIN = 2;

    /** One block of the camp, relative to the fire's ground block (y 0 is the first block above the ground). */
    public record Part(BlockPos local, String block) {
        static Part of(int x, int y, int z, String block) {
            return new Part(new BlockPos(x, y, z), block);
        }
    }

    /** The camp: a signal fire on a hay bale (tall smoke), two log seats and a woodpile. */
    public static final List<Part> PARTS = List.of(
            Part.of(0, 0, 0, "minecraft:hay_block"),
            Part.of(0, 1, 0, "minecraft:campfire[lit=true,signal_fire=true]"),
            Part.of(-2, 0, 0, "minecraft:oak_log[axis=z]"),
            Part.of(2, 0, 0, "minecraft:oak_log[axis=z]"),
            Part.of(0, 0, -2, "minecraft:oak_log[axis=x]"));
    /** Where the bandit stands, relative to the fire. */
    public static final BlockPos BANDIT = new BlockPos(0, 0, 2);

    /**
     * The sites, in the order they are tried: the fire's place in the main street's template coordinates (the street runs
     * from the hermitage at z 0 to the square at z 40, so negative z is beyond the hermitage, out of the village). Beside the
     * hermitage first, then a little farther out.
     */
    public static final List<BlockPos> SITES = List.of(
            new BlockPos(18, 0, -12),
            new BlockPos(-14, 0, -12),
            new BlockPos(16, 0, -24),
            new BlockPos(-12, 0, -24),
            new BlockPos(2, 0, -32));

    private CovadongaCampSite() {
    }

    /** What the search found: the fire's place, or nothing; {@code waiting} while the next site to try is not loaded yet. */
    public record Search(Optional<BlockPos> fire, boolean waiting) {
    }

    /** Tries the sites of {@code start} that keep clear of the village, in order (see {@link #find(ServerLevel, List)}). */
    public static Search find(ServerLevel level, StructureStart start) {
        return find(level, sites(start).stream().filter(site -> clearOfVillage(start, site)).toList());
    }

    /** Tries {@code sites} in order: the first that fits, or none; waits while the next one to try is not loaded. */
    public static Search find(ServerLevel level, List<BlockPos> sites) {
        for (BlockPos site : sites) {
            if (!loaded(level, site)) {
                return new Search(Optional.empty(), true);
            }
            Optional<BlockPos> fire = fits(level, site);
            if (fire.isPresent()) {
                return new Search(fire, false);
            }
        }
        return new Search(Optional.empty(), false);
    }

    /** The main street of {@code start}: its position and rotation; empty if the village has none. */
    public static Optional<PoolElementStructurePiece> street(StructureStart start) {
        for (StructurePiece piece : start.getPieces()) {
            if (piece instanceof PoolElementStructurePiece pool
                    && PoolPieces.templateOf(piece).map(ResourceLocation::getPath).filter(Covadonga.STREET::equals).isPresent()) {
                return Optional.of(pool);
            }
        }
        return Optional.empty();
    }

    /** Where each site's fire stands on the map (x and z; y is the street's floor), in the order they are tried. */
    public static List<BlockPos> sites(StructureStart start) {
        return street(start).map(street -> SITES.stream()
                .map(site -> CovadongaFixtures.world(site, street.getPosition(), street.getRotation()))
                .toList()).orElse(List.of());
    }

    /** The ground the camp and its clearing take around the fire at {@code x}, {@code z}, with the margin kept from the village. */
    static BoundingBox footprint(int x, int z, int margin) {
        int reach = CLEARING + margin;
        return new BoundingBox(x - reach, Integer.MIN_VALUE / 2, z - reach, x + reach, Integer.MAX_VALUE / 2, z + reach);
    }

    /** Whether a camp at {@code site} keeps clear of every piece of {@code start} (and its margin). */
    public static boolean clearOfVillage(StructureStart start, BlockPos site) {
        BoundingBox area = footprint(site.getX(), site.getZ(), VILLAGE_MARGIN);
        return start.getPieces().stream().noneMatch(piece -> piece.getBoundingBox().intersects(area));
    }

    /** Whether the whole clearing around {@code site} is loaded. */
    static boolean loaded(ServerLevel level, BlockPos site) {
        for (int dx : new int[]{-CLEARING, CLEARING}) {
            for (int dz : new int[]{-CLEARING, CLEARING}) {
                if (!level.isLoaded(new BlockPos(site.getX() + dx, level.getMinBuildHeight(), site.getZ() + dz))) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Where the fire stands if the camp fits at {@code site}: the ground there is dry and solid, the clearing around it is
     * within one block of that height with nothing solid to stand in, and every block of the camp is {@link #free} with
     * ground (or another block of the camp) under it.
     */
    public static Optional<BlockPos> fits(ServerLevel level, BlockPos site) {
        int floor = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, site.getX(), site.getZ());
        BlockPos fire = new BlockPos(site.getX(), floor, site.getZ());
        for (int dx = -CLEARING; dx <= CLEARING; dx++) {
            for (int dz = -CLEARING; dz <= CLEARING; dz++) {
                int height = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, site.getX() + dx, site.getZ() + dz);
                BlockPos ground = new BlockPos(site.getX() + dx, height - 1, site.getZ() + dz);
                if (Math.abs(height - floor) > 1 || !ground(level, ground)) {
                    return Optional.empty();
                }
                BlockPos stand = ground.above();
                if (!passable(level, stand) || !passable(level, stand.above())) {
                    return Optional.empty();
                }
            }
        }
        for (Part part : PARTS) {
            BlockPos pos = fire.offset(part.local());
            if (!free(level.getBlockState(pos))) {
                return Optional.empty();
            }
            boolean onPart = PARTS.stream().anyMatch(other -> other.local().equals(part.local().below()));
            if (!onPart && !ground(level, pos.below())) {
                return Optional.empty();
            }
        }
        return Optional.of(fire);
    }

    /**
     * Room a block of the camp may take: air, or loose plants and snow that the game itself lets a placed block replace
     * (short and tall grass, ferns, dead bushes, a snow layer); never water, flowers or anything else.
     */
    public static boolean free(BlockState state) {
        return state.isAir() || (state.is(BlockTags.REPLACEABLE) && state.getFluidState().isEmpty()
                && (state.is(Blocks.SHORT_GRASS) || state.is(Blocks.TALL_GRASS) || state.is(Blocks.FERN) || state.is(Blocks.LARGE_FERN)
                || state.is(Blocks.DEAD_BUSH) || state.is(Blocks.SNOW)));
    }

    private static boolean passable(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty();
    }

    /** Something to stand on: a block with a body and no water. */
    private static boolean ground(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty();
    }

    /** Puts the camp's blocks up with the fire at {@code fire} (checked with {@link #fits} first). */
    public static void build(ServerLevel level, BlockPos fire) {
        HolderLookup<Block> blocks = level.holderLookup(Registries.BLOCK);
        for (Part part : PARTS) {
            level.setBlock(fire.offset(part.local()), state(blocks, part.block()), Block.UPDATE_ALL);
        }
    }

    private static BlockState state(HolderLookup<Block> blocks, String block) {
        try {
            return BlockStateParser.parseForBlock(blocks, block, false).blockState();
        } catch (com.mojang.brigadier.exceptions.CommandSyntaxException e) {
            throw new IllegalStateException("bad camp block " + block, e);
        }
    }
}
