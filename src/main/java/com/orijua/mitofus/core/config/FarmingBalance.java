package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * What a farmer's crops are like: the chance of a better one and what it adds as food, and what is made from a herb. Each has its own
 * entry. The XP of a harvest is not here but in {@code job_xp/farmer.json} ({@link JobXpBalance}).
 *
 * @param rankedHarvestCueRestSeconds after the sound of a ranked harvest, how long the farmer hears no other; 0 plays it for every ranked plant
 * @param infusionNightVisionSeconds   how long the mountain thyme infusion gives Night Vision
 */
public record FarmingBalance(Potato potato, int rankedHarvestCueRestSeconds, int infusionNightVisionSeconds) {
    private static final int CUE_REST_SECONDS = 10;
    private static final int INFUSION_SECONDS = 30;

    /**
     * @param bands                the rank that comes out and its chance by the farmer's earned level (see {@link RankBand})
     * @param bakedExtraSaturation the share of an ordinary baked potato's saturation that each rank adds: 0.2 is 20% more
     */
    public record Potato(List<RankBand> bands, Map<MaterialRank, Double> bakedExtraSaturation) {
        static final Codec<Potato> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                RankBand.CODEC.listOf().fieldOf("bands").forGetter(Potato::bands),
                Codec.unboundedMap(MaterialRank.CODEC, Codec.DOUBLE).fieldOf("baked_extra_saturation").forGetter(Potato::bakedExtraSaturation)
        ).apply(instance, Potato::new));

        public Potato {
            bands = RankBand.checked(bands);
            bakedExtraSaturation = RankBand.ascending("baked_extra_saturation", bakedExtraSaturation);
            if (bakedExtraSaturation.get(MaterialRank.MASTERWORK) > 1) {
                throw new IllegalArgumentException("baked_extra_saturation must be 1 at most: " + bakedExtraSaturation);
            }
        }

        /**
         * The rank of the potatoes of a plant, from one {@code roll} in [0, 1), or empty if they are ordinary.
         *
         * @param level the earned farmer level, 0 without the job
         */
        public Optional<MaterialRank> rank(int level, double roll) {
            return RankBand.roll(bands, level, 0, roll);
        }
    }

    public static final FarmingBalance DEFAULT = new FarmingBalance(new Potato(RankBand.DEFAULT, Map.of(
            MaterialRank.FINE, 0.1, MaterialRank.SELECT, 0.2, MaterialRank.SUPERIOR, 0.3, MaterialRank.MASTERWORK, 0.4)), CUE_REST_SECONDS, INFUSION_SECONDS);

    /** The shape of {@code data/mitofus/mitofus/farming/default.json}. */
    public static final Codec<FarmingBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            Potato.CODEC.fieldOf("potato").forGetter(FarmingBalance::potato),
            BalanceData.whole(0, 3600).optionalFieldOf("ranked_harvest_cue_rest_seconds", CUE_REST_SECONDS).forGetter(FarmingBalance::rankedHarvestCueRestSeconds),
            BalanceData.whole(1, 3600).fieldOf("night_vision_seconds").codec().optionalFieldOf("mountain_thyme_infusion", INFUSION_SECONDS)
                    .forGetter(FarmingBalance::infusionNightVisionSeconds)
    ).apply(instance, FarmingBalance::new)));

    /** The numbers in force (see {@link BalanceData}). */
    public static FarmingBalance current() {
        return BalanceData.current(ModDatapackRegistries.FARMING, DEFAULT);
    }
}
