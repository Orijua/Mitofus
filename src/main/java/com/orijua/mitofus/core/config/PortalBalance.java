package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;

/**
 * The way into Mitofus (see feature.portal). The client reads it too: its crossing effect lasts what the server waits.
 *
 * @param portalTicks      how long a player stands in the light before crossing
 * @param helmTicks        how long the helm is held in use before crossing
 * @param maxOpeningBlocks the largest opening an arch may have
 */
public record PortalBalance(int portalTicks, int helmTicks, int maxOpeningBlocks) {
    public static final int MAX_TICKS = 200;
    /** The smallest opening, 2 wide and 3 tall. */
    public static final int MIN_OPENING = 6;
    public static final int MAX_OPENING = 200;

    public static final PortalBalance DEFAULT = new PortalBalance(40, 20, 64);

    public PortalBalance {
        checkTicks("portalTicks", portalTicks);
        checkTicks("helmTicks", helmTicks);
        if (maxOpeningBlocks < MIN_OPENING || maxOpeningBlocks > MAX_OPENING) {
            throw new IllegalArgumentException("maxOpeningBlocks must be between " + MIN_OPENING + " and " + MAX_OPENING + ": " + maxOpeningBlocks);
        }
    }

    private static void checkTicks(String name, int value) {
        if (value < 1 || value > MAX_TICKS) {
            throw new IllegalArgumentException(name + " must be between 1 and " + MAX_TICKS + ": " + value);
        }
    }

    /** The shape of {@code data/mitofus/mitofus/portal/default.json}. */
    public static final Codec<PortalBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            BalanceData.WHOLE.fieldOf("portal_ticks").forGetter(PortalBalance::portalTicks),
            BalanceData.WHOLE.fieldOf("helm_ticks").forGetter(PortalBalance::helmTicks),
            BalanceData.WHOLE.fieldOf("max_opening_blocks").forGetter(PortalBalance::maxOpeningBlocks)
    ).apply(instance, PortalBalance::new)));

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static PortalBalance current() {
        return BalanceData.current(ModDatapackRegistries.PORTAL, DEFAULT);
    }
}
