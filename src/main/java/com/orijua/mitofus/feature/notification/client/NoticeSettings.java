package com.orijua.mitofus.feature.notification.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Client settings of the system windows and the low-durability warning ({@code mitofus-notices-client.toml}). They never change gameplay. */
public final class NoticeSettings {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.BooleanValue DANGER_NOTICE;
    private static final ModConfigSpec.BooleanValue DURABILITY_NOTICE;
    private static final ModConfigSpec.BooleanValue DURABILITY_MARKS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        DANGER_NOTICE = builder.comment("Warn you, with a window and a low sound, when you enter land whose enemies are clearly above your level.")
                .translation("mitofus.configuration.danger_notice")
                .define("danger_notice", true);
        DURABILITY_NOTICE = builder.comment("Tell you with a short text when something you hold or wear gets low on durability.")
                .translation("mitofus.configuration.durability_notice")
                .define("durability_notice", true);
        DURABILITY_MARKS = builder.comment("Keep a small mark in the corner of the screen for each slot low on durability.")
                .translation("mitofus.configuration.durability_marks")
                .define("durability_marks", true);
        SPEC = builder.build();
    }

    private NoticeSettings() {
    }

    public static boolean dangerNotice() {
        return !SPEC.isLoaded() || DANGER_NOTICE.get();
    }

    public static boolean durabilityNotice() {
        return !SPEC.isLoaded() || DURABILITY_NOTICE.get();
    }

    public static boolean durabilityMarks() {
        return !SPEC.isLoaded() || DURABILITY_MARKS.get();
    }
}
