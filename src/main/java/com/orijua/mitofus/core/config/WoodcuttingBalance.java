package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.equipment.ItemRating;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The cutting block: which logs it takes, the rhythm of a cut, the odds of each grade and what a grade adds at the forge. The XP of a
 * cut is not here but in {@code job_xp/woodcutter.json} ({@link JobXpBalance}).
 *
 * @param woods each log it takes and the planks it gives, by item id; a pair that is not a log and the four ordinary planks it gives in the
 *              crafting grid is simply never offered
 */
public record WoodcuttingBalance(Map<ResourceLocation, ResourceLocation> woods, Cutting cutting, Quality quality, ForgeSkill forgeSkill) {
    /** The planks of one log, the same as in the crafting grid. It is not data: a cut never gives more wood. */
    public static final int PLANKS_PER_LOG = 4;
    /** The best grade a plank can have. */
    public static final ItemRating BEST = ItemRating.EXCEPTIONAL;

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

    /** The odds of each grade from {@code level} on, in percent; they add up to 100. */
    public record Band(int level, double common, double rare, double epic, double exceptional) {
        static final Codec<Band> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BalanceData.whole(0, 1000).fieldOf("level").forGetter(Band::level),
                Codec.DOUBLE.fieldOf("common").forGetter(Band::common),
                Codec.DOUBLE.fieldOf("rare").forGetter(Band::rare),
                Codec.DOUBLE.fieldOf("epic").forGetter(Band::epic),
                Codec.DOUBLE.fieldOf("exceptional").forGetter(Band::exceptional)
        ).apply(instance, Band::new));

        public Band {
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

        /** Up to {@code points} moved from Common to the grades this band already has, in proportion to their own chances. */
        Band raised(double points) {
            double better = rare + epic + exceptional;
            double moved = Math.clamp(points, 0, common);
            if (better <= 0 || moved <= 0) {
                return this;
            }
            double factor = 1 + moved / better;
            return new Band(level, common - moved, rare * factor, epic * factor, exceptional * factor);
        }
    }

    /**
     * The odds by earned level.
     *
     * @param precisionBonus the points a perfect cut moves from Common to the better grades
     * @param bands          in ascending level; the first one is level 0, where everything is Common, and none is worse than the one before
     */
    public record Quality(double precisionBonus, List<Band> bands) {
        static final Codec<Quality> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.fieldOf("precision_bonus").forGetter(Quality::precisionBonus),
                Band.CODEC.listOf().fieldOf("bands").forGetter(Quality::bands)
        ).apply(instance, Quality::new));

        public Quality {
            bands = List.copyOf(bands);
            if (!(precisionBonus >= 0 && precisionBonus <= 20)) {
                throw new IllegalArgumentException("precision_bonus must be between 0 and 20: " + precisionBonus);
            }
            if (bands.isEmpty() || bands.getFirst().level() != 0 || bands.getFirst().common() != 100) {
                throw new IllegalArgumentException("the first band must be level 0 and all Common");
            }
            for (int i = 1; i < bands.size(); i++) {
                Band before = bands.get(i - 1);
                Band band = bands.get(i);
                if (band.level() <= before.level()) {
                    throw new IllegalArgumentException("the bands must be in ascending level: " + band.level() + " after " + before.level());
                }
                for (ItemRating grade : List.of(ItemRating.RARE, ItemRating.EPIC, ItemRating.EXCEPTIONAL)) {
                    if (band.atLeast(grade) < before.atLeast(grade) - 1e-6) {
                        throw new IllegalArgumentException("level " + band.level() + " has worse odds than level " + before.level());
                    }
                }
            }
        }

        /** The odds of a cut of this precision (0-1) by a woodcutter of this earned level (0 without the job). */
        public Band odds(int level, double precision) {
            Band band = bands.getFirst();
            for (Band next : bands) {
                if (next.level() <= level) {
                    band = next;
                }
            }
            return band.raised(precisionBonus * Math.clamp(precision, 0, 1));
        }

        /** The grade of the four planks, from one {@code roll} in [0, 1): the lowest rolls are the best. */
        public ItemRating grade(int level, double precision, double roll) {
            Band odds = odds(level, precision);
            for (ItemRating grade : List.of(ItemRating.EXCEPTIONAL, ItemRating.EPIC, ItemRating.RARE)) {
                if (roll * 100 < odds.atLeast(grade)) {
                    return grade;
                }
            }
            return ItemRating.COMMON;
        }
    }

    /** The skill points each grade adds, once per piece, in the forging recipes that take graded planks. */
    public record ForgeSkill(int rare, int epic, int exceptional) {
        static final Codec<ForgeSkill> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BalanceData.whole(0, 100).fieldOf("rare").forGetter(ForgeSkill::rare),
                BalanceData.whole(0, 100).fieldOf("epic").forGetter(ForgeSkill::epic),
                BalanceData.whole(0, 100).fieldOf("exceptional").forGetter(ForgeSkill::exceptional)
        ).apply(instance, ForgeSkill::new));

        public int of(ItemRating grade) {
            return switch (grade) {
                case RARE -> rare;
                case EPIC -> epic;
                case EXCEPTIONAL -> exceptional;
                default -> 0;
            };
        }
    }

    public WoodcuttingBalance {
        woods = Map.copyOf(woods);
    }

    public static final WoodcuttingBalance DEFAULT = new WoodcuttingBalance(vanillaWoods(),
            new Cutting(3, 40, 10, 26, 3, 14, 6, 64),
            new Quality(5, List.of(
                    new Band(0, 100, 0, 0, 0),
                    new Band(1, 92, 8, 0, 0),
                    new Band(25, 82, 16, 2, 0),
                    new Band(50, 72, 23, 5, 0),
                    new Band(75, 62, 29, 8, 1),
                    new Band(100, 55, 32, 11, 2))),
            new ForgeSkill(2, 4, 6));

    /** The shape of {@code data/mitofus/mitofus/woodcutting/default.json}. */
    public static final Codec<WoodcuttingBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(ResourceLocation.CODEC, ResourceLocation.CODEC).fieldOf("woods").forGetter(WoodcuttingBalance::woods),
            Cutting.CODEC.fieldOf("cutting").forGetter(WoodcuttingBalance::cutting),
            Quality.CODEC.fieldOf("quality").forGetter(WoodcuttingBalance::quality),
            ForgeSkill.CODEC.fieldOf("forge_skill").forGetter(WoodcuttingBalance::forgeSkill)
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
