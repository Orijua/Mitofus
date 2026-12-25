package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Predicate;

/**
 * The level range of ordinary hostile mobs inside Mitofus, by the biome they spawn in, until the final regions exist. A mob's
 * level never depends on the players nearby. Biomes point at named tiers by biome id or biome tag ({@code "#minecraft:is_ocean"}),
 * as in {@code mob_type/default.json}: a biome id wins over a tag, overlapping tags are tried in key order, and a biome with no
 * entry takes {@code defaultTier}.
 *
 * @param tiers                  tier name to its level range and whether random elites spawn there
 * @param defaultTier            the tier of a biome with no entry
 * @param biomes                 biome id, or {@code #} and a biome tag, to a tier name
 * @param eliteHeadroomPercent   a random elite may roll up to the tier maximum plus this percentage of it (rounded down)...
 * @param eliteHeadroomMinLevels ...and at least this many levels above the maximum
 */
public record BiomeLevelBalance(Map<String, Tier> tiers, String defaultTier, Map<String, String> biomes,
                                int eliteHeadroomPercent, int eliteHeadroomMinLevels) {
    public static final int MAX_HEADROOM = 1000;

    /** A tier: the normal level range, both ends included, and whether ordinary random elites spawn there. */
    public record Tier(OutsideBalance.LevelRange levels, boolean randomElites) {
        static final Codec<Tier> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
                BalanceData.WHOLE.fieldOf("min_level").forGetter(tier -> tier.levels().minLevel()),
                BalanceData.WHOLE.fieldOf("max_level").forGetter(tier -> tier.levels().maxLevel()),
                Codec.BOOL.optionalFieldOf("random_elites", true).forGetter(Tier::randomElites)
        ).apply(instance, (min, max, elites) -> new Tier(new OutsideBalance.LevelRange(min, max), elites))));
    }

    /** The pilot table (Orijua, 2026-12-14 and 2026-12-15); the shipped {@code biome_level/default.json} says the same. */
    public static final BiomeLevelBalance DEFAULT = new BiomeLevelBalance(
            Map.of("starter", new Tier(new OutsideBalance.LevelRange(1, 5), false),
                    "ordinary", new Tier(new OutsideBalance.LevelRange(6, 12), true),
                    "rough", new Tier(new OutsideBalance.LevelRange(13, 20), true)),
            "ordinary",
            Map.of("minecraft:plains", "starter",
                    "minecraft:sunflower_plains", "starter",
                    "minecraft:meadow", "starter",
                    "minecraft:dark_forest", "rough",
                    "minecraft:jagged_peaks", "rough",
                    "minecraft:frozen_peaks", "rough",
                    "minecraft:stony_peaks", "rough"),
            10, 2);

    public BiomeLevelBalance {
        if (tiers.isEmpty()) {
            throw new IllegalArgumentException("biome levels need at least one tier");
        }
        if (!tiers.containsKey(defaultTier)) {
            throw new IllegalArgumentException("default_tier is not a tier: " + defaultTier);
        }
        for (Map.Entry<String, String> entry : biomes.entrySet()) {
            if (!tiers.containsKey(entry.getValue())) {
                throw new IllegalArgumentException("biome " + entry.getKey() + " names no tier: " + entry.getValue());
            }
        }
        if (eliteHeadroomPercent < 0 || eliteHeadroomPercent > MAX_HEADROOM || eliteHeadroomMinLevels < 0 || eliteHeadroomMinLevels > MAX_HEADROOM) {
            throw new IllegalArgumentException("elite headroom must be between 0 and " + MAX_HEADROOM + ": "
                    + eliteHeadroomPercent + "%, " + eliteHeadroomMinLevels + " levels");
        }
        tiers = Map.copyOf(tiers);
        // Sorted, so that when two tags of one biome disagree the answer is always the same.
        biomes = new TreeMap<>(biomes);
    }

    /** The shape of {@code data/mitofus/mitofus/biome_level/default.json}. */
    public static final Codec<BiomeLevelBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(Codec.STRING, Tier.CODEC).fieldOf("tiers").forGetter(BiomeLevelBalance::tiers),
            Codec.STRING.fieldOf("default_tier").forGetter(BiomeLevelBalance::defaultTier),
            Codec.unboundedMap(MobElementBalance.BIOME_KEY, Codec.STRING).optionalFieldOf("biomes", Map.of()).forGetter(BiomeLevelBalance::biomes),
            BalanceData.WHOLE.fieldOf("elite_headroom_percent").forGetter(BiomeLevelBalance::eliteHeadroomPercent),
            BalanceData.WHOLE.fieldOf("elite_headroom_min_levels").forGetter(BiomeLevelBalance::eliteHeadroomMinLevels)
    ).apply(instance, BiomeLevelBalance::new)));

    /**
     * The tier of biome {@code biome}: the biome id's entry, else the first matching tag (in key order), else the default;
     * {@code inTag} says whether the biome is in a tag.
     */
    public Tier tier(Optional<ResourceLocation> biome, Predicate<ResourceLocation> inTag) {
        if (biome.isPresent()) {
            String byId = biomes.get(biome.get().toString());
            if (byId != null) {
                return tiers.get(byId);
            }
        }
        for (Map.Entry<String, String> entry : biomes.entrySet()) {
            if (entry.getKey().startsWith("#") && inTag.test(ResourceLocation.parse(entry.getKey().substring(1)))) {
                return tiers.get(entry.getValue());
            }
        }
        return tiers.get(defaultTier);
    }

    /** The highest level a random elite may roll in a tier whose normal maximum is {@code maxLevel}. */
    public int eliteCeiling(int maxLevel) {
        return maxLevel + Math.max(eliteHeadroomMinLevels, maxLevel * eliteHeadroomPercent / 100);
    }

    /** Set only inside {@link #withOverride}; read by {@link #current()} before the data. */
    private static volatile BiomeLevelBalance override;

    /** The table in force (see {@link BalanceData}), or {@link #DEFAULT} before a world is loaded. */
    public static BiomeLevelBalance current() {
        if (override != null) {
            return override;
        }
        return BalanceData.current(ModDatapackRegistries.BIOME_LEVEL, DEFAULT);
    }

    /** For game tests: {@link #current()} returns {@code table} while {@code action} runs, then the data again. */
    public static void withOverride(BiomeLevelBalance table, Runnable action) {
        BiomeLevelBalance previous = override;
        override = table;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }
}
