package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;

/**
 * When a player who enters land above their level is warned. Trial values. A margin is the larger of a fixed number of levels
 * and a percentage of the player's highest class level, rounded down; the land must be more than that above the player.
 *
 * @param amberMinLevels the smallest margin of the amber notice
 * @param amberPercent   the amber margin as a percentage of the player's level
 * @param redMinLevels   the smallest margin of the red notice
 * @param redPercent     the red margin as a percentage of the player's level
 * @param enterSeconds   seconds in the land before the notice
 * @param repeatSeconds  seconds before land of the same level range is announced again
 */
public record DangerNoticeBalance(int amberMinLevels, int amberPercent, int redMinLevels, int redPercent, int enterSeconds, int repeatSeconds) {
    public static final int MAX_MARGIN = 1000;
    public static final int MAX_ENTER_SECONDS = 60;
    public static final int MAX_REPEAT_SECONDS = 86_400;

    public static final DangerNoticeBalance DEFAULT = new DangerNoticeBalance(3, 5, 6, 20, 3, 300);

    public DangerNoticeBalance {
        between("amber_min_levels", amberMinLevels, MAX_MARGIN);
        between("amber_percent", amberPercent, MAX_MARGIN);
        between("red_min_levels", redMinLevels, MAX_MARGIN);
        between("red_percent", redPercent, MAX_MARGIN);
        between("enter_seconds", enterSeconds, MAX_ENTER_SECONDS);
        between("repeat_seconds", repeatSeconds, MAX_REPEAT_SECONDS);
        if (redMinLevels < amberMinLevels || redPercent < amberPercent) {
            throw new IllegalArgumentException("the red margins must not be below the amber ones: " + redMinLevels + " levels, " + redPercent
                    + "% against " + amberMinLevels + " levels, " + amberPercent + "%");
        }
    }

    private static void between(String name, int value, int max) {
        if (value < 0 || value > max) {
            throw new IllegalArgumentException(name + " must be between 0 and " + max + ": " + value);
        }
    }

    /** The shape of {@code data/mitofus/mitofus/danger_notice/default.json}. */
    public static final Codec<DangerNoticeBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            BalanceData.WHOLE.fieldOf("amber_min_levels").forGetter(DangerNoticeBalance::amberMinLevels),
            BalanceData.WHOLE.fieldOf("amber_percent").forGetter(DangerNoticeBalance::amberPercent),
            BalanceData.WHOLE.fieldOf("red_min_levels").forGetter(DangerNoticeBalance::redMinLevels),
            BalanceData.WHOLE.fieldOf("red_percent").forGetter(DangerNoticeBalance::redPercent),
            BalanceData.WHOLE.fieldOf("enter_seconds").forGetter(DangerNoticeBalance::enterSeconds),
            BalanceData.WHOLE.fieldOf("repeat_seconds").forGetter(DangerNoticeBalance::repeatSeconds)
    ).apply(instance, DangerNoticeBalance::new)));

    /** Set only inside {@link #withOverride}; read by {@link #current()} before the data. */
    private static volatile DangerNoticeBalance override;

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static DangerNoticeBalance current() {
        if (override != null) {
            return override;
        }
        return BalanceData.current(ModDatapackRegistries.DANGER_NOTICE, DEFAULT);
    }

    /** For game tests: {@link #current()} returns {@code balance} while {@code action} runs, then the data again. */
    public static void withOverride(DangerNoticeBalance balance, Runnable action) {
        DangerNoticeBalance previous = override;
        override = balance;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }
}
