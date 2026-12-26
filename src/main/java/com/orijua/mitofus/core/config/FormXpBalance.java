package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;

/**
 * What a support contribution is worth in form use XP, as a fraction of one damage credit (which stays 1 and is not tuned
 * here). Trial values. A weight of 0 turns that category off.
 *
 * @param healingWeight    an explicit heal that restored missing health (1.25 = 125 %)
 * @param protectionWeight damage actually blocked by a shield or absorbed (0.5 = 50 %), once per damaging action of the player
 * @param controlWeight    a harmful status that took effect on an enemy
 */
public record FormXpBalance(double healingWeight, double protectionWeight, double controlWeight) {
    /** The most a weight can be: four damage credits. */
    public static final double MAX_WEIGHT = 4.0;

    public static final FormXpBalance DEFAULT = new FormXpBalance(1.25, 0.5, 0.75);

    public FormXpBalance {
        check("healing_weight", healingWeight);
        check("protection_weight", protectionWeight);
        check("control_weight", controlWeight);
    }

    private static void check(String name, double weight) {
        if (!(weight >= 0 && weight <= MAX_WEIGHT)) {
            throw new IllegalArgumentException(name + " must be between 0 and " + MAX_WEIGHT + ": " + weight);
        }
    }

    /** The shape of {@code data/mitofus/mitofus/form_xp/default.json}. */
    public static final Codec<FormXpBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            Codec.DOUBLE.fieldOf("healing_weight").forGetter(FormXpBalance::healingWeight),
            Codec.DOUBLE.fieldOf("protection_weight").forGetter(FormXpBalance::protectionWeight),
            Codec.DOUBLE.fieldOf("control_weight").forGetter(FormXpBalance::controlWeight)
    ).apply(instance, FormXpBalance::new)));

    /** Set only inside {@link #withOverride}; read by {@link #current()} before the data. */
    private static volatile FormXpBalance override;

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static FormXpBalance current() {
        if (override != null) {
            return override;
        }
        return BalanceData.current(ModDatapackRegistries.FORM_XP, DEFAULT);
    }

    /** For game tests: {@link #current()} returns {@code balance} while {@code action} runs, then the data again. */
    public static void withOverride(FormXpBalance balance, Runnable action) {
        FormXpBalance previous = override;
        override = balance;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }
}
