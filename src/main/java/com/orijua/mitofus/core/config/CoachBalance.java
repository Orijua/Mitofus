package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
/**
 * The coachman's tariff. Prices in iron
 * (100 iron = 1 gold). The surcharge grows with the distance of the road and never goes past {@code maxSurchargeIron}.
 *
 * @param baseIron              the base fare (500 = 5 gold)
 * @param surchargePer100Blocks   iron added for every 100 blocks of road
 * @param maxSurchargeIron      the most the surcharge can add
 * @param travelSeconds         seconds the player is blind and still on the road before arriving
 */
public record CoachBalance(int baseIron, int surchargePer100Blocks, int maxSurchargeIron, int travelSeconds) {
    public static final int MAX_IRON = 1_000_000;
    public static final int MAX_SECONDS = 60;

    public static final CoachBalance DEFAULT = new CoachBalance(500, 10, 500, 3);

    public CoachBalance {
        if (baseIron < 1 || baseIron > MAX_IRON) {
            throw new IllegalArgumentException("baseIron must be between 1 and " + MAX_IRON + ": " + baseIron);
        }
        if (surchargePer100Blocks < 0 || surchargePer100Blocks > MAX_IRON) {
            throw new IllegalArgumentException("surchargePer100Blocks must be between 0 and " + MAX_IRON + ": " + surchargePer100Blocks);
        }
        if (maxSurchargeIron < 0 || maxSurchargeIron > MAX_IRON) {
            throw new IllegalArgumentException("maxSurchargeIron must be between 0 and " + MAX_IRON + ": " + maxSurchargeIron);
        }
        if (travelSeconds < 0 || travelSeconds > MAX_SECONDS) {
            throw new IllegalArgumentException("travelSeconds must be between 0 and " + MAX_SECONDS + ": " + travelSeconds);
        }
    }

    /** The shape of {@code data/mitofus/mitofus/coach/default.json}. */
    public static final Codec<CoachBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            BalanceData.WHOLE.fieldOf("base_iron").forGetter(CoachBalance::baseIron),
            BalanceData.WHOLE.fieldOf("surcharge_per_100_blocks").forGetter(CoachBalance::surchargePer100Blocks),
            BalanceData.WHOLE.fieldOf("max_surcharge_iron").forGetter(CoachBalance::maxSurchargeIron),
            BalanceData.WHOLE.fieldOf("travel_seconds").forGetter(CoachBalance::travelSeconds)
    ).apply(instance, CoachBalance::new)));

    /** Set only inside {@link #withOverride}; read by {@link #current()} before the data. */
    private static volatile CoachBalance override;

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static CoachBalance current() {
        if (override != null) {
            return override;
        }
        return BalanceData.current(ModDatapackRegistries.COACH, DEFAULT);
    }

    /** For game tests: {@link #current()} returns {@code balance} while {@code action} runs, then the data again. */
    public static void withOverride(CoachBalance balance, Runnable action) {
        CoachBalance previous = override;
        override = balance;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }
}
