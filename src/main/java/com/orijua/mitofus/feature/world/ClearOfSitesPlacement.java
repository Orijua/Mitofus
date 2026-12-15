package com.orijua.mitofus.feature.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModWorldgen;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;

import java.util.List;

/**
 * A plain random spread that skips the places where the structure would take ground a site keeps clear (#441), as the
 * adventurers' camp keeps off the Altamira Cave's mound and the ways in:
 * {"type": "mitofus:clear_of_sites", "spacing": 36, "separation": 12, "salt": ..., "footprint": 12,
 * "keep_clear": [{"site": "altamira", "areas": [...]}]}. {@code footprint} is how many blocks the structure may reach every
 * way from the corner of its start chunk ({@link KeepClear}). A place that overlaps is skipped, not moved: every other place
 * is the one the random spread gives. Only the Mitofus dimension has sites, so the other dimensions place as before.
 */
public final class ClearOfSitesPlacement extends RandomSpreadStructurePlacement {
    public static final MapCodec<ClearOfSitesPlacement> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.intRange(1, 4096).fieldOf("spacing").forGetter(ClearOfSitesPlacement::spacing),
            Codec.intRange(0, 4096).fieldOf("separation").forGetter(ClearOfSitesPlacement::separation),
            Codec.INT.fieldOf("salt").forGetter(ClearOfSitesPlacement::salt),
            Codec.intRange(0, 256).fieldOf("footprint").forGetter(ClearOfSitesPlacement::footprint),
            KeepClear.CODEC.listOf().fieldOf("keep_clear").forGetter(ClearOfSitesPlacement::keepClear)
    ).apply(instance, ClearOfSitesPlacement::new));

    private final int footprint;
    private final List<KeepClear> keepClear;

    public ClearOfSitesPlacement(int spacing, int separation, int salt, int footprint, List<KeepClear> keepClear) {
        super(spacing, Math.min(separation, spacing - 1), RandomSpreadType.LINEAR, salt);
        this.footprint = footprint;
        this.keepClear = List.copyOf(keepClear);
    }

    @Override
    public int salt() {
        return super.salt();
    }

    public int footprint() {
        return footprint;
    }

    public List<KeepClear> keepClear() {
        return keepClear;
    }

    /** Whether the structure would leave the kept ground of this world's sites free when it starts at {@code chunk}. */
    public boolean clearOfSites(long seed, ChunkPos chunk) {
        return KeepClear.clear(chunk, footprint, keepClear, WorldSites.sitesFor(seed));
    }

    @Override
    public boolean isStructureChunk(ChunkGeneratorStructureState structureState, int x, int z) {
        if (!super.isStructureChunk(structureState, x, z)) {
            return false;
        }
        return WorldSites.isExcluded(structureState.randomState()) || clearOfSites(structureState.getLevelSeed(), new ChunkPos(x, z));
    }

    @Override
    public StructurePlacementType<?> type() {
        return ModWorldgen.CLEAR_OF_SITES.get();
    }
}
