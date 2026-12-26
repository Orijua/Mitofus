package com.orijua.mitofus.feature.notification.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Client settings of the system windows ({@code mitofus-notices-client.toml}). They never change gameplay. */
public final class NoticeSettings {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.BooleanValue DANGER_NOTICE;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        DANGER_NOTICE = builder.comment("Warn you, with a window and a low sound, when you enter land whose enemies are clearly above your level.")
                .translation("mitofus.configuration.danger_notice")
                .define("danger_notice", true);
        SPEC = builder.build();
    }

    private NoticeSettings() {
    }

    public static boolean dangerNotice() {
        return !SPEC.isLoaded() || DANGER_NOTICE.get();
    }
}
