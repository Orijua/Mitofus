package com.orijua.mitofus.feature.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;

import java.util.List;
import java.util.Map;

/**
 * Ground that an optional structure must leave free around one of the world's sites (#441): the site structure's own
 * footprint and the short ways in, as rectangles in the frame of its start piece. The start piece sits at the corner of
 * the site's chunk and a jigsaw start turns at random, so each rectangle is kept clear in all four turns.
 * <p>
 * {"site": "altamira", "areas": [[0, 0, 14, 14], ...]}: each area is {@code [minX, minZ, maxX, maxZ]} in blocks, both ends
 * included, from the corner of the site's chunk before any turn.
 */
public record KeepClear(String site, List<Area> areas) {
    public static final Codec<KeepClear> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.STRING.fieldOf("site").forGetter(KeepClear::site),
            Area.CODEC.listOf().fieldOf("areas").forGetter(KeepClear::areas)
    ).apply(instance, KeepClear::new));

    public KeepClear {
        areas = List.copyOf(areas);
    }

    /** A rectangle in blocks, both ends included. */
    public record Area(int minX, int minZ, int maxX, int maxZ) {
        public static final Codec<Area> CODEC = Codec.INT.listOf().comapFlatMap(Area::read,
                area -> List.of(area.minX, area.minZ, area.maxX, area.maxZ));

        private static DataResult<Area> read(List<Integer> values) {
            if (values.size() != 4) {
                return DataResult.error(() -> "an area is [minX, minZ, maxX, maxZ]: " + values);
            }
            if (values.get(0) > values.get(2) || values.get(1) > values.get(3)) {
                return DataResult.error(() -> "an area's min must not be above its max: " + values);
            }
            return DataResult.success(new Area(values.get(0), values.get(1), values.get(2), values.get(3)));
        }

        public boolean overlaps(Area other) {
            return minX <= other.maxX && other.minX <= maxX && minZ <= other.maxZ && other.minZ <= maxZ;
        }

        /** This area turned about the origin, as a structure piece turns, and moved by {@code dx, dz}. */
        public Area turned(Rotation rotation, int dx, int dz) {
            BlockPos a = new BlockPos(minX, 0, minZ).rotate(rotation);
            BlockPos b = new BlockPos(maxX, 0, maxZ).rotate(rotation);
            return new Area(Math.min(a.getX(), b.getX()) + dx, Math.min(a.getZ(), b.getZ()) + dz,
                    Math.max(a.getX(), b.getX()) + dx, Math.max(a.getZ(), b.getZ()) + dz);
        }
    }

    /** Every rectangle this keeps clear around a site at {@code siteChunk}, in world blocks, for the four turns. */
    public List<Area> worldAreas(ChunkPos siteChunk) {
        return areas.stream()
                .flatMap(area -> java.util.Arrays.stream(Rotation.values())
                        .map(rotation -> area.turned(rotation, siteChunk.getMinBlockX(), siteChunk.getMinBlockZ())))
                .toList();
    }

    /**
     * The ground a structure starting at {@code chunk} may take: {@code footprint} blocks around the corner of its chunk,
     * where its start piece sits, every way.
     */
    public static Area footprint(ChunkPos chunk, int footprint) {
        return new Area(chunk.getMinBlockX() - footprint, chunk.getMinBlockZ() - footprint,
                chunk.getMinBlockX() + footprint, chunk.getMinBlockZ() + footprint);
    }

    /** Whether a structure starting at {@code chunk} leaves every listed site that this world has free. */
    public static boolean clear(ChunkPos chunk, int footprint, List<KeepClear> keepClear, Map<String, ChunkPos> sites) {
        Area taken = footprint(chunk, footprint);
        for (KeepClear rule : keepClear) {
            ChunkPos site = sites.get(rule.site());
            if (site != null && rule.worldAreas(site).stream().anyMatch(taken::overlaps)) {
                return false;
            }
        }
        return true;
    }
}
