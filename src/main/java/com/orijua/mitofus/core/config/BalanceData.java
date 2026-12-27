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

    /** The same for a registry with one entry per subject, such as {@code boss/<id>.json}: entry {@code id}, or {@code fallback}. */
    static <T> T current(ResourceKey<Registry<T>> registry, ResourceLocation id, T fallback) {
        if (FMLEnvironment.dist == null) {
            return fallback;
        }
        return Definitions.get(registry, id).orElse(fallback);
    }

    /** Any whole number that fits an int; the record's own constructor then checks the range that matters. */
    static final Codec<Integer> WHOLE = whole(Integer.MIN_VALUE, Integer.MAX_VALUE);

    /**
     * A whole number between {@code min} and {@code max}. Unlike {@link Codec#INT}, which cuts 3.7 down to 3 without a word, a
     * fraction (or a number outside the limits) is an error.
     */
    static Codec<Integer> whole(int min, int max) {
        return Codec.DOUBLE.comapFlatMap(value -> value == Math.rint(value) && value >= min && value <= max
                        ? DataResult.success((int) (double) value)
                        : DataResult.error(() -> "must be a whole number between " + min + " and " + max + ": " + value),
                Integer::doubleValue);
    }

    /** The same for a long (the limits stay far below 2^53, where a double is still exact). */
    static Codec<Long> wholeLong(long min, long max) {
        return Codec.DOUBLE.comapFlatMap(value -> value == Math.rint(value) && value >= min && value <= max
                        ? DataResult.success((long) (double) value)
                        : DataResult.error(() -> "must be a whole number between " + min + " and " + max + ": " + value),
                Long::doubleValue);
    }

    /** Refuses a precision from which something starts to grow up to 1, unless it is from 0 to below 1: at 1 there is no room to grow. */
    static void checkStart(String name, double value) {
        if (!(value >= 0 && value < 1)) {
            throw new IllegalArgumentException(name + " must be from 0 to below 1: " + value);
        }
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
