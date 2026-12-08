package com.orijua.mitofus.feature.world;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * The few rules that still belong to the Mitofus dimension only (Mitofus-docs#231): the heavy-blow stun, the coach and a
 * few debug tools. Everything else of the mod works in every world. The ores generate only in Mitofus
 * ({@link MitofusOnlyPlacement}).
 */
public final class MitofusOnly {
    /** The action-bar message shown when something that only works in Mitofus is tried elsewhere. */
    public static final String WARNING_KEY = "message.mitofus.mitofus_only";

    private MitofusOnly() {
    }

    /** Whether the entity is where the restriction applies: anywhere that is not Mitofus. */
    public static boolean active(Entity entity) {
        return !MitofusWorld.is(entity.level());
    }

}
