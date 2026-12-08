/*
 * SPDX-License-Identifier: MPL-2.0
 * Copyright (c) 2026 Orijua
 *
 * This Source Code Form is subject to the terms of the
 * Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file,
 * You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.orijua.mitofus.feature.vfx;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;

/**
 * Visual cues of combat outside the skill effects themselves: a vanilla jump critical shows the melee critical cue, and the
 * damage and kills of Mitofus projectiles show their hit and kill cues.
 */
public final class VfxCombatEvents {
    private VfxCombatEvents() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(VfxCombatEvents::onCriticalHit);
        gameBus.addListener(VfxCombatEvents::onDamaged);
        gameBus.addListener(VfxCombatEvents::onDeath);
    }

    private static void onDamaged(LivingDamageEvent.Post event) {
        Entity projectile = event.getSource().getDirectEntity();
        Entity owner = event.getSource().getEntity();
        if (projectile != null && owner != null && projectile != owner && event.getNewDamage() > 0) {
            VfxEvents.projectileHit(projectile, owner, event.getEntity());
        }
    }

    private static void onDeath(LivingDeathEvent event) {
        Entity projectile = event.getSource().getDirectEntity();
        Entity owner = event.getSource().getEntity();
        if (projectile != null && owner != null && projectile != owner) {
            VfxEvents.projectileKill(projectile, owner, event.getEntity());
        }
    }

    private static void onCriticalHit(CriticalHitEvent event) {
        if (event.isCriticalHit() && event.getEntity() instanceof ServerPlayer player && event.getTarget() != null) {
            VfxEvents.crit(player, event.getTarget());
        }
    }
}
