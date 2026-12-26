package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;

/**
 * The tunable numbers of the region mobs. Where those of the northern plateau (#403) spawn and in what groups is in the
 * biome modifier {@code neoforge/biome_modifier/add_plateau_mobs.json}; the lavandeira has one fixed place.
 *
 * @param guestiaSlowSeconds  seconds a Güestia Wanderer's hit slows its target ({@code mitofus:slowed}); 0 = no slow
 * @param lobishomeMoonBonus  extra speed and damage of a Lobishome under a bright moon (0.2 = +20 %)
 * @param lobishomeMinMoon    how full the moon must be at night for the bonus (vanilla moon brightness: 1 full, 0 new)
 * @param lavandeira          the washerwoman of the western plains
 */
public record RegionMobBalance(int guestiaSlowSeconds, double lobishomeMoonBonus, double lobishomeMinMoon, Lavandeira lavandeira) {
    public static final int MAX_SLOW_SECONDS = 30;

    /** A number of {@code name} that must be between {@code min} and {@code max}. */
    private static void check(String name, double value, double min, double max) {
        if (!(value >= min && value <= max)) {
            throw new IllegalArgumentException(name + " must be between " + min + " and " + max + ": " + value);
        }
    }

    /**
     * The lavandeira: how she appears, wrings her sheet, blesses and fights. All trial values.
     *
     * @param health          her health before her level
     * @param damage          the damage of the crack before her level
     * @param appearRadius    how near a player has to come for her to appear, in blocks
     * @param offerSeconds    from being used to starting to lean
     * @param leanSeconds     how long she leans before she twists
     * @param readSeconds     the first part of the lean, when a step does not count yet
     * @param answerSeconds   how long after the lean an answer still counts
     * @param stepBlocks      how far to the side is an answer
     * @param holdDistance    farther than this from her, the player has let go of the sheet
     * @param nodSeconds      how long she nods before the blessing
     * @param blessingSeconds how long the golden hearts last
     * @param blessingLevel   vanilla Absorption level: two golden hearts each
     * @param aloneSeconds    in a fight with nobody left, she fades after this
     * @param whip            the crack of the wet sheet
     */
    public record Lavandeira(double health, double damage, double appearRadius, double offerSeconds, double leanSeconds, double readSeconds,
                             double answerSeconds, double stepBlocks, double holdDistance, double nodSeconds, double blessingSeconds,
                             int blessingLevel, double aloneSeconds, Whip whip) {
        public static final Lavandeira DEFAULT = new Lavandeira(18.0, 3.0, 24.0, 0.8, 1.5, 0.4, 1.0, 0.7, 5.0, 1.2, 300.0, 1, 10.0,
                new Whip(1.0, 3.5, 35.0, 2.0, 1.2));

        public Lavandeira {
            check("health", health, 1.0, 1024.0);
            check("damage", damage, 0.0, 100.0);
            check("appear_radius", appearRadius, 4.0, 64.0);
            check("offer_seconds", offerSeconds, 0.0, 10.0);
            check("lean_seconds", leanSeconds, 0.5, 10.0);
            check("read_seconds", readSeconds, 0.0, leanSeconds);
            check("answer_seconds", answerSeconds, 0.0, 10.0);
            check("step_blocks", stepBlocks, 0.2, 3.0);
            check("hold_distance", holdDistance, 3.0, 16.0);
            check("nod_seconds", nodSeconds, 0.0, 10.0);
            check("blessing_seconds", blessingSeconds, 1.0, 3600.0);
            check("blessing_level", blessingLevel, 1, 5);
            check("alone_seconds", aloneSeconds, 1.0, 120.0);
        }

        static final Codec<Lavandeira> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.fieldOf("health").forGetter(Lavandeira::health),
                Codec.DOUBLE.fieldOf("damage").forGetter(Lavandeira::damage),
                Codec.DOUBLE.fieldOf("appear_radius").forGetter(Lavandeira::appearRadius),
                Codec.DOUBLE.fieldOf("offer_seconds").forGetter(Lavandeira::offerSeconds),
                Codec.DOUBLE.fieldOf("lean_seconds").forGetter(Lavandeira::leanSeconds),
                Codec.DOUBLE.fieldOf("read_seconds").forGetter(Lavandeira::readSeconds),
                Codec.DOUBLE.fieldOf("answer_seconds").forGetter(Lavandeira::answerSeconds),
                Codec.DOUBLE.fieldOf("step_blocks").forGetter(Lavandeira::stepBlocks),
                Codec.DOUBLE.fieldOf("hold_distance").forGetter(Lavandeira::holdDistance),
                Codec.DOUBLE.fieldOf("nod_seconds").forGetter(Lavandeira::nodSeconds),
                Codec.DOUBLE.fieldOf("blessing_seconds").forGetter(Lavandeira::blessingSeconds),
                BalanceData.WHOLE.fieldOf("blessing_level").forGetter(Lavandeira::blessingLevel),
                Codec.DOUBLE.fieldOf("alone_seconds").forGetter(Lavandeira::aloneSeconds),
                Whip.CODEC.fieldOf("whip").forGetter(Lavandeira::whip)
        ).apply(instance, Lavandeira::new));
    }

    /**
     * The crack of the wet sheet in front of her.
     *
     * @param warningSeconds  how long she shows it before it lands; where it lands is fixed when the warning starts
     * @param reach           how far it reaches, in blocks
     * @param halfAngle       how wide it is, in degrees to each side
     * @param slowSeconds     how long {@code mitofus:slowed} lasts; 0 = no slow
     * @param recoverySeconds how long she stands still after it
     */
    public record Whip(double warningSeconds, double reach, double halfAngle, double slowSeconds, double recoverySeconds) {
        public Whip {
            check("warning_seconds", warningSeconds, 0.25, 10.0);
            check("reach", reach, 1.0, 10.0);
            check("half_angle", halfAngle, 5.0, 90.0);
            check("slow_seconds", slowSeconds, 0.0, MAX_SLOW_SECONDS);
            check("recovery_seconds", recoverySeconds, 0.0, 10.0);
        }

        static final Codec<Whip> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.DOUBLE.fieldOf("warning_seconds").forGetter(Whip::warningSeconds),
                Codec.DOUBLE.fieldOf("reach").forGetter(Whip::reach),
                Codec.DOUBLE.fieldOf("half_angle").forGetter(Whip::halfAngle),
                Codec.DOUBLE.fieldOf("slow_seconds").forGetter(Whip::slowSeconds),
                Codec.DOUBLE.fieldOf("recovery_seconds").forGetter(Whip::recoverySeconds)
        ).apply(instance, Whip::new));
    }

    public static final RegionMobBalance DEFAULT = new RegionMobBalance(2, 0.2, 0.5, Lavandeira.DEFAULT);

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
            Codec.DOUBLE.fieldOf("lobishome_min_moon").forGetter(RegionMobBalance::lobishomeMinMoon),
            Lavandeira.CODEC.fieldOf("lavandeira").forGetter(RegionMobBalance::lavandeira)
    ).apply(instance, RegionMobBalance::new)));

    /** Whether a Lobishome hunts with its bonus: at night, under a moon at least {@code lobishomeMinMoon} full. */
    public boolean moonBonusActive(boolean night, float moonBrightness) {
        return night && lobishomeMoonBonus > 0 && moonBrightness >= lobishomeMinMoon;
    }

    public static RegionMobBalance current() {
        return BalanceData.current(ModDatapackRegistries.REGION_MOB, DEFAULT);
    }
}
