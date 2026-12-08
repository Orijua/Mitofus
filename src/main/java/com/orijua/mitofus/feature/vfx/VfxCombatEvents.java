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
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;

/** Visual cues of plain combat, outside skills: a vanilla jump critical shows the melee critical cue. */
public final class VfxCombatEvents {
    private VfxCombatEvents() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(VfxCombatEvents::onCriticalHit);
    }

    private static void onCriticalHit(CriticalHitEvent event) {
        if (event.isCriticalHit() && event.getEntity() instanceof ServerPlayer player && event.getTarget() != null) {
            VfxEvents.crit(player, event.getTarget());
        }
    }
}
