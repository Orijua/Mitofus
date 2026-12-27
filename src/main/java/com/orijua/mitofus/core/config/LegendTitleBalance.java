package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;

/**
 * What the title "One Who Became a Legend" gives. The mod's own design.
 *
 * @param resistChance        chance (0 to 1) that a harmful effect does not take hold
 * @param saveCooldownSeconds seconds between two saves from death; a wait already running keeps its end
 */
public record LegendTitleBalance(double resistChance, int saveCooldownSeconds) {
    /** A real day. */
    public static final int MAX_COOLDOWN_SECONDS = 86_400;

    public static final LegendTitleBalance DEFAULT = new LegendTitleBalance(0.3, 300);

    public LegendTitleBalance {
        RarityBalance.check("resist_chance", resistChance, 0, 1);
        RarityBalance.check("save_cooldown_seconds", saveCooldownSeconds, 1, MAX_COOLDOWN_SECONDS);
    }

    /** The shape of {@code data/mitofus/mitofus/legend_title/default.json}. */
    public static final Codec<LegendTitleBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            Codec.DOUBLE.fieldOf("resist_chance").forGetter(LegendTitleBalance::resistChance),
            BalanceData.WHOLE.fieldOf("save_cooldown_seconds").forGetter(LegendTitleBalance::saveCooldownSeconds)
    ).apply(instance, LegendTitleBalance::new)));

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static LegendTitleBalance current() {
        return BalanceData.current(ModDatapackRegistries.LEGEND_TITLE, DEFAULT);
    }
}
