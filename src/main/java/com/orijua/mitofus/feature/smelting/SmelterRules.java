package com.orijua.mitofus.feature.smelting;

import com.orijua.mitofus.core.config.SmeltingBalance;

/**
 * Pure rules of the smelter (no Minecraft state). Own design  where smelting blue azurite
 * takes advanced smithing: every metal needs the furnace above its melting temperature, fuel decides how hot it can
 * get, and a smith who works the bellows by hand melts faster and purer, at the risk of losing metal to slag.
 * The heating, the extra ingots and the slag are data ({@link SmeltingBalance}).
 */
public final class SmelterRules {
    /** Temperatures in degrees: a cold smelter, and the hottest it can get. */
    public static final int AMBIENT = 20;
    public static final int MAX_TEMPERATURE = 1800;
    /** The bellows' good zone: from the metal's melting temperature to this many degrees above it. */
    public static final int ZONE_WIDTH = 150;

    /**
     * A manual melt result is only believed between these many ticks after it began. The minigame lasts 6 s (120 ticks
     * at 20 TPS); the minimum is half of that, so a server down to about 10 TPS still accepts a real game.
     */
    public static final int MIN_MANUAL_TICKS = 60;
    public static final int MAX_MANUAL_TICKS = 20 * 120;

    private SmelterRules() {
    }

    /**
     * One tick of heat: burning fuel pulls the temperature towards its {@code fuelHeat}, up quickly or down to it;
     * with the fire out the smelter cools slowly, never below the ambient.
     */
    public static int nextTemperature(int current, int fuelHeat, boolean burning) {
        SmeltingBalance.Heat heat = SmeltingBalance.current().heat();
        if (!burning) {
            return Math.max(AMBIENT, current - heat.idleCoolPerTick());
        }
        return current < fuelHeat ? Math.min(fuelHeat, current + heat.heatPerTick()) : Math.max(fuelHeat, current - heat.coolPerTick());
    }

    /** Fuel ticks spent per game tick: heating up from cold costs more (double by default), holding the heat the normal rate. */
    public static int fuelTicksPerTick(int temperature, int fuelHeat) {
        return temperature < fuelHeat ? SmeltingBalance.current().heat().heatingFuelTicks() : 1;
    }

    /** Automatic melting: the chance of a second ingot, growing with the smithing level up to a limit. */
    public static double autoExtraChance(int smithingLevel) {
        SmeltingBalance.Auto auto = SmeltingBalance.current().auto();
        return Math.min(auto.maxExtraChance(), Math.max(0, smithingLevel) * auto.extraChancePerLevel());
    }

    /** Manual melting: the chance of a second ingot, for a good hand only. */
    public static double manualExtraChance(double precision) {
        SmeltingBalance.Manual manual = SmeltingBalance.current().manual();
        double p = clampPrecision(precision);
        return p < manual.extraFrom() ? 0 : (p - manual.extraFrom()) / (1 - manual.extraFrom()) * manual.maxExtraChance();
    }

    /** Manual melting: the chance that a bad hand loses the metal as slag. */
    public static double slagChance(double precision) {
        SmeltingBalance.Manual manual = SmeltingBalance.current().manual();
        double p = clampPrecision(precision);
        return p >= manual.slagBelow() ? 0 : (manual.slagBelow() - p) / manual.slagBelow() * manual.maxSlagChance();
    }

    public static int manualXpMultiplier() {
        return SmeltingBalance.current().manual().xpMultiplier();
    }

    /**
     * Ingots a manual melt gives for a precision and a roll in [0, 1): 0 (slag) under the slag chance, 2 under the
     * extra chance, 1 otherwise. The slag chance is checked first.
     */
    public static int manualIngots(double precision, double roll) {
        if (roll < slagChance(precision)) {
            return 0;
        }
        return roll < manualExtraChance(precision) ? 2 : 1;
    }

    /** Whatever the client sent, as a number from 0 to 1 (NaN counts as 0). */
    public static double clampPrecision(double precision) {
        return Double.isNaN(precision) ? 0 : Math.clamp(precision, 0.0, 1.0);
    }

    public static boolean plausibleManualDuration(long ticks) {
        return ticks >= MIN_MANUAL_TICKS && ticks <= MAX_MANUAL_TICKS;
    }
}
