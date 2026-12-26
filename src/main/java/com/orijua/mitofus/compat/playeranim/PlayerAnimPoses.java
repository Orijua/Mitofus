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

import com.mojang.logging.LogUtils;
import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.feature.vfx.client.SkillPoses;
import com.zigythebird.playeranim.animation.PlayerAnimResources;
import com.zigythebird.playeranim.animation.PlayerAnimationController;
import com.zigythebird.playeranim.api.PlayerAnimationAccess;
import com.zigythebird.playeranim.api.PlayerAnimationFactory;
import com.zigythebird.playeranimcore.bones.AdvancedPlayerAnimBone;
import com.zigythebird.playeranimcore.enums.PlayState;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;

import java.util.function.Function;

/**
 * Skill poses through Player Animation Library: one layer of Mitofus on every player, above cosmetic layers, where a
 * cue's pose is triggered. Legs and head stay vanilla unless the animation moves them; first person stays vanilla.
 */
final class PlayerAnimPoses {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** The library's guide: 1000 for emotes, 1500 and up for gameplay. */
    private static final int PRIORITY = 1500;
    private static final float WALKING = 0.1f;
    static final ResourceLocation LAYER = Mitofus.id("skill_pose");

    private PlayerAnimPoses() {
    }

    static void install() {
        PlayerAnimationFactory.ANIMATION_DATA_FACTORY.registerFactory(LAYER, PRIORITY,
                player -> new PlayerAnimationController(player, (controller, state, setter) -> PlayState.STOP)
                        .setPostAnimationSetupConsumer(bones -> keepWalking(player, bones)));
        SkillPoses.install(PlayerAnimPoses::play);
        LOGGER.info("Player Animation Library found: skill poses are on");
    }

    /** A pose may move the legs of a player who stands still; one who walks keeps walking. */
    private static void keepWalking(AbstractClientPlayer player, Function<String, AdvancedPlayerAnimBone> bones) {
        if (player.walkAnimation.speed() > WALKING) {
            bones.apply("right_leg").setEnabled(false);
            bones.apply("left_leg").setEnabled(false);
        }
    }

    private static void play(AbstractClientPlayer player, ResourceLocation pose) {
        if (!PlayerAnimResources.hasAnimation(pose)) {
            // A cue names a pose this client does not have (an older resource pack): the swing and trail still play.
            LOGGER.debug("Skill pose {} is not loaded; playing none", pose);
            return;
        }
        if (PlayerAnimationAccess.getPlayerAnimationLayer(player, LAYER) instanceof PlayerAnimationController controller) {
            boolean started = controller.triggerAnimation(pose);
            LOGGER.debug("Skill pose {} on {}: {}", pose, player.getName().getString(), started ? "started" : "refused by the library");
        } else {
            LOGGER.debug("Skill pose {}: {} has no Mitofus animation layer", pose, player.getName().getString());
        }
    }
}
