package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;

import java.util.List;

/**
 * What a farmer's crops are like: the chance of a Select one and what it adds as food. Each crop has its own entry; the potato is the
 * only one so far. The XP of a harvest is not here but in {@code job_xp/farmer.json} ({@link JobXpBalance}).
 */
public record FarmingBalance(Potato potato) {
    /**
     * @param bands                the chance of Select by the farmer's earned level (see {@link SelectBand})
     * @param bakedExtraSaturation the share of an ordinary baked potato's saturation that a Select one adds: 0.2 is 20% more
     */
    public record Potato(List<SelectBand> bands, double bakedExtraSaturation) {
        static final Codec<Potato> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                SelectBand.CODEC.listOf().fieldOf("bands").forGetter(Potato::bands),
                Codec.DOUBLE.fieldOf("baked_extra_saturation").forGetter(Potato::bakedExtraSaturation)
        ).apply(instance, Potato::new));

        public Potato {
            bands = SelectBand.checked(bands);
            // Written so that NaN is refused too.
            if (!(bakedExtraSaturation >= 0 && bakedExtraSaturation <= 1)) {
                throw new IllegalArgumentException("baked_extra_saturation must be between 0 and 1: " + bakedExtraSaturation);
            }
        }

        /** The chance of Select, in percent, of a plant harvested by a farmer of this earned level (0 without the job). */
        public double chance(int level) {
            return SelectBand.at(bands, level);
        }

        /** Whether the potatoes of a plant are Select, from one {@code roll} in [0, 1). */
        public boolean select(int level, double roll) {
            return SelectBand.hit(chance(level), roll);
        }
    }

    public static final FarmingBalance DEFAULT = new FarmingBalance(new Potato(List.of(
            new SelectBand(0, 0),
            new SelectBand(1, 8),
            new SelectBand(25, 18),
            new SelectBand(50, 28),
            new SelectBand(75, 38),
            new SelectBand(100, 45)),
            0.2));

    /** The shape of {@code data/mitofus/mitofus/farming/default.json}. */
    public static final Codec<FarmingBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            Potato.CODEC.fieldOf("potato").forGetter(FarmingBalance::potato)
    ).apply(instance, FarmingBalance::new)));

    /** The numbers in force (see {@link BalanceData}). */
    public static FarmingBalance current() {
        return BalanceData.current(ModDatapackRegistries.FARMING, DEFAULT);
    }
}
