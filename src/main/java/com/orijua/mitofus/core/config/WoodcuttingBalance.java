package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The cutting block: which logs it takes, the rhythm of a cut, the chance of better planks and what they add at the forge. The XP of a
 * cut is not here but in {@code job_xp/woodcutter.json} ({@link JobXpBalance}).
 *
 * @param woods each log it takes and the planks it gives, by item id; a pair that is not a log and the four ordinary planks it gives in the
 *              crafting grid is simply never offered
 * @param forgeSkill the skill points the planks of each rank add, once per piece, to what is forged from them
 */
public record WoodcuttingBalance(Map<ResourceLocation, ResourceLocation> woods, Cutting cutting, Quality quality, Map<MaterialRank, Integer> forgeSkill) {
    /** The planks of one log, the same as in the crafting grid. It is not data: a cut never gives more wood. */
    public static final int PLANKS_PER_LOG = 4;

    /**
     * The rhythm of a cut, in ticks. Each strike has a turn of {@code strikeTicks}; within it the strike is taken from {@code opensAt} on
     * and is best at {@code hitAt}. One that arrives late still counts until the next one opens, at most.
     *
     * @param perfectTicks  this close to {@code hitAt}, before or after, the strike is perfect
     * @param goodTicks     this far or farther it is worth nothing; in between, in proportion
     * @param maxDelayTicks the most a slow connection is made up for
     * @param maxActiveCuts how many cuts the server runs at once
     */
    public record Cutting(int strikes, int strikeTicks, int opensAt, int hitAt, int perfectTicks, int goodTicks, int maxDelayTicks, int maxActiveCuts) {
        /** Also how the server tells a client the rhythm of a cut. */
        public static final Codec<Cutting> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BalanceData.whole(1, 10).fieldOf("strikes").forGetter(Cutting::strikes),
                BalanceData.whole(10, 200).fieldOf("strike_ticks").forGetter(Cutting::strikeTicks),
                BalanceData.whole(0, 200).fieldOf("opens_at").forGetter(Cutting::opensAt),
                BalanceData.whole(1, 200).fieldOf("hit_at").forGetter(Cutting::hitAt),
                BalanceData.whole(0, 100).fieldOf("perfect_ticks").forGetter(Cutting::perfectTicks),
                BalanceData.whole(1, 100).fieldOf("good_ticks").forGetter(Cutting::goodTicks),
                BalanceData.whole(0, 20).fieldOf("max_delay_ticks").forGetter(Cutting::maxDelayTicks),
                BalanceData.whole(1, 1000).fieldOf("max_active_cuts").forGetter(Cutting::maxActiveCuts)
        ).apply(instance, Cutting::new));

        public Cutting {
            if (opensAt >= hitAt || hitAt >= strikeTicks) {
                throw new IllegalArgumentException("opens_at, hit_at and strike_ticks must be in ascending order: " + opensAt + ", " + hitAt + ", " + strikeTicks);
            }
            if (goodTicks <= perfectTicks) {
                throw new IllegalArgumentException("good_ticks must be above perfect_ticks: " + goodTicks + " <= " + perfectTicks);
            }
        }

        /** What a strike {@code tick} ticks into its turn is worth, 0-1. */
        public double score(int tick) {
            int away = Math.abs(tick - hitAt);
            return Math.clamp((goodTicks - away) / (double) (goodTicks - perfectTicks), 0, 1);
        }
    }

    /**
     * What comes out by earned level.
     *
     * @param precisionBonus the points a perfect cut adds to the chance, from the first level that has one
     * @param bands          see {@link RankBand}
     */
    public record Quality(double precisionBonus, List<RankBand> bands) {
        static final Codec<Quality> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.fieldOf("precision_bonus").forGetter(Quality::precisionBonus),
                RankBand.CODEC.listOf().fieldOf("bands").forGetter(Quality::bands)
        ).apply(instance, Quality::new));

        public Quality {
            if (!(precisionBonus >= 0 && precisionBonus <= 20)) {
                throw new IllegalArgumentException("precision_bonus must be between 0 and 20: " + precisionBonus);
            }
            bands = RankBand.checked(bands);
        }

        /**
         * The rank of the four planks of a cut, from one {@code roll} in [0, 1), or empty if they are ordinary.
         *
         * @param level     the earned woodcutter level, 0 without the job
         * @param precision how good the cut was, 0-1
         */
        public Optional<MaterialRank> rank(int level, double precision, double roll) {
            return RankBand.roll(bands, level, precisionBonus * Math.clamp(precision, 0, 1), roll);
        }
    }

    public WoodcuttingBalance {
        woods = Map.copyOf(woods);
        forgeSkill = RankBand.ascending("forge_skill", forgeSkill);
    }

    public static final WoodcuttingBalance DEFAULT = new WoodcuttingBalance(vanillaWoods(),
            new Cutting(3, 40, 10, 26, 3, 14, 6, 64),
            new Quality(5, RankBand.DEFAULT),
            Map.of(MaterialRank.FINE, 2, MaterialRank.SELECT, 4, MaterialRank.SUPERIOR, 6, MaterialRank.MASTERWORK, 8));

    /** The shape of {@code data/mitofus/mitofus/woodcutting/default.json}. */
    public static final Codec<WoodcuttingBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(ResourceLocation.CODEC, ResourceLocation.CODEC).fieldOf("woods").forGetter(WoodcuttingBalance::woods),
            Cutting.CODEC.fieldOf("cutting").forGetter(WoodcuttingBalance::cutting),
            Quality.CODEC.fieldOf("quality").forGetter(WoodcuttingBalance::quality),
            Codec.unboundedMap(MaterialRank.CODEC, BalanceData.whole(0, 100)).fieldOf("forge_skill").forGetter(WoodcuttingBalance::forgeSkill)
    ).apply(instance, WoodcuttingBalance::new)));

    private static Map<ResourceLocation, ResourceLocation> vanillaWoods() {
        Map<ResourceLocation, ResourceLocation> woods = new LinkedHashMap<>();
        for (String wood : List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry")) {
            woods.put(ResourceLocation.withDefaultNamespace(wood + "_log"), ResourceLocation.withDefaultNamespace(wood + "_planks"));
        }
        for (String wood : List.of("crimson", "warped")) {
            woods.put(ResourceLocation.withDefaultNamespace(wood + "_stem"), ResourceLocation.withDefaultNamespace(wood + "_planks"));
        }
        return woods;
    }

    /** The numbers in force (see {@link BalanceData}). */
    public static WoodcuttingBalance current() {
        return BalanceData.current(ModDatapackRegistries.WOODCUTTING, DEFAULT);
    }
}
