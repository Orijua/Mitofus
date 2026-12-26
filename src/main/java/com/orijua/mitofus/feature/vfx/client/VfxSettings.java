/*
 * SPDX-License-Identifier: MPL-2.0
 * Copyright (c) 2026 Orijua
 *
 * This Source Code Form is subject to the terms of the
 * Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file,
 * You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.orijua.mitofus.feature.vfx.client;

import com.orijua.mitofus.feature.vfx.VfxRules;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Client visual effect settings ({@code mitofus-vfx-client.toml}). They never change gameplay. */
public final class VfxSettings {
    /** How the player's own slash trails show in first person. Stored now; the trail uses it. */
    public enum FirstPersonTrails { FULL, TRIMMED, HIDDEN }

    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.EnumValue<VfxRules.Intensity> INTENSITY;
    private static final ModConfigSpec.BooleanValue OWN;
    private static final ModConfigSpec.BooleanValue OTHERS;
    private static final ModConfigSpec.EnumValue<FirstPersonTrails> FIRST_PERSON_TRAILS;
    private static final ModConfigSpec.EnumValue<VfxRules.ImpactFrames> IMPACT_FRAMES;
    private static final ModConfigSpec.BooleanValue CAMERA_SHAKE;
    private static final ModConfigSpec.BooleanValue HIT_STOP;
    private static final ModConfigSpec.BooleanValue FORM_AURA;
    private static final ModConfigSpec.BooleanValue TRANSFORM_SEQUENCE;
    private static final ModConfigSpec.BooleanValue SKILL_POSES;
    private static final ModConfigSpec.BooleanValue HIT_REACTION;
    private static final ModConfigSpec.BooleanValue CRITICAL_TEXT;
    private static final ModConfigSpec.BooleanValue HIDE_VANILLA_CRIT;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.translation("mitofus.configuration.vfx").push("vfx");
        INTENSITY = builder.comment("Particle amount of Mitofus effects: OFF, LOW, MEDIUM or HIGH. Sounds and essential cues always play.")
                .translation("mitofus.configuration.vfx_intensity")
                .defineEnum("intensity", VfxRules.Intensity.MEDIUM);
        OWN = builder.comment("Show your own effects.")
                .translation("mitofus.configuration.vfx_own")
                .define("own", true);
        OTHERS = builder.comment("Show other players' and creatures' effects.")
                .translation("mitofus.configuration.vfx_others")
                .define("others", true);
        FIRST_PERSON_TRAILS = builder.comment("Your own slash trails in first person: FULL, TRIMMED (outer part only) or HIDDEN.")
                .translation("mitofus.configuration.vfx_first_person_trails")
                .defineEnum("first_person_trails", FirstPersonTrails.TRIMMED);
        IMPACT_FRAMES = builder.comment("Impact frames on your finishing blows, big skill hits and critical hits: OFF, SUBTLE or FULL.",
                        "They never flash more than about three times a second.")
                .translation("mitofus.configuration.vfx_impact_frames")
                .defineEnum("impact_frames", VfxRules.ImpactFrames.SUBTLE);
        CAMERA_SHAKE = builder.comment("Short camera shake on those moments. Only the view moves, never your aim.")
                .translation("mitofus.configuration.vfx_camera_shake")
                .define("camera_shake", true);
        HIT_STOP = builder.comment("Simulated hit-stop on those moments: Mitofus particles and trails hold still for a few frames.")
                .translation("mitofus.configuration.vfx_hit_stop")
                .define("hit_stop", true);
        FORM_AURA = builder.comment("Form auras: the element particles and the body layer of players wearing a form.",
                        "Intensity and the own and others settings still apply.")
                .translation("mitofus.configuration.vfx_form_aura")
                .define("form_aura", true);
        TRANSFORM_SEQUENCE = builder.comment("When you put on a form, the view turns to face you and you stand still for two seconds",
                        "while you transform. Moving, attacking or being hit ends it. Off keeps the particles and sounds only.")
                .translation("mitofus.configuration.vfx_transform_sequence")
                .define("transform_sequence", true);
        SKILL_POSES = builder.comment("Body poses when players cast skills. Needs the optional Player Animation Library mod;",
                        "without it skills show the arm swing and the trail only.")
                .translation("mitofus.configuration.vfx_skill_poses")
                .define("skill_poses", true);
        HIT_REACTION = builder.comment("Targets lean under a fully charged weapon hit, more the heavier the weapon, with ground chips and a low thud.",
                        "Off removes all of it, for everyone's hits. The particles also follow the intensity and the own and others settings.")
                .translation("mitofus.configuration.vfx_hit_reaction")
                .define("hit_reaction", true);
        CRITICAL_TEXT = builder.comment("A word above the target when you land a critical hit. Only you see yours.",
                        "It also follows the setting that shows your own effects.")
                .translation("mitofus.configuration.vfx_critical_text")
                .define("critical_text", true);
        HIDE_VANILLA_CRIT = builder.comment("Hide Minecraft's burst of stars on critical hits, yours and other players'.",
                        "Arrow trails and the blue sparks of enchanted hits stay.")
                .translation("mitofus.configuration.vfx_hide_vanilla_crit")
                .define("hide_vanilla_crit", true);
        builder.pop();
        SPEC = builder.build();
    }

    private VfxSettings() {
    }

    public static VfxRules.Intensity intensity() {
        return SPEC.isLoaded() ? INTENSITY.get() : VfxRules.Intensity.MEDIUM;
    }

    public static boolean own() {
        return !SPEC.isLoaded() || OWN.get();
    }

    public static boolean others() {
        return !SPEC.isLoaded() || OTHERS.get();
    }

    public static VfxRules.ImpactFrames impactFrames() {
        return SPEC.isLoaded() ? IMPACT_FRAMES.get() : VfxRules.ImpactFrames.SUBTLE;
    }

    public static boolean cameraShake() {
        return !SPEC.isLoaded() || CAMERA_SHAKE.get();
    }

    public static boolean hitStop() {
        return !SPEC.isLoaded() || HIT_STOP.get();
    }

    public static boolean formAura() {
        return !SPEC.isLoaded() || FORM_AURA.get();
    }

    public static boolean transformSequence() {
        return !SPEC.isLoaded() || TRANSFORM_SEQUENCE.get();
    }

    public static boolean skillPoses() {
        return !SPEC.isLoaded() || SKILL_POSES.get();
    }

    public static boolean hitReaction() {
        return !SPEC.isLoaded() || HIT_REACTION.get();
    }

    public static boolean criticalText() {
        return !SPEC.isLoaded() || CRITICAL_TEXT.get();
    }

    public static boolean hideVanillaCrit() {
        return !SPEC.isLoaded() || HIDE_VANILLA_CRIT.get();
    }

    public static FirstPersonTrails firstPersonTrails() {
        return SPEC.isLoaded() ? FIRST_PERSON_TRAILS.get() : FirstPersonTrails.TRIMMED;
    }
}
