package com.orijua.mitofus.core.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Server switches ({@code mitofus-server.toml} in each world's {@code serverconfig} folder). They only turn rules on or
 * off; every tunable number lives in the data files.
 */
public final class ServerSwitches {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.BooleanValue WORLD_RULES_OUTSIDE;

    /** Set only inside {@link #withWorldRulesOutside}; read by {@link #worldRulesOutside()} before the config. */
    private static volatile Boolean override;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.translation("mitofus.configuration.server").push("server");
        WORLD_RULES_OUTSIDE = builder.comment(
                        "Mitofus world rules outside the Mitofus dimension: mob levels and elites, rated loot, and kill and smithing XP.",
                        "Turn it off to keep the other dimensions as in vanilla; players keep their stats, skills and forms everywhere.")
                .translation("mitofus.configuration.world_rules_outside")
                .define("world_rules_outside", true);
        builder.pop();
        SPEC = builder.build();
    }

    private ServerSwitches() {
    }

    /** Whether mob levels, rated loot and kill and smithing XP apply outside the Mitofus dimension (on by default). */
    public static boolean worldRulesOutside() {
        Boolean forced = override;
        if (forced != null) {
            return forced;
        }
        return !SPEC.isLoaded() || WORLD_RULES_OUTSIDE.get();
    }

    /** For game tests: {@link #worldRulesOutside()} returns {@code value} while {@code action} runs. */
    public static void withWorldRulesOutside(boolean value, Runnable action) {
        Boolean previous = override;
        override = value;
        try {
            action.run();
        } finally {
            override = previous;
        }
    }
}
