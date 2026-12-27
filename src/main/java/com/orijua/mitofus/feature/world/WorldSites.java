package com.orijua.mitofus.feature.world;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.RandomState;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The one-per-world structures' sites of each running world, by seed and site name: {@link WorldSitePlacement} only knows
 * the seed. A new world gets the fixed sites of {@code sites.json} ({@link MitofusSites}, the same in every seed) when it
 * is created ({@link StartingVillage}) and saves them ({@link WorldSitesData}); an older world keeps the ones its search
 * gave it.
 * All of them are in the Mitofus dimension; the other dimensions are {@linkplain #exclude excluded}.
 */
public final class WorldSites {
    /** Covadonga, the starting village. */
    public static final String COVADONGA = "covadonga";
    /** The Altamira Cave, with Sancho's rare book. */
    public static final String ALTAMIRA = "altamira";
    /** Conde Nuno's manor, near Covadonga. */
    public static final String TORRE_DEL_ORO = "torre_del_oro";
    /** The district of Eibar with Velasco's smithy. */
    public static final String EIBAR = "eibar";
    /** The Field of the Fallen, where the Lord of the Bones rises. */
    public static final String FIELD_OF_THE_FALLEN = "field_of_the_fallen";
    /** The Tarasca's Hollow, where La Tarasca digs out. */
    public static final String TARASCA_HOLLOW = "tarasca_hollow";
    /** The washing place on the western plains, where the lavandeira washes at night. */
    public static final String WASHING_PLACE = "washing_place";
    /** The Cuélebre's Cave on the snowy north coast, where the Cuélebre sleeps on its gold. */
    public static final String CUELEBRE_CAVE = "cuelebre_cave";

    private static final Map<Long, Map<String, ChunkPos>> SITES = new ConcurrentHashMap<>();
    /** Where a player lands in Covadonga (on its plaza), by seed. */
    private static final Map<Long, BlockPos> LANDINGS = new ConcurrentHashMap<>();
    /** The generators of the dimensions that are not Mitofus; they never place a site. Weak: a generator may go away. */
    private static final Set<RandomState> EXCLUDED = Collections.synchronizedSet(Collections.newSetFromMap(new WeakHashMap<>()));

    private WorldSites() {
    }

    public static Optional<ChunkPos> siteFor(long seed, String site) {
        return Optional.ofNullable(SITES.getOrDefault(seed, Map.of()).get(site));
    }

    /** Every site this world's seed has, by name (empty for a world without sites). */
    static Map<String, ChunkPos> sitesFor(long seed) {
        return Map.copyOf(SITES.getOrDefault(seed, Map.of()));
    }

    /** The village (Covadonga or Eibar) nearest to {@code pos} (Covadonga if neither is known). */
    public static String siteNear(ServerLevel level, BlockPos pos) {
        ChunkPos here = new ChunkPos(pos);
        String best = COVADONGA;
        long bestDistance = Long.MAX_VALUE;
        for (String site : new String[]{COVADONGA, EIBAR}) {
            Optional<ChunkPos> chunk = siteFor(level.getSeed(), site);
            if (chunk.isPresent()) {
                long dx = chunk.get().x - here.x;
                long dz = chunk.get().z - here.z;
                long distance = dx * dx + dz * dz;
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = site;
                }
            }
        }
        return best;
    }

    /** Also for tests: what a world with this seed would have saved. */
    public static void remember(long seed, String site, ChunkPos chunk) {
        SITES.computeIfAbsent(seed, key -> new ConcurrentHashMap<>()).put(site, chunk);
    }

    public static void forget(long seed, String site) {
        Map<String, ChunkPos> sites = SITES.get(seed);
        if (sites != null) {
            sites.remove(site);
        }
    }

    public static Optional<BlockPos> landingFor(long seed) {
        return Optional.ofNullable(LANDINGS.get(seed));
    }

    public static void rememberLanding(long seed, BlockPos landing) {
        LANDINGS.put(seed, landing);
    }

    public static void forgetLanding(long seed) {
        LANDINGS.remove(seed);
    }

    /** The overworld, Nether and End are the real world: their generators (by random state) place no site. */
    public static void exclude(RandomState generator) {
        EXCLUDED.add(generator);
    }

    static boolean isExcluded(RandomState generator) {
        return EXCLUDED.contains(generator);
    }

    static void clear() {
        SITES.clear();
        LANDINGS.clear();
        EXCLUDED.clear();
    }
}
