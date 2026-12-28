package com.orijua.mitofus.feature.portal;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModBlocks;
import com.orijua.mitofus.feature.world.Covadonga;
import com.orijua.mitofus.feature.world.CovadongaFixtures;
import com.orijua.mitofus.feature.world.MitofusWorld;
import com.orijua.mitofus.feature.world.PoolPieces;
import com.orijua.mitofus.feature.world.WorldSites;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.PoolElementStructurePiece;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Covadonga's arch, always lit: where every portal leads and the way back. It goes up the first time somebody needs it, on
 * the square's north side or on the nearest free ground, in new and old villages alike, and what is missing of it goes back
 * up each time a player arrives or reappears in the village. Only air and plants are ever replaced.
 */
public final class CovadongaArch {
    /** Where it stands: the block under the middle of its sill's top, and the side it looks to. */
    public record Place(BlockPos base, Direction front) {
        /** Right of the middle, up, and out towards the front. */
        BlockPos at(int right, int up, int out) {
            return base.relative(front.getClockWise(), right).above(up).relative(front, out);
        }

        /** Where a player appears: on the ground, two steps out. */
        public BlockPos arrival() {
            return at(0, 0, 2);
        }
    }

    /** How far from the landing it looks for room, and how much higher or lower. */
    private static final int SEARCH_RADIUS = 24;
    private static final int SEARCH_HEIGHT = 4;

    private CovadongaArch() {
    }

