package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;

/**
 * The tunable numbers of the smelter. What each metal needs is in its melting recipe. The mod's own design.
 *
 * @param heat   how fast the smelter heats up and cools
 * @param auto   the extra ingot of the automatic melting
 * @param manual what working the bellows by hand gives, and what it risks
 */
public record SmeltingBalance(Heat heat, Auto auto, Manual manual) {
    public static final SmeltingBalance DEFAULT = new SmeltingBalance(new Heat(6, 3, 1, 2), new Auto(0.01, 0.25), new Manual(2, 0.7, 0.6, 0.4, 0.6));

    /**
     * @param heatPerTick      degrees gained per tick while the fuel burns above the smelter's temperature
     * @param coolPerTick      degrees lost per tick while the fuel burns below it
     * @param idleCoolPerTick  degrees lost per tick once nothing burns
     * @param heatingFuelTicks fuel ticks spent per tick while heating up; holding the heat spends 1
     */
    public record Heat(int heatPerTick, int coolPerTick, int idleCoolPerTick, int heatingFuelTicks) {
        public static final int MAX_DEGREES = 1000;
        public static final int MAX_FUEL_TICKS = 20;

        public Heat {
            RarityBalance.check("heat.heat_per_tick", heatPerTick, 1, MAX_DEGREES);
            RarityBalance.check("heat.cool_per_tick", coolPerTick, 1, MAX_DEGREES);
            RarityBalance.check("heat.idle_cool_per_tick", idleCoolPerTick, 1, MAX_DEGREES);
            RarityBalance.check("heat.heating_fuel_ticks", heatingFuelTicks, 1, MAX_FUEL_TICKS);
        }

        static final Codec<Heat> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BalanceData.WHOLE.fieldOf("heat_per_tick").forGetter(Heat::heatPerTick),
                BalanceData.WHOLE.fieldOf("cool_per_tick").forGetter(Heat::coolPerTick),
                BalanceData.WHOLE.fieldOf("idle_cool_per_tick").forGetter(Heat::idleCoolPerTick),
                BalanceData.WHOLE.fieldOf("heating_fuel_ticks").forGetter(Heat::heatingFuelTicks)
        ).apply(instance, Heat::new));
    }

    /**
     * @param extraChancePerLevel chance (0 to 1) of a second ingot for each smithing level
     * @param maxExtraChance      the most it can be
     */
    public record Auto(double extraChancePerLevel, double maxExtraChance) {
        public Auto {
            RarityBalance.check("auto.extra_chance_per_level", extraChancePerLevel, 0, 1);
            RarityBalance.check("auto.max_extra_chance", maxExtraChance, 0, 1);
        }

        static final Codec<Auto> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.fieldOf("extra_chance_per_level").forGetter(Auto::extraChancePerLevel),
                Codec.DOUBLE.fieldOf("max_extra_chance").forGetter(Auto::maxExtraChance)
        ).apply(instance, Auto::new));
    }

    /**
     * @param xpMultiplier   what the smithing XP of a melt is multiplied by
     * @param extraFrom      from this precision (0 to below 1) up there is a growing chance of a second ingot
     * @param maxExtraChance that chance at 100 % precision
     * @param slagBelow      below this precision (not above {@code extraFrom}) there is a growing chance of losing the metal as slag
     * @param maxSlagChance  that chance at 0 % precision
     */
    public record Manual(int xpMultiplier, double extraFrom, double maxExtraChance, double slagBelow, double maxSlagChance) {
        public static final int MAX_XP_MULTIPLIER = 100;

        public Manual {
            RarityBalance.check("manual.xp_multiplier", xpMultiplier, 1, MAX_XP_MULTIPLIER);
            BalanceData.checkStart("manual.extra_from", extraFrom);
            RarityBalance.check("manual.max_extra_chance", maxExtraChance, 0, 1);
            RarityBalance.check("manual.slag_below", slagBelow, 0, extraFrom);
            RarityBalance.check("manual.max_slag_chance", maxSlagChance, 0, 1);
        }

        static final Codec<Manual> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                BalanceData.WHOLE.fieldOf("xp_multiplier").forGetter(Manual::xpMultiplier),
                Codec.DOUBLE.fieldOf("extra_from").forGetter(Manual::extraFrom),
                Codec.DOUBLE.fieldOf("max_extra_chance").forGetter(Manual::maxExtraChance),
                Codec.DOUBLE.fieldOf("slag_below").forGetter(Manual::slagBelow),
                Codec.DOUBLE.fieldOf("max_slag_chance").forGetter(Manual::maxSlagChance)
        ).apply(instance, Manual::new));
    }

    /** The shape of {@code data/mitofus/mitofus/smelting/default.json}. */
    public static final Codec<SmeltingBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            Heat.CODEC.fieldOf("heat").forGetter(SmeltingBalance::heat),
            Auto.CODEC.fieldOf("auto").forGetter(SmeltingBalance::auto),
            Manual.CODEC.fieldOf("manual").forGetter(SmeltingBalance::manual)
    ).apply(instance, SmeltingBalance::new)));

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static SmeltingBalance current() {
        return BalanceData.current(ModDatapackRegistries.SMELTING, DEFAULT);
    }
}
