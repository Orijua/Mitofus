package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Predicate;

/**
 * Which element a hostile mob takes (#403): fixed by its entity type, or else from the biome it spawns in, by biome id or
 * biome tag ({@code "#minecraft:is_ocean"}). Until the Iberia map exists the biome stands in for the region. A biome with no
 * entry gives no element.
 *
 * @param biomes   biome id, or {@code #} and a biome tag, to an element type id
 * @param entities entity type id to an element type id; wins over the biome
 */
public record MobElementBalance(Map<String, ResourceLocation> biomes, Map<ResourceLocation, ResourceLocation> entities) {
    /** With no data: no mob has an element. */
    public static final MobElementBalance DEFAULT = new MobElementBalance(Map.of(), Map.of());

    public MobElementBalance {
        // Sorted, so that when two tags of one biome disagree the answer is always the same.
        biomes = new TreeMap<>(biomes);
        entities = Map.copyOf(entities);
    }

    /** A biome id, or {@code #} and a biome tag id; shared with {@link BiomeLevelBalance}. */
    static final Codec<String> BIOME_KEY = Codec.STRING.validate(key -> ResourceLocation.tryParse(key.startsWith("#") ? key.substring(1) : key) != null
            ? DataResult.success(key) : DataResult.error(() -> "not a biome id or #tag: " + key));

    /** The shape of {@code data/mitofus/mitofus/mob_type/default.json}. */
    public static final Codec<MobElementBalance> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(BIOME_KEY, ResourceLocation.CODEC).optionalFieldOf("biomes", Map.of()).forGetter(MobElementBalance::biomes),
            Codec.unboundedMap(ResourceLocation.CODEC, ResourceLocation.CODEC).optionalFieldOf("entities", Map.of()).forGetter(MobElementBalance::entities)
    ).apply(instance, MobElementBalance::new));

    /**
     * The element of a mob of type {@code entity} in biome {@code biome}: the entity's own entry, else the biome id's, else
     * the first matching tag (in key order); {@code inTag} says whether the biome is in a tag.
     */
    public Optional<ResourceLocation> element(ResourceLocation entity, Optional<ResourceLocation> biome, Predicate<ResourceLocation> inTag) {
        ResourceLocation fixed = entities.get(entity);
        if (fixed != null) {
            return Optional.of(fixed);
        }
        if (biome.isPresent()) {
            ResourceLocation byId = biomes.get(biome.get().toString());
            if (byId != null) {
                return Optional.of(byId);
            }
        }
        for (Map.Entry<String, ResourceLocation> entry : biomes.entrySet()) {
            if (entry.getKey().startsWith("#") && inTag.test(ResourceLocation.parse(entry.getKey().substring(1)))) {
                return Optional.of(entry.getValue());
            }
        }
        return Optional.empty();
    }

    /** The table in force (see {@link BalanceData}), or none before a world is loaded. */
    public static MobElementBalance current() {
        return BalanceData.current(ModDatapackRegistries.MOB_TYPE, DEFAULT);
    }
}
