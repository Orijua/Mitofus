package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;

/**
 * How many successful uses the mastery of a skill takes (the mastery of a profession is {@link MasteryBalance}). The uses are
 * what a player keeps, so a change moves the level they give, never the uses.
 *
 * @param firstStepUses uses from level 1 to level 2
 * @param growth        what each step is multiplied by for the next one (1 = every step the same)
 */
public record SkillMasteryBalance(int firstStepUses, double growth) {
    /** With both at their most, the uses of the last level still fit an int. */
    public static final int MAX_FIRST_STEP = 1000;
    public static final double MAX_GROWTH = 2;

    public static final SkillMasteryBalance DEFAULT = new SkillMasteryBalance(100, 1.25);

    public SkillMasteryBalance {
        RarityBalance.check("first_step_uses", firstStepUses, 1, MAX_FIRST_STEP);
        RarityBalance.check("growth", growth, 1, MAX_GROWTH);
    }

    /** The shape of {@code data/mitofus/mitofus/skill_mastery/default.json}. */
    public static final Codec<SkillMasteryBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            BalanceData.WHOLE.fieldOf("first_step_uses").forGetter(SkillMasteryBalance::firstStepUses),
            Codec.DOUBLE.fieldOf("growth").forGetter(SkillMasteryBalance::growth)
    ).apply(instance, SkillMasteryBalance::new)));

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static SkillMasteryBalance current() {
        return BalanceData.current(ModDatapackRegistries.SKILL_MASTERY, DEFAULT);
    }
}
