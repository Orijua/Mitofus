package com.orijua.mitofus.feature.skill.client;

import net.neoforged.neoforge.common.ModConfigSpec;

/** Client settings of the skill slots ({@code mitofus-skills-client.toml}). They never change gameplay. */
public final class SkillHudSettings {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.BooleanValue COOLDOWN_SECONDS;
    private static final ModConfigSpec.BooleanValue LOW_MANA;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        COOLDOWN_SECONDS = builder.comment("Show the seconds of cooldown left on each skill slot. The dark overlay always shows.")
                .translation("mitofus.configuration.skill_cooldown_seconds")
                .define("cooldown_seconds", true);
        LOW_MANA = builder.comment("Show a small drop on the skills you do not have enough mana for.")
                .translation("mitofus.configuration.skill_low_mana")
                .define("low_mana", true);
        SPEC = builder.build();
    }

    private SkillHudSettings() {
    }

    static boolean cooldownSeconds() {
        return !SPEC.isLoaded() || COOLDOWN_SECONDS.get();
    }

    static boolean lowMana() {
        return !SPEC.isLoaded() || LOW_MANA.get();
    }
}
