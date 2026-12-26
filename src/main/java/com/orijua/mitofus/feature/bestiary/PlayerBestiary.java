package com.orijua.mitofus.feature.bestiary;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The species a player has studied, in the order they did, each with the elements seen on it, and whether the one hint
 * about studying was shown. Immutable and bounded; only {@link Bestiary} writes it, on the server.
 */
public record PlayerBestiary(List<Species> species, boolean hinted) {
    public static final int MAX_SPECIES = 512;
    public static final int MAX_ELEMENTS = 16;
    public static final PlayerBestiary EMPTY = new PlayerBestiary(List.of(), false);

    /** A studied species (its entity type id) and the elements seen on the individuals studied; none for a neutral one. */
    public record Species(ResourceLocation id, List<ResourceLocation> elements) {
        public Species {
            elements = List.copyOf(elements);
        }

        static final Codec<Species> CODEC = RecordCodecBuilder.<Species>create(instance -> instance.group(
                ResourceLocation.CODEC.fieldOf("id").forGetter(Species::id),
                ResourceLocation.CODEC.listOf(0, MAX_ELEMENTS).optionalFieldOf("elements", List.of()).forGetter(Species::elements)
        ).apply(instance, Species::new)).validate(species -> species.elements().stream().distinct().count() == species.elements().size()
                ? DataResult.success(species) : DataResult.error(() -> "repeated element in " + species.id()));
    }

    public PlayerBestiary {
        species = List.copyOf(species);
    }

    /** Repeated species are refused: they would count twice towards what studying unlocks. */
    public static final Codec<PlayerBestiary> CODEC = RecordCodecBuilder.<PlayerBestiary>create(instance -> instance.group(
            Species.CODEC.listOf(0, MAX_SPECIES).optionalFieldOf("species", List.of()).forGetter(PlayerBestiary::species),
            Codec.BOOL.optionalFieldOf("hinted", false).forGetter(PlayerBestiary::hinted)
    ).apply(instance, PlayerBestiary::new)).validate(bestiary -> bestiary.species().stream().map(Species::id).distinct().count() == bestiary.species().size()
            ? DataResult.success(bestiary) : DataResult.error(() -> "repeated species"));

    public static final StreamCodec<ByteBuf, PlayerBestiary> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    /** How many distinct species were studied. */
    public int count() {
        return species.size();
    }

    public Optional<Species> find(ResourceLocation id) {
        return species.stream().filter(entry -> entry.id().equals(id)).findFirst();
    }

    /** Whether an individual of species {@code id} with {@code element} was studied. */
    public boolean hasSeen(ResourceLocation id, ResourceLocation element) {
        return find(id).filter(entry -> entry.elements().contains(element)).isPresent();
    }

    /** This plus an individual of species {@code id}; the same object when it teaches nothing new or there is no room. */
    public PlayerBestiary with(ResourceLocation id, Optional<ResourceLocation> element) {
        List<Species> next = new ArrayList<>(species);
        for (int i = 0; i < next.size(); i++) {
            Species known = next.get(i);
            if (known.id().equals(id)) {
                if (element.isEmpty() || known.elements().contains(element.get()) || known.elements().size() >= MAX_ELEMENTS) {
                    return this;
                }
                List<ResourceLocation> elements = new ArrayList<>(known.elements());
                elements.add(element.get());
                next.set(i, new Species(id, elements));
                return new PlayerBestiary(next, hinted);
            }
        }
        if (next.size() >= MAX_SPECIES) {
            return this;
        }
        next.add(new Species(id, element.stream().toList()));
        return new PlayerBestiary(next, hinted);
    }

    public PlayerBestiary withHint() {
        return new PlayerBestiary(species, true);
    }
}
