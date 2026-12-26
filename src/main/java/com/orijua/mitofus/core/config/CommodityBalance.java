package com.orijua.mitofus.core.config;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import net.minecraft.resources.ResourceLocation;

import java.util.Objects;

/**
 * The one plain good the general merchant buys, paid in exact copper. Everything that is not {@code item} is refused, so the
 * file is the whole list of what can be sold this way. The equipment prices are apart, in {@link TradeBalance}.
 *
 * @param item       the only item accepted, plain (no name, no other component)
 * @param unitCopper copper paid for each one
 * @param dailyUnits how many a player can sell in one game day, at every merchant together; 0 stops the sale
 */
public record CommodityBalance(ResourceLocation item, int unitCopper, int dailyUnits) {
    /** One gold coin: far above any small good, and low enough that a whole day's sale cannot overflow. */
    public static final int MAX_UNIT_COPPER = 10_000;
    public static final int MAX_DAILY_UNITS = 1_000;

    public static final CommodityBalance DEFAULT =
            new CommodityBalance(ResourceLocation.fromNamespaceAndPath("mitofus", "spotted_trout"), 12, 10);

    public CommodityBalance {
        Objects.requireNonNull(item, "item");
        if (unitCopper < 1 || unitCopper > MAX_UNIT_COPPER) {
            throw new IllegalArgumentException("unitCopper must be between 1 and " + MAX_UNIT_COPPER + ": " + unitCopper);
        }
        if (dailyUnits < 0 || dailyUnits > MAX_DAILY_UNITS) {
            throw new IllegalArgumentException("dailyUnits must be between 0 and " + MAX_DAILY_UNITS + ": " + dailyUnits);
        }
    }

    /** The shape of {@code data/mitofus/mitofus/commodity/default.json}. */
    public static final Codec<CommodityBalance> CODEC = BalanceData.checked(RecordCodecBuilder.create(instance -> instance.group(
            ResourceLocation.CODEC.fieldOf("item").forGetter(CommodityBalance::item),
            BalanceData.whole(1, MAX_UNIT_COPPER).fieldOf("unit_copper").forGetter(CommodityBalance::unitCopper),
            BalanceData.whole(0, MAX_DAILY_UNITS).fieldOf("daily_units").forGetter(CommodityBalance::dailyUnits)
    ).apply(instance, CommodityBalance::new)));

    /** Set only inside {@link #withOverride}; read by {@link #current()} before the data. */
    private static volatile CommodityBalance override;

    /** The numbers in force (see {@link BalanceData}), or the defaults before a world is loaded. */
    public static CommodityBalance current() {
        if (override != null) {
            return override;
        }
        return BalanceData.current(ModDatapackRegistries.COMMODITY, DEFAULT);
    }

    /** For game tests: {@link #current()} returns {@code balance} while {@code action} runs, then the data again. */
    public static void withOverride(CommodityBalance balance, Runnable action) {
        CommodityBalance previous = override;
        override = balance;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }
}
