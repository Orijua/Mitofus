package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;

/**
 * The tunable numbers of casting skills, apart from {@link Balance}.
 *
 * @param globalCooldownTicks ticks after casting an active skill before the player can cast any other one (20 = 1 second); 0 = no pause
 */
public record SkillBalance(int globalCooldownTicks) {
    /** The longest pause between two casts. */
    public static final int MAX_TICKS = 100;
    /** Half a second: enough to stop every skill going off in the same moment, short enough not to feel slow. */
    public static final int DEFAULT_TICKS = 10;

    public static final SkillBalance DEFAULT = new SkillBalance(DEFAULT_TICKS);

    public SkillBalance {
        if (globalCooldownTicks < 0 || globalCooldownTicks > MAX_TICKS) {
            throw new IllegalArgumentException("globalCooldownTicks must be between 0 and " + MAX_TICKS + ": " + globalCooldownTicks);
        }
    }

    /** The shape of {@code data/mitofus/mitofus/skill_cast/default.json}. */
    public static final Codec<SkillBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            BalanceData.WHOLE.fieldOf("global_cooldown_ticks").forGetter(SkillBalance::globalCooldownTicks)
    ).apply(instance, SkillBalance::new)));

    /** Set only inside {@link #withOverride}; read by {@link #current()} before the data. */
    private static volatile SkillBalance override;

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static SkillBalance current() {
        if (override != null) {
            return override;
        }
        return BalanceData.current(ModDatapackRegistries.SKILL_CAST, DEFAULT);
    }

    /** For game tests: {@link #current()} returns {@code balance} while {@code action} runs, then the data again. */
    public static void withOverride(SkillBalance balance, Runnable action) {
        SkillBalance previous = override;
        override = balance;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }
}
