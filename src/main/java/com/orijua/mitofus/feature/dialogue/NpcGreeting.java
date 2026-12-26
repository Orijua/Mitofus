package com.orijua.mitofus.feature.dialogue;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;

/**
 * When and with which cue an NPC greets the player who opens its window: a short sound without words, heard only by that
 * player. The cue depends on the NPC alone, never on the line it says, so it tells nothing about the player's quests or purse.
 * <p>
 * The instance remembers a click on an NPC whose window waits for the server (the storekeeper, the coachman). The server sends
 * the same window again after a stale price or a purchase, with no click before it, and that must stay silent.
 */
public final class NpcGreeting {
    private static final int NONE = -1;

    private int clicked = NONE;

    /** The cue of {@code npc}: {@code vfx/greeting/<entity>.json} in its namespace; empty with no dialogue data. */
    public static Optional<ResourceLocation> cue(Player player, EntityType<?> npc) {
        return NpcDialogue.definition(player, npc).map(dialogue -> BuiltInRegistries.ENTITY_TYPE.getKey(npc).withPrefix("greeting/"));
    }

    /** The player clicked the NPC with this entity ID; its window opens when the server answers. */
    public void click(int npc) {
        clicked = npc;
    }

    /** Whether the window of this NPC that opens now answers a click; each click counts once. */
    public boolean answersClick(int npc) {
        if (clicked != npc) {
            return false;
        }
        clicked = NONE;
        return true;
    }
}
