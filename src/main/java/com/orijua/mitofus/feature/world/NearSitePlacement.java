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

import java.util.Map;

/**
 * Structures scattered in a ring around one of the world's sites, as the camps around Covadonga:
 * {"type": "mitofus:near_site", "site": "covadonga", "min_distance": 5, "max_distance": 24, "clearance": 3,
 * "spacing": 10, "separation": 4, "salt": ...}. Distances are in chunks. Like a random spread, but only in the Mitofus
 * dimension, only between min and max distance of the site, and never within {@code clearance} chunks of another site.
 */
public final class NearSitePlacement extends RandomSpreadStructurePlacement {
    public static final MapCodec<NearSitePlacement> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.STRING.fieldOf("site").forGetter(NearSitePlacement::site),
            Codec.intRange(0, 256).fieldOf("min_distance").forGetter(NearSitePlacement::minDistance),
            Codec.intRange(1, 256).fieldOf("max_distance").forGetter(NearSitePlacement::maxDistance),
            Codec.intRange(0, 64).optionalFieldOf("clearance", 3).forGetter(NearSitePlacement::clearance),
            Codec.intRange(1, 64).fieldOf("spacing").forGetter(NearSitePlacement::spacing),
            Codec.intRange(0, 63).fieldOf("separation").forGetter(NearSitePlacement::separation),
            Codec.INT.fieldOf("salt").forGetter(NearSitePlacement::salt)
    ).apply(instance, NearSitePlacement::new));

    private final String site;
    private final int minDistance;
    private final int maxDistance;
    private final int clearance;

    public NearSitePlacement(String site, int minDistance, int maxDistance, int clearance, int spacing, int separation, int salt) {
        super(spacing, Math.min(separation, spacing - 1), RandomSpreadType.LINEAR, salt);
        this.site = site;
        this.minDistance = minDistance;
        this.maxDistance = maxDistance;
        this.clearance = clearance;
    }

    public String site() {
        return site;
    }

    public int minDistance() {
        return minDistance;
    }

    public int maxDistance() {
        return maxDistance;
    }

    public int clearance() {
        return clearance;
    }

    @Override
    public int salt() {
        return super.salt();
    }

    @Override
    public boolean isStructureChunk(ChunkGeneratorStructureState structureState, int x, int z) {
        if (WorldSites.isExcluded(structureState.randomState())) {
            return false;
        }
        Map<String, ChunkPos> sites = WorldSites.sitesFor(structureState.getLevelSeed());
        ChunkPos center = sites.get(site);
        return center != null && SiteRing.allowed(new ChunkPos(x, z), center, sites.values(), minDistance, maxDistance, clearance)
                && super.isStructureChunk(structureState, x, z);
    }

    @Override
    public StructurePlacementType<?> type() {
        return ModWorldgen.NEAR_SITE.get();
    }
}
