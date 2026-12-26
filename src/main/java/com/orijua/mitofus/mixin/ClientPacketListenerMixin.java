/*
 * SPDX-License-Identifier: MPL-2.0
 * Copyright (c) 2026 Orijua
 *
 * This Source Code Form is subject to the terms of the
 * Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file,
 * You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.orijua.mitofus.mixin;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.orijua.mitofus.feature.vfx.client.VfxSettings;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Hides the burst of stars the server announces for every critical hit, the player's own included. Enchanted hits keep theirs. */
@Mixin(ClientPacketListener.class)
abstract class ClientPacketListenerMixin {
    @WrapWithCondition(method = "handleAnimate", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/particle/ParticleEngine;createTrackingEmitter(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/core/particles/ParticleOptions;)V"))
    private boolean mitofus$showBurst(ParticleEngine engine, Entity target, ParticleOptions particle) {
        return particle != ParticleTypes.CRIT || !VfxSettings.hideVanillaCrit();
    }
}
