package com.orijua.mitofus.feature.world;

import com.orijua.mitofus.Mitofus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Covadonga, the starting village of the Mitofus dimension. The dimension's (0, 0) is Covadonga's pixel on map
 * ({@link MitofusMapData}), in its plains. Mitofus is a world with a known map, so it is the same in every
 * new world: when the dimension first loads in a new world, it gets the fixed sites of {@code mitofus_map/west/sites.json}
 * ({@link MitofusSites}): Covadonga at (0, 0), the Altamira Cave on the snowy north coast ({@link Altamira}), Earl
 * Nuno's manor near Covadonga ({@link TorreDelOro}) and Eibar at its place on the map, west-northwest of Covadonga
 * ({@link Eibar}), whatever the seed. They are saved with the landing spot on Covadonga's square, by the well, where a
 * player entering Mitofus starts. They then generate there with the terrain, like any village
 * ({@link WorldSitePlacement}).
 * <p>
 * The fixed sites were chosen once, by a search over the map that every world ran before 2026-11-07 (Covadonga nearest
 * (0, 0) on dry plains, the rest from it); that search is gone and {@code sites.json} keeps its result. They are chosen
 * only once per world (it is remembered); worlds created before keep the sites that search gave them, and worlds created
 * before the dimension have none.
 */
public final class StartingVillage {
    private static final ResourceKey<Structure> VILLAGE = ResourceKey.create(Registries.STRUCTURE, Covadonga.STRUCTURE);

    private StartingVillage() {
    }

    /** Where the village is and where the player lands. */
    public record Site(ChunkPos chunk, BlockPos spawn) {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(StartingVillage::onLevelLoad);
        gameBus.addListener(StartingVillage::onServerStopped);
    }

    /**
     * The real world's dimensions place no site. The Mitofus dimension: its saved sites have to be known before its
     * chunks generate, and a new world gets them now.
     */
    private static void onLevelLoad(LevelEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (!MitofusWorld.is(level)) {
            WorldSites.exclude(level.getChunkSource().randomState());
            return;
        }
        WorldSitesData data = WorldSitesData.get(level.getServer().overworld());
        long seed = level.getSeed();
        if (!data.chosen()) {
            ServerChunkCache chunks = level.getChunkSource();
            Chosen chosen = choose(level.registryAccess(), chunks.getGenerator(), chunks.randomState(), level.getStructureManager(), seed, level);
            chosen.sites().forEach(data::setSite);
            chosen.landing().ifPresent(data::setLanding);
            chosen.sites().forEach((name, site) -> Mitofus.LOGGER.info("Mitofus site {} at chunk {}", name, site));
            data.markChosen();
        }
        data.sites().forEach((name, site) -> WorldSites.remember(seed, name, site));
        data.landing().ifPresent(landing -> WorldSites.rememberLanding(seed, landing));
    }

    /** The sites a new Mitofus world gets, and where a player lands in Covadonga. */
    public record Chosen(Map<String, ChunkPos> sites, Optional<BlockPos> landing) {
    }

    /**
     * The sites of every new world: the fixed ones of {@link MitofusSites#west}, the same in every seed, and the landing
     * on Covadonga's square (the village's layout, and so the exact landing, still follows the seed; if the village does not
     * assemble, the surface in the middle of its chunk). Only reads the terrain noise: nothing is placed.
     */
    public static Chosen choose(RegistryAccess registries, ChunkGenerator generator, RandomState random, StructureTemplateManager templates,
                                long seed, LevelHeightAccessor height) {
        return fixed(MitofusSites.west(), registries, generator, random, templates, seed, height);
    }

    /** {@link #choose} with these sites. Without Covadonga, no sites at all. */
    public static Chosen fixed(MitofusSites fixed, RegistryAccess registries, ChunkGenerator generator, RandomState random,
                               StructureTemplateManager templates, long seed, LevelHeightAccessor height) {
        Optional<ChunkPos> village = fixed.get(WorldSites.COVADONGA);
        if (village.isEmpty()) {
            Mitofus.LOGGER.warn("The fixed Mitofus sites have no Covadonga; this world has no starting village");
            return new Chosen(Map.of(), Optional.empty());
        }
        ChunkPos chunk = village.get();
        BlockPos landing = villageAt(registries, generator, random, templates, seed, height, chunk).map(Site::spawn).orElseGet(() -> {
            Mitofus.LOGGER.warn("Covadonga does not assemble at its fixed chunk {}; landing in the middle of it", chunk);
            int x = chunk.getMiddleBlockX();
            int z = chunk.getMiddleBlockZ();
            return new BlockPos(x, generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, height, random), z);
        });
        return new Chosen(new LinkedHashMap<>(fixed.all()), Optional.of(landing));
    }

    private static void onServerStopped(ServerStoppedEvent event) {
        WorldSites.clear();
    }

    /**
     * The village at this chunk, if it assembles there (its biome check included) with every piece on dry land, and the
     * spawn on its square. Empty if the generator doesn't have it. Only reads the terrain noise.
     */
    public static Optional<Site> villageAt(RegistryAccess registries, ChunkGenerator generator, RandomState random,
                                           StructureTemplateManager templates, long seed, LevelHeightAccessor height, ChunkPos chunk) {
        Structure village = registries.registryOrThrow(Registries.STRUCTURE).get(VILLAGE);
        return village == null ? Optional.empty() : villageAt(village, registries, generator, random, templates, seed, height, chunk);
    }

    private static Optional<Site> villageAt(Structure village, RegistryAccess registries, ChunkGenerator generator, RandomState random,
                                            StructureTemplateManager templates, long seed, LevelHeightAccessor height, ChunkPos chunk) {
        return startAt(village, registries, generator, random, templates, seed, height, chunk)
                .map(start -> new Site(chunk, spawnOnSquare(start.getPieces().getFirst().getBoundingBox())));
    }

    /** The village that would generate at {@code chunk} with its pieces all on dry land, if it fits there (tests read its layout). */
    public static Optional<StructureStart> startAt(RegistryAccess registries, ChunkGenerator generator, RandomState random,
                                                   StructureTemplateManager templates, long seed, LevelHeightAccessor height, ChunkPos chunk) {
        Structure village = registries.registryOrThrow(Registries.STRUCTURE).get(VILLAGE);
        return village == null ? Optional.empty() : startAt(village, registries, generator, random, templates, seed, height, chunk);
    }

    private static Optional<StructureStart> startAt(Structure village, RegistryAccess registries, ChunkGenerator generator,
                                                    RandomState random, StructureTemplateManager templates, long seed,
                                                    LevelHeightAccessor height, ChunkPos chunk) {
        StructureStart start = village.generate(registries, generator, generator.getBiomeSource(), random, templates, seed, chunk, 0,
                height, village.biomes()::contains);
        if (start.isValid() && start.getPieces().stream().allMatch(piece -> SiteTerrain.onDryLand(piece, generator, random, height))) {
            return Optional.of(start);
        }
        return Optional.empty();
    }

    /** Three blocks east of the well in the middle of the square: open floor however the square is turned. */
    private static BlockPos spawnOnSquare(BoundingBox square) {
        BlockPos middle = square.getCenter();
        return new BlockPos(middle.getX() + 3, square.minY() + 1, middle.getZ());
    }
}
