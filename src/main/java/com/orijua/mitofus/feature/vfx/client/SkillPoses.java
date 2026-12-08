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

import com.orijua.mitofus.Mitofus;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

/**
 * Body poses named by cues ({@code "pose"}). Mitofus draws none itself: an optional animation library installs a
 * {@link Player} from its compat package when it is loaded. Without one, a pose is simply skipped.
 */
public final class SkillPoses {
    /** Plays a pose on a player's model, on this client only. */
    @FunctionalInterface
    public interface Player {
        void play(AbstractClientPlayer player, ResourceLocation pose);
    }

    private static Player player = (target, pose) -> {
    };

    private SkillPoses() {
    }

    public static void install(Player installed) {
        player = installed;
    }

    static void play(Entity source, ResourceLocation pose) {
        if (source instanceof AbstractClientPlayer target && VfxSettings.skillPoses()) {
            player.play(target, pose);
        } else {
            Mitofus.LOGGER.debug("Skill pose {} skipped: source {}, poses setting {}", pose, source, VfxSettings.skillPoses());
        }
    }
}
