/*
 * SPDX-License-Identifier: MPL-2.0
 * Copyright (c) 2026 Orijua
 *
 * This Source Code Form is subject to the terms of the
 * Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file,
 * You can obtain one at https://mozilla.org/MPL/2.0/.
 */

package com.orijua.mitofus.compat.playeranim;

import com.orijua.mitofus.Mitofus;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Turns on skill poses when Player Animation Library is installed. This class only touches NeoForge, so it loads
 * safely without the library; {@link PlayerAnimPoses}, which uses the library, is reached only after the check.
 */
@EventBusSubscriber(modid = Mitofus.MODID, value = Dist.CLIENT)
public final class PlayerAnimSetup {
    static final String MOD_ID = "player_animation_library";

    private PlayerAnimSetup() {
    }

    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        if (ModList.get().isLoaded(MOD_ID)) {
            // The library asks for its layers to be registered on the main thread.
            event.enqueueWork(PlayerAnimPoses::install);
        }
    }
}
