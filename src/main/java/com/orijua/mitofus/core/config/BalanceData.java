package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.Definitions;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.loading.FMLEnvironment;

/**
 * Where a group of tunable numbers lives: one JSON file, {@code data/mitofus/mitofus/<group>/default.json}, in a datapack
 * registry of its own. The registry reaches the clients when they join and again after every {@code /reload} (see
 * {@code ReloadableDefinitions}), so both sides read the same numbers. With no world loaded, or no file, the record's own
 * {@code DEFAULT} applies.
 */
public final class BalanceData {
    /** The one entry of every balance registry. */
    public static final ResourceLocation ID = Mitofus.id("default");

    private BalanceData() {
    }

    /** The numbers in force now for {@code registry}, or {@code fallback} when there is none. */
    static <T> T current(ResourceKey<Registry<T>> registry, T fallback) {
        if (FMLEnvironment.dist == null) {
            return fallback; // no game running at all (unit tests)
        }
        return Definitions.get(registry, ID).orElse(fallback);
    }

    /**
     * A codec whose records check their own numbers in the constructor: the {@link IllegalArgumentException} that rejects an
     * out-of-range value becomes an ordinary decoding error naming the value, so a bad file is reported and refused like any other.
     */
    static <T> Codec<T> checked(Codec<T> codec) {
        return new Codec<>() {
            @Override
            public <O> DataResult<com.mojang.datafixers.util.Pair<T, O>> decode(DynamicOps<O> ops, O input) {
                try {
                    return codec.decode(ops, input);
                } catch (IllegalArgumentException e) {
                    return DataResult.error(e::getMessage);
                }
            }

            @Override
            public <O> DataResult<O> encode(T input, DynamicOps<O> ops, O prefix) {
                return codec.encode(input, ops, prefix);
            }
        };
    }
}
