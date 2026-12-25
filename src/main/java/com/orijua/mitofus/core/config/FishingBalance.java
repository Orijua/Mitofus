package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.biome.Biome;

/**
 * The first rare fish, the spotted trout: where and how often it bites, and what eating it gives. The XP of a catch is not here but in
 * {@code job_xp/fisher.json} ({@link JobXpBalance}), and the cooking time is in the recipe.
 */
public record FishingBalance(RareFish spottedTrout, Food rawTrout, Food cookedTrout) {
    /**
     * @param replaces       the fish whose place it can take; anything else on the hook is left alone
     * @param biomes         where the bobber must be
     * @param baseChance     the chance per fish caught there at fishing level 0, or without knowing the job
     * @param chancePerLevel what each earned level adds
     * @param maxChance      the most the chance can reach
     */
    public record RareFish(TagKey<Item> replaces, TagKey<Biome> biomes, double baseChance, double chancePerLevel, double maxChance) {
        static final Codec<RareFish> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                TagKey.hashedCodec(Registries.ITEM).fieldOf("replaces").forGetter(RareFish::replaces),
                TagKey.hashedCodec(Registries.BIOME).fieldOf("biomes").forGetter(RareFish::biomes),
                Codec.DOUBLE.fieldOf("base_chance").forGetter(RareFish::baseChance),
                Codec.DOUBLE.fieldOf("chance_per_level").forGetter(RareFish::chancePerLevel),
                Codec.DOUBLE.fieldOf("max_chance").forGetter(RareFish::maxChance)
        ).apply(instance, RareFish::new));

        public RareFish {
            checkShare("base_chance", baseChance);
            checkShare("chance_per_level", chancePerLevel);
            checkShare("max_chance", maxChance);
            if (maxChance < baseChance) {
                throw new IllegalArgumentException("max_chance must be at least base_chance: " + maxChance + " < " + baseChance);
            }
        }

        public double chance(int level) {
            return Math.min(maxChance, baseChance + chancePerLevel * Math.max(0, level));
        }

        private static void checkShare(String name, double value) {
            // Written so that NaN is refused too.
            if (!(value >= 0 && value <= 1)) {
                throw new IllegalArgumentException(name + " must be between 0 and 1: " + value);
            }
        }
    }

    /** What eating one gives. The saturation gained is the usual nutrition x modifier x 2. */
    public record Food(int nutrition, float saturationModifier, int waterBreathingSeconds) {
        static final Codec<Food> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BalanceData.whole(1, 20).fieldOf("nutrition").forGetter(Food::nutrition),
                Codec.floatRange(0, 2).fieldOf("saturation_modifier").forGetter(Food::saturationModifier),
                BalanceData.whole(0, 600).optionalFieldOf("water_breathing_seconds", 0).forGetter(Food::waterBreathingSeconds)
        ).apply(instance, Food::new));

        public FoodProperties properties() {
            FoodProperties.Builder food = new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturationModifier);
            if (waterBreathingSeconds > 0) {
                food.effect(() -> new MobEffectInstance(MobEffects.WATER_BREATHING, waterBreathingSeconds * 20), 1);
            }
            return food.build();
        }
    }

    public static final FishingBalance DEFAULT = new FishingBalance(
            new RareFish(TagKey.create(Registries.ITEM, Mitofus.id("spotted_trout_replaces")), TagKey.create(Registries.BIOME, Mitofus.id("spotted_trout_rivers")),
                    0.01, 0.0004, 0.05),
            new Food(2, 0.1f, 0), new Food(6, 1.0f, 15));

    /** The shape of {@code data/mitofus/mitofus/fishing/default.json}. */
    public static final Codec<FishingBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            RareFish.CODEC.fieldOf("spotted_trout").forGetter(FishingBalance::spottedTrout),
            Food.CODEC.fieldOf("raw_trout").forGetter(FishingBalance::rawTrout),
            Food.CODEC.fieldOf("cooked_trout").forGetter(FishingBalance::cookedTrout)
    ).apply(instance, FishingBalance::new)));

    /** The numbers in force (see {@link BalanceData}). */
    public static FishingBalance current() {
        return BalanceData.current(ModDatapackRegistries.FISHING, DEFAULT);
    }
}
