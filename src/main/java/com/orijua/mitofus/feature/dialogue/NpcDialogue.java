package com.orijua.mitofus.feature.dialogue;

import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.board.BoardState;
import com.orijua.mitofus.feature.board.CommissionBoards;
import com.orijua.mitofus.feature.progression.JobInvitations;
import com.orijua.mitofus.feature.quest.QuestService;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;

import java.util.Optional;

/**
 * Picks the line an NPC says to a player when its window opens, from its {@link DialogueDefinition}. It only reads state the
 * player already has (quests, the board), the same on the client, which shows it, and on the server; it changes nothing.
 */
public final class NpcDialogue {
    private NpcDialogue() {
    }

    /** The line {@code npc} says to {@code player} now, or empty when it has no dialogue data. */
    public static Optional<Component> line(Player player, EntityType<?> npc) {
        return Definitions.all(player.level(), ModDatapackRegistries.DIALOGUE).stream()
                .map(Definitions.Entry::value)
                .filter(dialogue -> dialogue.npc() == npc)
                .findFirst()
                .map(dialogue -> Component.translatable(key(player, dialogue)));
    }

    /** The translation key of the first variant that applies, or the greeting. */
    public static String key(Player player, DialogueDefinition dialogue) {
        return dialogue.variants().stream()
                .filter(variant -> applies(player, dialogue.npc(), variant.when()))
                .map(DialogueDefinition.Variant::text)
                .findFirst()
                .orElse(dialogue.greeting());
    }

    static boolean applies(Player player, EntityType<?> npc, DialogueDefinition.When when) {
        return switch (when) {
            case BOARD_STANDING -> CommissionBoards.state(player.level()) == BoardState.STANDING;
            case QUEST_READY -> QuestService.get(player).active().keySet().stream()
                    .anyMatch(id -> Definitions.get(player.level(), ModDatapackRegistries.QUEST, id)
                            .filter(quest -> quest.isGivenBy(npc)).isPresent() && QuestService.progressDone(player, id));
            case JOB_INVITATION -> JobInvitations.offered(player, npc).isPresent();
        };
    }
}
