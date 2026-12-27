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
 * @param infusion                     the mountain thyme infusion. Its XP is in {@code job_xp/alchemist.json}
 */
public record FarmingBalance(Potato potato, int rankedHarvestCueRestSeconds, Infusion infusion) {
    private static final int CUE_REST_SECONDS = 10;

    /**
     * @param nightVisionSeconds       how long it gives Night Vision
     * @param bitterNightVisionSeconds the same for one left too long in the cauldron: no longer than a good one
     * @param steepSeconds             how long the leaf takes to reach its point over heat
     * @param pointSeconds             how long it stays there before it turns bitter
     */
    public record Infusion(int nightVisionSeconds, int bitterNightVisionSeconds, int steepSeconds, int pointSeconds) {
        static final Infusion DEFAULT = new Infusion(30, 15, 10, 10);
        static final Codec<Infusion> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BalanceData.whole(1, 3600).fieldOf("night_vision_seconds").forGetter(Infusion::nightVisionSeconds),
                BalanceData.whole(1, 3600).fieldOf("bitter_night_vision_seconds").forGetter(Infusion::bitterNightVisionSeconds),
                BalanceData.whole(1, 3600).fieldOf("steep_seconds").forGetter(Infusion::steepSeconds),
                BalanceData.whole(1, 3600).fieldOf("point_seconds").forGetter(Infusion::pointSeconds)
        ).apply(instance, Infusion::new));

        public Infusion {
            if (bitterNightVisionSeconds > nightVisionSeconds) {
                throw new IllegalArgumentException("bitter_night_vision_seconds must be night_vision_seconds at most: " + bitterNightVisionSeconds);
            }
        }
    }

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
            MaterialRank.FINE, 0.1, MaterialRank.SELECT, 0.2, MaterialRank.SUPERIOR, 0.3, MaterialRank.MASTERWORK, 0.4)), CUE_REST_SECONDS, Infusion.DEFAULT);

    /** The shape of {@code data/mitofus/mitofus/farming/default.json}. */
    public static final Codec<FarmingBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            Potato.CODEC.fieldOf("potato").forGetter(FarmingBalance::potato),
            BalanceData.whole(0, 3600).optionalFieldOf("ranked_harvest_cue_rest_seconds", CUE_REST_SECONDS).forGetter(FarmingBalance::rankedHarvestCueRestSeconds),
            Infusion.CODEC.optionalFieldOf("mountain_thyme_infusion", Infusion.DEFAULT).forGetter(FarmingBalance::infusion)
    ).apply(instance, FarmingBalance::new)));

    /** The numbers in force (see {@link BalanceData}). */
    public static FarmingBalance current() {
        return BalanceData.current(ModDatapackRegistries.FARMING, DEFAULT);
    }
}
