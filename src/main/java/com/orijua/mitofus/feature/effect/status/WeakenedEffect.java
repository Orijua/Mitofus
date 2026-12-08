/*
 * SPDX-License-Identifier: MPL-2.0
 * Copyright (c) 2026 Orijua
 *
 * This Source Code Form is subject to the terms of the
 * Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file,
 * You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.orijua.mitofus.feature.effect.status;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.ModParticles;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Weakened: the same as vanilla Weakness (4 less attack damage per level), with the Mitofus status particles. Given by Mitofus skills, statuses and items. */
public class WeakenedEffect extends MobEffect {
    public WeakenedEffect() {
        super(MobEffectCategory.HARMFUL, 0x64748B);
        addAttributeModifier(Attributes.ATTACK_DAMAGE, Mitofus.id("effect.weakened.attack_damage"), -4.0, AttributeModifier.Operation.ADD_VALUE);
    }

    @Override
    public ParticleOptions createParticleOptions(MobEffectInstance effect) {
        return ModParticles.STATUS_DULL.get();
    }
}
