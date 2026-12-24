package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;

/**
 * The chance, in percent, that a job's product comes out Select from an earned level on. A material that stacks has two qualities:
 * normal, the game's own item, and Select. Each job has its own list of bands in its own file: only the shape and the checks are shared.
 */
public record SelectBand(int level, double chance) {
    static final Codec<SelectBand> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BalanceData.whole(0, 1000).fieldOf("level").forGetter(SelectBand::level),
            Codec.DOUBLE.fieldOf("select").forGetter(SelectBand::chance)
    ).apply(instance, SelectBand::new));

    public SelectBand {
        // Written so that NaN is refused too.
        if (!(chance >= 0 && chance <= 100)) {
            throw new IllegalArgumentException("a chance must be between 0 and 100: " + chance);
        }
    }

    /** {@code bands} if they are in ascending level, the first one is level 0 with no chance, and none is worse than the one before. */
    static List<SelectBand> checked(List<SelectBand> bands) {
        if (bands.isEmpty() || bands.getFirst().level() != 0 || bands.getFirst().chance() != 0) {
            throw new IllegalArgumentException("the first band must be level 0 with no chance of Select");
        }
        for (int i = 1; i < bands.size(); i++) {
            SelectBand before = bands.get(i - 1);
            SelectBand band = bands.get(i);
            if (band.level() <= before.level()) {
                throw new IllegalArgumentException("the bands must be in ascending level: " + band.level() + " after " + before.level());
            }
            if (band.chance() < before.chance()) {
                throw new IllegalArgumentException("level " + band.level() + " has worse odds than level " + before.level());
            }
        }
        return List.copyOf(bands);
    }

    /** The chance in force at this earned level (0 without the job). */
    static double at(List<SelectBand> bands, int level) {
        double chance = 0;
        for (SelectBand band : bands) {
            if (band.level() <= level) {
                chance = band.chance();
            }
        }
        return chance;
    }

    /** Whether one {@code roll} in [0, 1) is Select with this chance: the lowest rolls are. */
    static boolean hit(double chance, double roll) {
        return roll * 100 < chance;
    }
}
