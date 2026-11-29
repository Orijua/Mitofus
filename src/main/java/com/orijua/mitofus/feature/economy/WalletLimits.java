package com.orijua.mitofus.feature.economy;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceKey;
import net.neoforged.neoforge.common.CommonHooks;

/** Reads the purse limit from data (see {@link WalletLimit}); with no file, or outside a world, the default applies. */
public final class WalletLimits {
    private static volatile WalletLimit override;

    private WalletLimits() {
    }

    public static WalletLimit current() {
        WalletLimit forced = override;
        if (forced != null) {
            return forced;
        }
        HolderLookup.RegistryLookup<WalletLimit> lookup = CommonHooks.resolveLookup(ModDatapackRegistries.WALLET_LIMIT);
        if (lookup == null) {
            return WalletLimit.DEFAULT;
        }
        return lookup.get(ResourceKey.create(ModDatapackRegistries.WALLET_LIMIT, Mitofus.id("purse")))
                .map(holder -> holder.value())
                .orElse(WalletLimit.DEFAULT);
    }

    /** For game tests: {@link #current()} returns {@code limit} while {@code action} runs. */
    public static void withOverride(WalletLimit limit, Runnable action) {
        WalletLimit previous = override;
        override = limit;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }
}
