package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import java.util.List;

/**
 * The tunable numbers of hostile mobs and loot outside the Mitofus dimension. Inside Mitofus a mob scales with the nearest
 * player ({@link MobBalance}); outside, its level comes from where it spawns, so the world gets harder further from spawn
 * and in the Nether and the End.
 *
 * @param overworld            level bands by horizontal distance from the world spawn, nearest first; the first starts at 0.
 *                             Any dimension that is not the Nether or the End uses them too
 * @param nether               the level range in the Nether
 * @param end                  the level range in the End
 * @param starterCapAbovePlayer a mob is never more than this many levels above the nearest player (within the usual
 *                             range), so a new player is not met by a wall; with no player near, the zone alone decides
 * @param lootMultiplier       outside Mitofus, the elite drop chance and the chance that a chest weapon or armour piece is
 *                             rated are multiplied by this (0 = never, 1 = as in Mitofus)
 */
public record OutsideBalance(List<Band> overworld, LevelRange nether, LevelRange end, int starterCapAbovePlayer, double lootMultiplier) {
    public static final int MAX_LEVEL = 1000;
    public static final int MAX_CAP = 1000;

    /** A range of mob levels, both ends included. */
    public record LevelRange(int minLevel, int maxLevel) {
        public LevelRange {
            if (minLevel < 1 || maxLevel > MAX_LEVEL || minLevel > maxLevel) {
                throw new IllegalArgumentException("a level range must have 1 <= min_level <= max_level <= " + MAX_LEVEL + ": " + minLevel + ".." + maxLevel);
            }
        }

        static final Codec<LevelRange> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
                BalanceData.WHOLE.fieldOf("min_level").forGetter(LevelRange::minLevel),
                BalanceData.WHOLE.fieldOf("max_level").forGetter(LevelRange::maxLevel)
        ).apply(instance, LevelRange::new)));
    }

    /** The overworld from {@code fromBlocks} blocks away from spawn up to the next band. */
    public record Band(int fromBlocks, LevelRange levels) {
        public Band {
            if (fromBlocks < 0) {
                throw new IllegalArgumentException("from_blocks must not be negative: " + fromBlocks);
            }
        }

        static final Codec<Band> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
                BalanceData.WHOLE.fieldOf("from_blocks").forGetter(Band::fromBlocks),
                BalanceData.WHOLE.fieldOf("min_level").forGetter(band -> band.levels().minLevel()),
                BalanceData.WHOLE.fieldOf("max_level").forGetter(band -> band.levels().maxLevel())
        ).apply(instance, (from, min, max) -> new Band(from, new LevelRange(min, max)))));
    }

    public static final OutsideBalance DEFAULT = new OutsideBalance(
            List.of(new Band(0, new LevelRange(1, 5)), new Band(1000, new LevelRange(5, 15)), new Band(3000, new LevelRange(10, 25))),
            new LevelRange(15, 30), new LevelRange(25, 40), 2, 0.5);

    public OutsideBalance {
        overworld = List.copyOf(overworld);
        if (overworld.isEmpty() || overworld.getFirst().fromBlocks() != 0) {
            throw new IllegalArgumentException("the overworld bands must start with one at from_blocks 0");
        }
        for (int i = 1; i < overworld.size(); i++) {
            if (overworld.get(i).fromBlocks() <= overworld.get(i - 1).fromBlocks()) {
                throw new IllegalArgumentException("the overworld bands must go from near to far: " + overworld.get(i).fromBlocks());
            }
        }
        if (starterCapAbovePlayer < 0 || starterCapAbovePlayer > MAX_CAP) {
            throw new IllegalArgumentException("starter_cap_above_player must be between 0 and " + MAX_CAP + ": " + starterCapAbovePlayer);
        }
        if (!(lootMultiplier >= 0.0 && lootMultiplier <= 1.0)) {
            throw new IllegalArgumentException("loot_multiplier must be between 0 and 1: " + lootMultiplier);
        }
    }

    /** The shape of {@code data/mitofus/mitofus/outside/default.json}. */
    public static final Codec<OutsideBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            Band.CODEC.listOf().fieldOf("overworld").forGetter(OutsideBalance::overworld),
            LevelRange.CODEC.fieldOf("nether").forGetter(OutsideBalance::nether),
            LevelRange.CODEC.fieldOf("end").forGetter(OutsideBalance::end),
            BalanceData.WHOLE.fieldOf("starter_cap_above_player").forGetter(OutsideBalance::starterCapAbovePlayer),
            Codec.DOUBLE.fieldOf("loot_multiplier").forGetter(OutsideBalance::lootMultiplier)
    ).apply(instance, OutsideBalance::new)));

    /** Set only inside {@link #withOverride}; read by {@link #current()} before the data. */
    private static volatile OutsideBalance override;

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static OutsideBalance current() {
        if (override != null) {
            return override;
        }
        return BalanceData.current(ModDatapackRegistries.OUTSIDE, DEFAULT);
    }

    /** For game tests: {@link #current()} returns {@code balance} while {@code action} runs, then the data again. */
    public static void withOverride(OutsideBalance balance, Runnable action) {
        OutsideBalance previous = override;
        override = balance;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }

    /** The overworld band for a spot {@code distance} blocks from spawn. */
    public LevelRange overworldAt(double distance) {
        LevelRange found = overworld.getFirst().levels();
        for (Band band : overworld) {
            if (distance >= band.fromBlocks()) {
                found = band.levels();
            }
        }
        return found;
    }
}