    /** The arch, up and lit; empty where the village is not the real one or there is no room at all. */
    public static Optional<Place> ensure(ServerLevel mitofus) {
        Optional<BlockPos> landing = WorldSites.landingFor(mitofus.getSeed());
        if (mitofus.dimension() != MitofusWorld.LEVEL || landing.isEmpty()) {
            return Optional.empty();
        }
        Saved saved = mitofus.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Saved::new, Saved::load), Saved.NAME);
        if (saved.place != null && raise(mitofus, saved.place)) {
            return Optional.of(saved.place);
        }
        Optional<Place> found = onSquare(mitofus, landing.get()).filter(place -> fits(mitofus, place)).or(() -> search(mitofus, landing.get()));
        if (found.isEmpty()) {
            Mitofus.LOGGER.warn("Covadonga: no free room for the arch near {}", landing.get());
            return Optional.empty();
        }
        raise(mitofus, found.get());
        saved.place = found.get();
        saved.setDirty();
        Mitofus.LOGGER.info("Covadonga: the arch is up at {}", found.get().base());
        return found;
    }

    /** The middle of the square's north side, between the smithy's path and the tavern's, looking at the well. */
    private static Optional<Place> onSquare(ServerLevel level, BlockPos landing) {
        return CovadongaFixtures.village(level, landing).flatMap(start -> start.getPieces().stream()
                .filter(piece -> piece instanceof PoolElementStructurePiece
                        && PoolPieces.templateOf(piece).map(ResourceLocation::getPath).filter(Covadonga.PLAZA::equals).isPresent())
                .map(PoolElementStructurePiece.class::cast).findFirst()
                .map(piece -> new Place(CovadongaFixtures.world(new BlockPos(7, 1, 1), piece.getPosition(), piece.getRotation()),
                        piece.getRotation().rotate(Direction.SOUTH))));
    }

    /** The nearest place with room around {@code landing}, looking back at it where it can. */
    public static Optional<Place> search(ServerLevel level, BlockPos landing) {
        for (int radius = 4; radius <= SEARCH_RADIUS; radius++) {
            for (Direction side : Direction.Plane.HORIZONTAL) {
                for (int along = -radius; along <= radius; along++) {
                    BlockPos column = landing.relative(side, radius).relative(side.getClockWise(), along);
                    for (int step = 0; step <= 2 * SEARCH_HEIGHT; step++) {
                        // 0, +1, -1, +2, -2...
                        Place place = new Place(column.above(step % 2 == 0 ? -step / 2 : (step + 1) / 2), side.getOpposite());
                        if (fits(level, place)) {
                            return Optional.of(place);
                        }
                    }
                }
            }
        }
        return Optional.empty();
    }

    /** The opening: three wide and four tall over the sill, and one more in the middle. */
    static List<BlockPos> opening(Place place) {
        List<BlockPos> cells = new ArrayList<>();
        for (ArchShape.Cell cell : OPENING) {
            cells.add(place.at(cell.across(), cell.up(), 0));
        }
        return cells;
    }

    private static final Set<ArchShape.Cell> OPENING = openingCells();

    private static Set<ArchShape.Cell> openingCells() {
        Set<ArchShape.Cell> cells = new java.util.LinkedHashSet<>();
        for (int up = 1; up <= 4; up++) {
            for (int across = -1; across <= 1; across++) {
                cells.add(new ArchShape.Cell(across, up));
            }
        }
        cells.add(new ArchShape.Cell(0, 5));
        return cells;
    }

    /** The stone around the opening, corners included: mossy for the most part. */
    static Map<BlockPos, BlockState> frame(Place place) {
        Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
        for (ArchShape.Cell cell : OPENING) {
            for (int across = cell.across() - 1; across <= cell.across() + 1; across++) {
                for (int up = cell.up() - 1; up <= cell.up() + 1; up++) {
                    if (!OPENING.contains(new ArchShape.Cell(across, up))) {
                        Block stone = Math.floorMod(across * 7 + up * 5, 5) < 3 ? Blocks.MOSSY_STONE_BRICKS
                                : Math.floorMod(across + up, 4) == 0 ? Blocks.CRACKED_STONE_BRICKS : Blocks.STONE_BRICKS;
                        blocks.put(place.at(across, up, 0), stone.defaultBlockState());
                    }
                }
            }
        }
        return blocks;
    }

    /** The steps on both sides and a lantern at each foot. */
    static Map<BlockPos, BlockState> trimmings(Place place) {
        Map<BlockPos, BlockState> blocks = new LinkedHashMap<>();
        for (int across = -1; across <= 1; across++) {
            blocks.put(place.at(across, 0, 1), Blocks.STONE_BRICK_SLAB.defaultBlockState());
            blocks.put(place.at(across, 0, -1), Blocks.STONE_BRICK_SLAB.defaultBlockState());
        }
        for (int across : new int[]{-3, 3}) {
            blocks.put(place.at(across, 0, 0), Blocks.MOSSY_COBBLESTONE.defaultBlockState());
            blocks.put(place.at(across, 1, 0), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, false));
        }
        return blocks;
    }

    /** Room for all of it, ground under all of it and room to step out in front. */
    public static boolean fits(ServerLevel level, Place place) {
        List<BlockPos> needed = new ArrayList<>(trimmings(place).keySet());
        needed.addAll(frame(place).keySet());
        needed.addAll(opening(place));
        needed.add(place.arrival());
        needed.add(place.arrival().above());
        return needed.stream().allMatch(pos -> free(level.getBlockState(pos))
                && (pos.getY() != place.base().getY() || ground(level, pos.below())));
    }

    private static boolean free(BlockState state) {
        return state.isAir() || state.canBeReplaced() && state.getFluidState().isEmpty();
    }

    private static boolean ground(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !state.getCollisionShape(level, pos).isEmpty() && state.getFluidState().isEmpty();
    }

    /** Puts up what is missing and lights it; false, with nothing changed, if something else stands in its way. */
    public static boolean raise(ServerLevel level, Place place) {
        Map<BlockPos, BlockState> frame = frame(place);
        List<BlockPos> opening = opening(place);
        boolean blocked = frame.keySet().stream().map(level::getBlockState).anyMatch(state -> !state.is(PortalService.FRAME) && !free(state))
                || opening.stream().map(level::getBlockState).anyMatch(state -> !state.is(ModBlocks.PORTAL.get()) && !free(state));
        if (blocked) {
            return false;
        }
        Map<BlockPos, BlockState> stone = new LinkedHashMap<>(frame);
        stone.putAll(trimmings(place));
        stone.forEach((pos, state) -> {
            if (free(level.getBlockState(pos))) {
                level.setBlock(pos, state, Block.UPDATE_ALL);
            }
        });
        if (!opening.stream().allMatch(pos -> level.getBlockState(pos).is(ModBlocks.PORTAL.get()))) {
            PortalService.fill(level, opening, place.front().getClockWise().getAxis());
        }
        return true;
    }

    /** Where the arch stands, with the world. */
    static final class Saved extends SavedData {
        static final String NAME = Mitofus.MODID + "_covadonga_arch";
        private static final String BASE = "base";
        private static final String FRONT = "front";
        private Place place;

        static Saved load(CompoundTag tag, HolderLookup.Provider registries) {
            Saved saved = new Saved();
            if (tag.contains(BASE)) {
                saved.place = new Place(BlockPos.of(tag.getLong(BASE)), Direction.from2DDataValue(tag.getInt(FRONT)));
            }
            return saved;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            if (place != null) {
                tag.putLong(BASE, place.base().asLong());
                tag.putInt(FRONT, place.front().get2DDataValue());
            }
            return tag;
        }
    }
}
