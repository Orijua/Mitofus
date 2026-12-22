package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;

/**
 * The numbers of the bestiary and of the danger mark over a targeted creature (see feature.bestiary). For a viewer whose
 * highest class level is L, a margin is {@code max(min, L * percent / 100)}, rounded down.
 *
 * @param elementSpecies distinct species to study before elements are identified
 * @param evenMin        smallest level difference that still counts as an even fight
 * @param evenPercent    the same as a share of the viewer's level
 * @param hardMin        smallest level difference that still counts as hard; beyond it, very hard
 * @param hardPercent    the same as a share of the viewer's level
 */
public record BestiaryBalance(int elementSpecies, int evenMin, int evenPercent, int hardMin, int hardPercent) {
    public static final int MAX_SPECIES = 100;
    public static final int MAX_MARGIN = 1000;

    public static final BestiaryBalance DEFAULT = new BestiaryBalance(8, 3, 5, 6, 20);

    public BestiaryBalance {
        require(elementSpecies >= 1 && elementSpecies <= MAX_SPECIES, "element_species must be between 1 and " + MAX_SPECIES + ": " + elementSpecies);
        require(evenMin >= 0 && hardMin <= MAX_MARGIN && evenMin <= hardMin,
                "the level margins must be 0 <= even_min <= hard_min <= " + MAX_MARGIN + ": " + evenMin + ", " + hardMin);
        require(evenPercent >= 0 && hardPercent <= 100 && evenPercent <= hardPercent,
                "the level percentages must be 0 <= even_percent <= hard_percent <= 100: " + evenPercent + ", " + hardPercent);
    }

    private static void require(boolean valid, String message) {
        if (!valid) {
            throw new IllegalArgumentException(message);
        }
    }

    /** The shape of {@code data/mitofus/mitofus/bestiary/default.json}. */
    public static final Codec<BestiaryBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            BalanceData.WHOLE.fieldOf("element_species").forGetter(BestiaryBalance::elementSpecies),
            BalanceData.WHOLE.fieldOf("even_min").forGetter(BestiaryBalance::evenMin),
            BalanceData.WHOLE.fieldOf("even_percent").forGetter(BestiaryBalance::evenPercent),
            BalanceData.WHOLE.fieldOf("hard_min").forGetter(BestiaryBalance::hardMin),
            BalanceData.WHOLE.fieldOf("hard_percent").forGetter(BestiaryBalance::hardPercent)
    ).apply(instance, BestiaryBalance::new)));

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static BestiaryBalance current() {
        return BalanceData.current(ModDatapackRegistries.BESTIARY, DEFAULT);
    }
}
