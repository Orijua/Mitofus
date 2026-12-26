/*
 * SPDX-License-Identifier: MPL-2.0
 * Copyright (c) 2026 Orijua
 *
 * This Source Code Form is subject to the terms of the
 * Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file,
 * You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.orijua.mitofus.feature.weapon;

import com.orijua.mitofus.feature.effect.status.StatusService;
import com.orijua.mitofus.feature.equipment.SignatureDefinition;
import com.orijua.mitofus.feature.vfx.VfxEvents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;

import java.util.Optional;

/**
 * What a weapon's signature {@code spell_status} adds to a damaging spell (the Almond Staff and Earth spells). The rule
 * is read once, from the caster's main hand when the spell is cast, so changing weapons during the cast changes nothing.
 * It only adds a status and cues: it never hits again, so it cannot start another proc. The {@code flask} of a signature (the
 * Alchemist's Staff) is read the same way by neutral projectile spells ({@code ProjectileEffect}).
 */
public final class WeaponSpells {
    private WeaponSpells() {
    }

    /** The rule of the caster's main-hand weapon for a spell of {@code element}, read at cast time. */
    public static Optional<SignatureDefinition.SpellStatus> atCast(LivingEntity caster, Optional<ResourceLocation> element) {
        return SignatureDefinition.spellStatus(caster.getMainHandItem(), element);
    }

    /** The liquid in the flask of the caster's main-hand weapon, read at cast time; empty with no flask or an empty one. */
    public static Optional<SignatureDefinition.Fill> flaskAtCast(LivingEntity caster) {
        return SignatureDefinition.flaskFill(caster.getMainHandItem());
    }

    /** The spell was cast, hit or miss: the weapon's cast cue (the staff blossoms). */
    public static void cast(LivingEntity caster, SignatureDefinition.SpellStatus rule) {
        rule.castCue().ifPresent(cue -> VfxEvents.held(caster, cue));
    }

    /**
     * The spell's hit on {@code target} was accepted: give the status, and play the hit cue (the roots) only when the
     * target got it, so an immune target shows nothing.
     *
     * @return whether the target got the status
     */
    public static boolean hit(LivingEntity caster, LivingEntity target, SignatureDefinition.SpellStatus rule) {
        Optional<Integer> duration = Optional.of(rule.durationTicks());
        boolean ownCue = rule.hitCue().isPresent();
        boolean given = rule.chance() >= 1.0
                ? StatusService.applyGuaranteed(caster, target, rule.status(), Optional.empty(), duration, ownCue)
                : StatusService.apply(caster, target, rule.status(), rule.chance(), Optional.empty(), duration, ownCue);
        if (given) {
            rule.hitCue().ifPresent(cue -> VfxEvents.on(caster, cue, target));
        }
        return given;
    }
}
