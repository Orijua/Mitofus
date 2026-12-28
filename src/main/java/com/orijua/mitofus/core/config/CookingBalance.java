package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The cooking pot: what the fish and vegetable stew takes and feeds, how long it cooks, how it is cooked by hand and the chance of a better
 * one. The XP is not here but in {@code job_xp/cook.json} ({@link JobXpBalance}).
 *
 * @param automaticTicks how long the pot takes on its own
 */
public record CookingBalance(Dish fishAndVegetableStew, int automaticTicks, ByHand byHand, Quality quality) {
    private static final ResourceLocation POTATO = ResourceLocation.withDefaultNamespace("potato");

    /** @param ingredients how many of each item one dish takes, by id, besides its potato, which can be of any rank */
    public record Dish(Map<ResourceLocation, Integer> ingredients, Food food, Recovery recovery) {
        static final Codec<Dish> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.unboundedMap(ResourceLocation.CODEC, BalanceData.whole(1, 64)).fieldOf("ingredients").forGetter(Dish::ingredients),
                Food.CODEC.fieldOf("food").forGetter(Dish::food),
                Recovery.CODEC.fieldOf("recovery").forGetter(Dish::recovery)
        ).apply(instance, Dish::new));

        public Dish {
            ingredients = Map.copyOf(ingredients);
            if (ingredients.containsKey(POTATO)) {
                throw new IllegalArgumentException("the potato is always one and is not in the list of ingredients");
            }
        }
    }

    /** What eating one gives, whatever its rank; it leaves its bowl. */
    public record Food(int nutrition, float saturationModifier) {
        static final Codec<Food> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BalanceData.whole(1, 20).fieldOf("nutrition").forGetter(Food::nutrition),
                Codec.floatRange(0, 2).fieldOf("saturation_modifier").forGetter(Food::saturationModifier)
        ).apply(instance, Food::new));

        public FoodProperties properties() {
            return new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturationModifier).usingConvertsTo(Items.BOWL).build();
        }
    }

    /** How long the Regeneration I of one eaten lasts, by its rank. The game heals half a heart every {@link #HALF_HEART_TICKS}. */
    public record Recovery(int ordinaryTicks, Map<MaterialRank, Integer> rankedTicks) {
        public static final int HALF_HEART_TICKS = 50;
        private static final Codec<Integer> TICKS = BalanceData.whole(1, 12_000);
        static final Codec<Recovery> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                TICKS.fieldOf("ordinary_ticks").forGetter(Recovery::ordinaryTicks),
                Codec.unboundedMap(MaterialRank.CODEC, TICKS).fieldOf("ranked_ticks").forGetter(Recovery::rankedTicks)
        ).apply(instance, Recovery::new));

        public Recovery {
            rankedTicks = RankBand.ascending("ranked_ticks", rankedTicks);
            if (rankedTicks.get(MaterialRank.FINE) < ordinaryTicks) {
                throw new IllegalArgumentException("a ranked dish must not heal for less than an ordinary one: " + rankedTicks.get(MaterialRank.FINE));
            }
        }

        /** @param rank null for an ordinary dish */
        public int ticks(@Nullable MaterialRank rank) {
            return rank == null ? ordinaryTicks : rankedTicks.get(rank);
        }
    }

    /**
     * Cooking by hand: keep the heat (0-100) in its band and take the pot off in time. Times are ticks since it started.
     *
     * @param startHeat     the heat it starts with
     * @param heatStep      what each level of the fire over or under the middle one adds or takes per tick
     * @param fireLastsFor  the fire goes down one level when nobody touches it for this long
     * @param heatFrom      the band of the right heat, both ends included
     * @param heatCountsAt  the heat is judged from here on, so there is time to warm the pot up
     * @param opensAt       it can be taken off from here on
     * @param readyFrom     taken off from here to {@code readyTo} it is perfect; before and after, in proportion down to nothing
     * @param endsAt        nobody took it off: it is done all the same, with nothing for the moment
     * @param maxDelayTicks the most a slow connection is made up for
     */
    public record ByHand(int startHeat, double heatStep, int fireLastsFor, int heatFrom, int heatTo, int heatCountsAt, int opensAt, int readyFrom, int readyTo,
                         int endsAt, int maxDelayTicks) {
        static final Codec<ByHand> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BalanceData.whole(0, 100).fieldOf("start_heat").forGetter(ByHand::startHeat),
                Codec.DOUBLE.fieldOf("heat_step").forGetter(ByHand::heatStep),
                BalanceData.whole(1, 12_000).fieldOf("fire_lasts_for").forGetter(ByHand::fireLastsFor),
                BalanceData.whole(0, 100).fieldOf("heat_from").forGetter(ByHand::heatFrom),
                BalanceData.whole(0, 100).fieldOf("heat_to").forGetter(ByHand::heatTo),
                BalanceData.whole(0, 12_000).fieldOf("heat_counts_at").forGetter(ByHand::heatCountsAt),
                BalanceData.whole(1, 12_000).fieldOf("opens_at").forGetter(ByHand::opensAt),
                BalanceData.whole(1, 12_000).fieldOf("ready_from").forGetter(ByHand::readyFrom),
                BalanceData.whole(1, 12_000).fieldOf("ready_to").forGetter(ByHand::readyTo),
                BalanceData.whole(1, 12_000).fieldOf("ends_at").forGetter(ByHand::endsAt),
                BalanceData.whole(0, 20).fieldOf("max_delay_ticks").forGetter(ByHand::maxDelayTicks)
        ).apply(instance, ByHand::new));

        public ByHand {
            // Written so that NaN is refused too.
            if (!(heatStep > 0 && heatStep <= 10)) {
                throw new IllegalArgumentException("heat_step must be above 0 and 10 at most: " + heatStep);
            }
            if (heatFrom >= heatTo) {
                throw new IllegalArgumentException("heat_from must be below heat_to: " + heatFrom + ", " + heatTo);
            }
            if (heatCountsAt >= opensAt || opensAt >= readyFrom || readyFrom > readyTo || readyTo >= endsAt) {
                throw new IllegalArgumentException("heat_counts_at, opens_at, ready_from, ready_to and ends_at must be in ascending order: "
                        + List.of(heatCountsAt, opensAt, readyFrom, readyTo, endsAt));
            }
        }

        public boolean rightHeat(double heat) {
            return heat >= heatFrom && heat <= heatTo;
        }

        /** What taking it off at {@code tick} is worth, 0-1. */
        public double timing(int tick) {
            double share = tick < readyFrom ? (tick - opensAt) / (double) (readyFrom - opensAt) : (endsAt - tick) / (double) (endsAt - readyTo);
            return Math.clamp(share, 0, 1);
        }
    }

    /**
     * What comes out by the cook's working level.
     *
     * @param precisionBonus the points a perfect cooking by hand adds to the chance, from the first level that has one
     * @param potatoBonus    the points the potato of each rank adds, in the same way; an ordinary one adds none
     * @param maxChance      the chance never goes over this, whatever is added
     * @param bands          see {@link RankBand}
     */
    public record Quality(double precisionBonus, Map<MaterialRank, Double> potatoBonus, double maxChance, List<RankBand> bands) {
        static final Codec<Quality> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.fieldOf("precision_bonus").forGetter(Quality::precisionBonus),
                Codec.unboundedMap(MaterialRank.CODEC, Codec.DOUBLE).fieldOf("potato_bonus").forGetter(Quality::potatoBonus),
                Codec.DOUBLE.fieldOf("max_chance").forGetter(Quality::maxChance),
                RankBand.CODEC.listOf().fieldOf("bands").forGetter(Quality::bands)
        ).apply(instance, Quality::new));

        public Quality {
            if (!(precisionBonus >= 0 && precisionBonus <= 100)) {
                throw new IllegalArgumentException("precision_bonus must be between 0 and 100: " + precisionBonus);
            }
            potatoBonus = RankBand.ascending("potato_bonus", potatoBonus);
            if (potatoBonus.get(MaterialRank.MASTERWORK) > 100) {
                throw new IllegalArgumentException("potato_bonus must be 100 at most: " + potatoBonus);
            }
            bands = RankBand.checked(bands);
            double highest = bands.isEmpty() ? 0 : bands.getLast().chance();
            if (!(maxChance >= highest && maxChance <= 100)) {
                throw new IllegalArgumentException("max_chance must be between the highest chance of the bands and 100: " + maxChance);
            }
        }

        /**
         * The rank a cook of this level can get, or empty if every dish is ordinary.
         *
         * @param level the working level of the cook, 0 without the profession
         */
        public Optional<MaterialRank> eligible(int level) {
            return RankBand.at(bands, level).filter(band -> band.chance() > 0).map(RankBand::rank);
        }

        /**
         * The chance of that rank, in percent.
         *
         * @param potato    the rank of the potato, null for an ordinary one
         * @param precision how well it was cooked by hand, 0-1; 0 when the pot worked on its own
         */
        public double chance(int level, @Nullable MaterialRank potato, double precision) {
            double extra = (potato == null ? 0 : potatoBonus.get(potato)) + precisionBonus * Math.clamp(precision, 0, 1);
            return RankBand.at(bands, level).map(band -> Math.min(maxChance, band.chanceWith(extra))).orElse(0.0);
        }

        /** The rank of one dish, from one {@code roll} in [0, 1), or empty if it is ordinary: the lowest rolls have it. */
        public Optional<MaterialRank> rank(int level, @Nullable MaterialRank potato, double precision, double roll) {
            return eligible(level).filter(rank -> roll * 100 < chance(level, potato, precision));
        }
    }

    public static final CookingBalance DEFAULT = new CookingBalance(
            new Dish(Map.of(ResourceLocation.withDefaultNamespace("salmon"), 1, ResourceLocation.withDefaultNamespace("carrot"), 1,
                    ResourceLocation.withDefaultNamespace("bowl"), 1, ResourceLocation.withDefaultNamespace("stick"), 1), new Food(6, 0.6f),
                    new Recovery(100, Map.of(MaterialRank.FINE, 150, MaterialRank.SELECT, 200, MaterialRank.SUPERIOR, 250, MaterialRank.MASTERWORK, 300))),
            240,
            new ByHand(20, 0.5, 60, 55, 80, 80, 200, 230, 260, 300, 6),
            new Quality(10, Map.of(MaterialRank.FINE, 2.5, MaterialRank.SELECT, 5.0, MaterialRank.SUPERIOR, 7.5, MaterialRank.MASTERWORK, 10.0), 65,
                    RankBand.DEFAULT));

    /** The shape of {@code data/mitofus/mitofus/cooking/default.json}. */
    public static final Codec<CookingBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            Dish.CODEC.fieldOf("fish_and_vegetable_stew").forGetter(CookingBalance::fishAndVegetableStew),
            BalanceData.whole(1, 12_000).fieldOf("automatic_ticks").forGetter(CookingBalance::automaticTicks),
            ByHand.CODEC.fieldOf("by_hand").forGetter(CookingBalance::byHand),
            Quality.CODEC.fieldOf("quality").forGetter(CookingBalance::quality)
    ).apply(instance, CookingBalance::new)));

    /** The numbers in force (see {@link BalanceData}). */
    public static CookingBalance current() {
        return BalanceData.current(ModDatapackRegistries.COOKING, DEFAULT);
    }
}
