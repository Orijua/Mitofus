package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * From an earned {@code level} on, the {@code chance}, in percent, that a job's product comes out with this {@code rank}; otherwise it is
 * ordinary. Each job has its own list of bands in its own file: only the shape and the checks are shared.
 */
public record RankBand(int level, MaterialRank rank, double chance) {
    static final Codec<RankBand> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BalanceData.whole(1, 1000).fieldOf("level").forGetter(RankBand::level),
            MaterialRank.CODEC.fieldOf("rank").forGetter(RankBand::rank),
            Codec.DOUBLE.fieldOf("chance").forGetter(RankBand::chance)
    ).apply(instance, RankBand::new));

    /** The trial table: a new rank at levels 1, 25, 50 and 100, and at 75 only a better chance. */
    static final List<RankBand> DEFAULT = List.of(
            new RankBand(1, MaterialRank.FINE, 8),
            new RankBand(25, MaterialRank.SELECT, 18),
            new RankBand(50, MaterialRank.SUPERIOR, 28),
            new RankBand(75, MaterialRank.SUPERIOR, 38),
            new RankBand(100, MaterialRank.MASTERWORK, 45));

    public RankBand {
        // Written so that NaN is refused too.
        if (!(chance >= 0 && chance <= 100)) {
            throw new IllegalArgumentException("a chance must be between 0 and 100: " + chance);
        }
    }

    /** {@code bands} if they are in ascending level and none has a lower rank or a worse chance than the one before. */
    static List<RankBand> checked(List<RankBand> bands) {
        for (int i = 1; i < bands.size(); i++) {
            RankBand before = bands.get(i - 1);
            RankBand band = bands.get(i);
            if (band.level <= before.level) {
                throw new IllegalArgumentException("the bands must be in ascending level: " + band.level + " after " + before.level);
            }
            if (band.chance < before.chance || band.rank.compareTo(before.rank) < 0) {
                throw new IllegalArgumentException("level " + band.level + " is worse than level " + before.level);
            }
        }
        return List.copyOf(bands);
    }

    /** The band in force at this earned level, or empty below the first one (0 without the job). */
    static Optional<RankBand> at(List<RankBand> bands, int level) {
        return bands.stream().filter(band -> band.level <= level).reduce((before, band) -> band);
    }

    /** The rank of a product from one {@code roll} in [0, 1), or empty if it is ordinary: the lowest rolls have it. */
    static Optional<MaterialRank> roll(List<RankBand> bands, int level, double extraChance, double roll) {
        return at(bands, level).filter(band -> roll * 100 < band.chanceWith(extraChance)).map(RankBand::rank);
    }

    /** The chance with {@code extra} points, which add nothing where there is no chance. */
    double chanceWith(double extra) {
        return chance <= 0 ? 0 : Math.min(100, chance + extra);
    }

    /** {@code byRank} if it has every rank and no rank is worth less than the one before. */
    static <N extends Number> Map<MaterialRank, N> ascending(String name, Map<MaterialRank, N> byRank) {
        double before = 0;
        for (MaterialRank rank : MaterialRank.values()) {
            N value = byRank.get(rank);
            if (value == null || !(value.doubleValue() >= before)) {
                throw new IllegalArgumentException(name + " needs every rank, none worth less than the one before: " + rank.getSerializedName() + " is " + value);
            }
            before = value.doubleValue();
        }
        return Map.copyOf(byRank);
    }
}
