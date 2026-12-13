package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;

/**
 * The tunable numbers of the region mobs of the northern plateau (#403). Where they spawn and in what groups is in the
 * biome modifier {@code neoforge/biome_modifier/add_plateau_mobs.json}.
 *
 * @param guestiaSlowSeconds  seconds a Güestia Wanderer's hit slows its target ({@code mitofus:slowed}); 0 = no slow
 * @param lobishomeMoonBonus  extra speed and damage of a Lobishome under a bright moon (0.2 = +20 %)
 * @param lobishomeMinMoon    how full the moon must be at night for the bonus (vanilla moon brightness: 1 full, 0 new)
 */
public record RegionMobBalance(int guestiaSlowSeconds, double lobishomeMoonBonus, double lobishomeMinMoon) {
    public static final int MAX_SLOW_SECONDS = 30;

    public static final RegionMobBalance DEFAULT = new RegionMobBalance(2, 0.2, 0.5);

    public RegionMobBalance {
        if (guestiaSlowSeconds < 0 || guestiaSlowSeconds > MAX_SLOW_SECONDS) {
            throw new IllegalArgumentException("guestia_slow_seconds must be between 0 and " + MAX_SLOW_SECONDS + ": " + guestiaSlowSeconds);
        }
        if (!(lobishomeMoonBonus >= 0.0 && lobishomeMoonBonus <= 2.0)) {
            throw new IllegalArgumentException("lobishome_moon_bonus must be between 0 and 2: " + lobishomeMoonBonus);
        }
        if (!(lobishomeMinMoon >= 0.0 && lobishomeMinMoon <= 1.0)) {
            throw new IllegalArgumentException("lobishome_min_moon must be between 0 and 1: " + lobishomeMinMoon);
        }
    }

    /** The shape of {@code data/mitofus/mitofus/region_mob/default.json}. */
    public static final Codec<RegionMobBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            BalanceData.WHOLE.fieldOf("guestia_slow_seconds").forGetter(RegionMobBalance::guestiaSlowSeconds),
            Codec.DOUBLE.fieldOf("lobishome_moon_bonus").forGetter(RegionMobBalance::lobishomeMoonBonus),
            Codec.DOUBLE.fieldOf("lobishome_min_moon").forGetter(RegionMobBalance::lobishomeMinMoon)
    ).apply(instance, RegionMobBalance::new)));

    /** Whether a Lobishome hunts with its bonus: at night, under a moon at least {@code lobishomeMinMoon} full. */
    public boolean moonBonusActive(boolean night, float moonBrightness) {
        return night && lobishomeMoonBonus > 0 && moonBrightness >= lobishomeMinMoon;
    }

    public static RegionMobBalance current() {
        return BalanceData.current(ModDatapackRegistries.REGION_MOB, DEFAULT);
    }
}
