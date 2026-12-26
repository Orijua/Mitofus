package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;

/**
 * The tunable numbers of every shield a player raises.
 *
 * @param raiseTicks ticks from raising a shield until it blocks; 0 = at once, {@value #VANILLA_RAISE_TICKS} = vanilla
 */
public record ShieldBalance(int raiseTicks) {
    /** Vanilla blocks after this many ticks of use. The delay can only be shortened. */
    public static final int VANILLA_RAISE_TICKS = 5;

    public static final ShieldBalance DEFAULT = new ShieldBalance(0);

    public ShieldBalance {
        if (raiseTicks < 0 || raiseTicks > VANILLA_RAISE_TICKS) {
            throw new IllegalArgumentException("raiseTicks must be between 0 and " + VANILLA_RAISE_TICKS + ": " + raiseTicks);
        }
    }

    /** The shape of {@code data/mitofus/mitofus/shield/default.json}. */
    public static final Codec<ShieldBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            BalanceData.WHOLE.fieldOf("raise_ticks").forGetter(ShieldBalance::raiseTicks)
    ).apply(instance, ShieldBalance::new)));

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static ShieldBalance current() {
        return BalanceData.current(ModDatapackRegistries.SHIELD, DEFAULT);
    }

    /** How far into its use a raised shield starts, so that the vanilla rule is met after {@link #raiseTicks}. */
    public int headStart() {
        return VANILLA_RAISE_TICKS - raiseTicks;
    }
}
