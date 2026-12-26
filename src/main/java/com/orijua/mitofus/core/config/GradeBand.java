package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.feature.equipment.ItemRating;

import java.util.List;

/**
 * The odds of each grade of a job's product from an earned level on, in percent; they add up to 100. A product is Common, Rare, Epic or
 * Exceptional. Each job has its own list of bands in its own file: only the shape and the checks are shared.
 */
public record GradeBand(int level, double common, double rare, double epic, double exceptional) {
    /** The best grade a product can have. */
    public static final ItemRating BEST = ItemRating.EXCEPTIONAL;

    static final Codec<GradeBand> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BalanceData.whole(0, 1000).fieldOf("level").forGetter(GradeBand::level),
            Codec.DOUBLE.fieldOf("common").forGetter(GradeBand::common),
            Codec.DOUBLE.fieldOf("rare").forGetter(GradeBand::rare),
            Codec.DOUBLE.fieldOf("epic").forGetter(GradeBand::epic),
            Codec.DOUBLE.fieldOf("exceptional").forGetter(GradeBand::exceptional)
    ).apply(instance, GradeBand::new));

    public GradeBand {
        for (double share : new double[]{common, rare, epic, exceptional}) {
            // Written so that NaN is refused too.
            if (!(share >= 0 && share <= 100)) {
                throw new IllegalArgumentException("a chance must be between 0 and 100: " + share);
            }
        }
        if (Math.abs(common + rare + epic + exceptional - 100) > 1e-6) {
            throw new IllegalArgumentException("the chances of level " + level + " must add up to 100");
        }
    }

    /** {@code bands} if they are in ascending level, the first one is level 0 and all Common, and none is worse than the one before. */
    static List<GradeBand> checked(List<GradeBand> bands) {
        if (bands.isEmpty() || bands.getFirst().level() != 0 || bands.getFirst().common() != 100) {
            throw new IllegalArgumentException("the first band must be level 0 and all Common");
        }
        for (int i = 1; i < bands.size(); i++) {
            GradeBand before = bands.get(i - 1);
            GradeBand band = bands.get(i);
            if (band.level() <= before.level()) {
                throw new IllegalArgumentException("the bands must be in ascending level: " + band.level() + " after " + before.level());
            }
            for (ItemRating grade : List.of(ItemRating.RARE, ItemRating.EPIC, ItemRating.EXCEPTIONAL)) {
                if (band.atLeast(grade) < before.atLeast(grade) - 1e-6) {
                    throw new IllegalArgumentException("level " + band.level() + " has worse odds than level " + before.level());
                }
            }
        }
        return List.copyOf(bands);
    }

    /** The band in force at this earned level (0 without the job). */
    static GradeBand at(List<GradeBand> bands, int level) {
        GradeBand band = bands.getFirst();
        for (GradeBand next : bands) {
            if (next.level() <= level) {
                band = next;
            }
        }
        return band;
    }

    /** The chance of {@code grade} or a better one. */
    double atLeast(ItemRating grade) {
        return switch (grade) {
            case COMMON -> 100;
            case RARE -> rare + epic + exceptional;
            case EPIC -> epic + exceptional;
            case EXCEPTIONAL -> exceptional;
            default -> 0;
        };
    }

    /** The grade that one {@code roll} in [0, 1) gives: the lowest rolls are the best. */
    public ItemRating grade(double roll) {
        for (ItemRating grade : List.of(ItemRating.EXCEPTIONAL, ItemRating.EPIC, ItemRating.RARE)) {
            if (roll * 100 < atLeast(grade)) {
                return grade;
            }
        }
        return ItemRating.COMMON;
    }

    /** Up to {@code points} moved from Common to the grades this band already has, in proportion to their own chances. */
    GradeBand raised(double points) {
        double better = rare + epic + exceptional;
        double moved = Math.clamp(points, 0, common);
        if (better <= 0 || moved <= 0) {
            return this;
        }
        double factor = 1 + moved / better;
        return new GradeBand(level, common - moved, rare * factor, epic * factor, exceptional * factor);
    }
}
