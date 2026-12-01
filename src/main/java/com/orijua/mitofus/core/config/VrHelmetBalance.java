package com.orijua.mitofus.core.config;

/**
 * The tunable numbers of the VR helmet, apart from {@link Balance}. The mod's own design.
 *
 * @param unbindCostPercent percent of the helmet's price that unbinding a bound VR helmet costs at the terminal (0 = free)
 * @param helmetPrice       price of the helmet in iron (1 gold = 100 iron): what unbinding it is priced from
 */
public record VrHelmetBalance(int unbindCostPercent, long helmetPrice) {

    public static final long MAX_PRICE = 1_000_000_000L;
    public static final int MAX_UNBIND_COST_PERCENT = 1000;

    public static final VrHelmetBalance DEFAULT = new VrHelmetBalance(200, 350L);

    public VrHelmetBalance {
        checkRange("unbindCostPercent", unbindCostPercent, 0.0, MAX_UNBIND_COST_PERCENT);
        checkRange("helmetPrice", helmetPrice, 0.0, MAX_PRICE);
    }

    private static void checkRange(String name, double value, double min, double max) {
        // NaN fails both comparisons, so it is rejected too.
        if (!(value >= min && value <= max)) {
            throw new IllegalArgumentException(name + " must be between " + min + " and " + max + ": " + value);
        }
    }

    /** Iron it costs to unbind a bound helmet: {@code unbindCostPercent} of its price. */
    public long unbindPrice() {
        return (helmetPrice * unbindCostPercent + 99) / 100;
    }

    /** Set only inside {@link #withOverride}; read by {@link #current()} before the config. */
    private static volatile VrHelmetBalance override;

    /** The active server config, or the defaults before a world is loaded. */
    public static VrHelmetBalance current() {
        if (override != null) {
            return override;
        }
        return Config.isLoaded() ? Config.vrHelmetBalance() : DEFAULT;
    }

    /** For game tests: {@link #current()} returns {@code balance} while {@code action} runs, then the config again. */
    public static void withOverride(VrHelmetBalance balance, Runnable action) {
        VrHelmetBalance previous = override;
        override = balance;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }
}
