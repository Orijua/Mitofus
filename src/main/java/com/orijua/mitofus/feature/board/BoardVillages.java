package com.orijua.mitofus.feature.board;

import com.orijua.mitofus.core.config.CovadongaBalance;
import com.orijua.mitofus.feature.world.Covadonga;
import com.orijua.mitofus.feature.world.WorldSites;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.Optional;

/**
 * Which village a commission board stands in (#426). A board belongs to a village anywhere inside the village's whole bounds
 * plus {@link CovadongaBalance#boardMarginBlocks}: on its square, a path between houses or open ground between pieces alike.
 * The chief uses the same rule to know a board is his. Only Covadonga has a board today; a later town adds its key here.
 */
public final class BoardVillages {
    /** Covadonga's key in the board records. */
    public static final String COVADONGA = WorldSites.COVADONGA;

    /** Set only by game tests, whose boards stand in a test area instead of a generated village. */
    private static volatile BoundingBox testArea;

    private BoardVillages() {
    }

    /** The village whose board could stand at {@code pos}, if any. Reads only chunks that are already loaded. */
    public static Optional<String> at(ServerLevel level, BlockPos pos) {
        int margin = CovadongaBalance.current().boardMarginBlocks();
        return covadongaBounds(level, pos, margin).filter(box -> box.inflatedBy(margin).isInside(pos)).map(box -> COVADONGA);
    }

    /** Whether a board at {@code pos} would be {@code village}'s. */
    public static boolean inside(ServerLevel level, String village, BlockPos pos) {
        return at(level, pos).filter(village::equals).isPresent();
    }

    /** For game tests: treat {@code area} as Covadonga's bounds until set back to null. */
    public static void testArea(BoundingBox area) {
        testArea = area;
    }

    private static Optional<BoundingBox> covadongaBounds(ServerLevel level, BlockPos pos, int margin) {
        BoundingBox area = testArea;
        if (area != null) {
            return Optional.of(area);
        }
        Structure structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(Covadonga.STRUCTURE);
        if (structure == null) {
            return Optional.empty();
        }
        // Every chunk the village overlaps refers to it; looking around covers a spot in the margin just outside it.
        ChunkPos center = new ChunkPos(pos);
        int reach = (margin >> 4) + 1;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                if (!level.hasChunk(center.x + dx, center.z + dz)) {
                    continue;
                }
                for (StructureStart start : level.structureManager().startsForStructure(new ChunkPos(center.x + dx, center.z + dz),
                        candidate -> candidate == structure)) {
                    if (start.isValid()) {
                        return Optional.of(start.getBoundingBox());
                    }
                }
            }
        }
        return Optional.empty();
    }
}
