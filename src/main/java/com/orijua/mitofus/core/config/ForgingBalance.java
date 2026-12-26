package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;

/**
 * The tunable numbers of forging at the smithing anvil. How long a forge takes and the batch sizes are not here. The mod's own design.
 *
 * @param manual       what forging by hand gives over the automatic one
 * @param greatSuccess the chance that a piece comes out one rating higher
 */
public record ForgingBalance(Manual manual, GreatSuccess greatSuccess) {
    public static final ForgingBalance DEFAULT = new ForgingBalance(new Manual(40, 2, 0.8, 0.5), new GreatSuccess(0.01, 0.0004, 0.0001, 0.08, 0.8, 2));

    /**
     * @param skillSwing           skill points added to the rating roll at 100 % precision, and taken away at 0 %; none at 50 %
     * @param xpMultiplier         what the smithing XP of a piece is multiplied by
     * @param extraOptionFrom      from this precision (0 to below 1) up there is a growing chance of an extra option
     * @param maxExtraOptionChance that chance at 100 % precision
     */
    public record Manual(double skillSwing, int xpMultiplier, double extraOptionFrom, double maxExtraOptionChance) {
        public static final double MAX_SWING = 1000;
        public static final int MAX_XP_MULTIPLIER = 100;

        public Manual {
            RarityBalance.check("manual.skill_swing", skillSwing, 0, MAX_SWING);
            RarityBalance.check("manual.xp_multiplier", xpMultiplier, 1, MAX_XP_MULTIPLIER);
            BalanceData.checkStart("manual.extra_option_from", extraOptionFrom);
            RarityBalance.check("manual.max_extra_option_chance", maxExtraOptionChance, 0, 1);
        }

        static final Codec<Manual> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.fieldOf("skill_swing").forGetter(Manual::skillSwing),
                BalanceData.WHOLE.fieldOf("xp_multiplier").forGetter(Manual::xpMultiplier),
                Codec.DOUBLE.fieldOf("extra_option_from").forGetter(Manual::extraOptionFrom),
                Codec.DOUBLE.fieldOf("max_extra_option_chance").forGetter(Manual::maxExtraOptionChance)
        ).apply(instance, Manual::new));
    }

    /**
     * @param base             the chance (0 to 1) of a smith with no level and no dexterity
     * @param perSmithingLevel added for each smithing level
     * @param perDexterity     added for each point of dexterity
     * @param max              the most those three give together
     * @param manualFrom       a manual forge this precise (0 to 1) or better multiplies the chance, even the capped one
     * @param manualMultiplier what it is multiplied by; with {@code max} it must not pass 1
     */
    public record GreatSuccess(double base, double perSmithingLevel, double perDexterity, double max, double manualFrom, double manualMultiplier) {
        public static final double MAX_MULTIPLIER = 100;

        public GreatSuccess {
            RarityBalance.check("great_success.base", base, 0, 1);
            RarityBalance.check("great_success.per_smithing_level", perSmithingLevel, 0, 1);
            RarityBalance.check("great_success.per_dexterity", perDexterity, 0, 1);
            RarityBalance.check("great_success.max", max, 0, 1);
            RarityBalance.check("great_success.manual_from", manualFrom, 0, 1);
            RarityBalance.check("great_success.manual_multiplier", manualMultiplier, 1, MAX_MULTIPLIER);
            RarityBalance.check("great_success.max times manual_multiplier", max * manualMultiplier, 0, 1);
        }

        static final Codec<GreatSuccess> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.fieldOf("base").forGetter(GreatSuccess::base),
                Codec.DOUBLE.fieldOf("per_smithing_level").forGetter(GreatSuccess::perSmithingLevel),
                Codec.DOUBLE.fieldOf("per_dexterity").forGetter(GreatSuccess::perDexterity),
                Codec.DOUBLE.fieldOf("max").forGetter(GreatSuccess::max),
                Codec.DOUBLE.fieldOf("manual_from").forGetter(GreatSuccess::manualFrom),
                Codec.DOUBLE.fieldOf("manual_multiplier").forGetter(GreatSuccess::manualMultiplier)
        ).apply(instance, GreatSuccess::new));
    }

    /** The shape of {@code data/mitofus/mitofus/forging/default.json}. */
    public static final Codec<ForgingBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            Manual.CODEC.fieldOf("manual").forGetter(ForgingBalance::manual),
            GreatSuccess.CODEC.fieldOf("great_success").forGetter(ForgingBalance::greatSuccess)
    ).apply(instance, ForgingBalance::new)));

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static ForgingBalance current() {
        return BalanceData.current(ModDatapackRegistries.FORGING, DEFAULT);
    }
}
