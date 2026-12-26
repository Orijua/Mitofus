package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.equipment.ItemRating;

import java.util.List;

/**
 * What a farmer's crops are like: the odds of each grade and what a grade adds as food. Each crop has its own entry; the potato is the
 * only one so far. The XP of a harvest is not here but in {@code job_xp/farmer.json} ({@link JobXpBalance}).
 */
public record FarmingBalance(Potato potato) {
    /**
     * @param bands                the odds by the farmer's earned level (see {@link GradeBand})
     * @param bakedExtraSaturation what a graded baked potato gives over an ordinary one
     */
    public record Potato(List<GradeBand> bands, ExtraSaturation bakedExtraSaturation) {
        static final Codec<Potato> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                GradeBand.CODEC.listOf().fieldOf("bands").forGetter(Potato::bands),
                ExtraSaturation.CODEC.fieldOf("baked_extra_saturation").forGetter(Potato::bakedExtraSaturation)
        ).apply(instance, Potato::new));

        public Potato {
            bands = GradeBand.checked(bands);
        }

        /** The odds of a plant harvested by a farmer of this earned level (0 without the job). */
        public GradeBand odds(int level) {
            return GradeBand.at(bands, level);
        }
    }

    /** The share of an ordinary one's saturation that each grade adds: 0.1 is 10% more. A better grade never gives less. */
    public record ExtraSaturation(double rare, double epic, double exceptional) {
        static final Codec<ExtraSaturation> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.fieldOf("rare").forGetter(ExtraSaturation::rare),
                Codec.DOUBLE.fieldOf("epic").forGetter(ExtraSaturation::epic),
                Codec.DOUBLE.fieldOf("exceptional").forGetter(ExtraSaturation::exceptional)
        ).apply(instance, ExtraSaturation::new));

        public ExtraSaturation {
            // Written so that NaN is refused too.
            if (!(rare >= 0 && rare <= epic && epic <= exceptional && exceptional <= 1)) {
                throw new IllegalArgumentException("the extra saturation must go up with the grade, from 0 to 1: " + rare + ", " + epic + ", " + exceptional);
            }
        }

        public double of(ItemRating grade) {
            return switch (grade) {
                case RARE -> rare;
                case EPIC -> epic;
                case EXCEPTIONAL -> exceptional;
                default -> 0;
            };
        }
    }

    public static final FarmingBalance DEFAULT = new FarmingBalance(new Potato(List.of(
            new GradeBand(0, 100, 0, 0, 0),
            new GradeBand(1, 92, 8, 0, 0),
            new GradeBand(25, 82, 16, 2, 0),
            new GradeBand(50, 72, 23, 5, 0),
            new GradeBand(75, 62, 29, 8, 1),
            new GradeBand(100, 55, 32, 11, 2)),
            new ExtraSaturation(0.1, 0.2, 0.3)));

    /** The shape of {@code data/mitofus/mitofus/farming/default.json}. */
    public static final Codec<FarmingBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            Potato.CODEC.fieldOf("potato").forGetter(FarmingBalance::potato)
    ).apply(instance, FarmingBalance::new)));

    /** The numbers in force (see {@link BalanceData}). */
    public static FarmingBalance current() {
        return BalanceData.current(ModDatapackRegistries.FARMING, DEFAULT);
    }
}
