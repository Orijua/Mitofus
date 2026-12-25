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
import java.util.Set;

/**
 * Picks the line an NPC says to a player when its window opens, from its {@link DialogueDefinition}. It only reads state the
 * player already has (quests, the board), the same on the client, which shows it, and on the server; it changes nothing.
 * A service window (the storekeeper's, the coachman's) passes the facts it was sent for this player as {@code known}: the
 * service situations apply only when the window says so, so nothing is guessed and no one else's state is read.
 */
public final class NpcDialogue {
    private NpcDialogue() {
    }

    /** The line {@code npc} says to {@code player} now, or empty when it has no dialogue data. */
    public static Optional<Component> line(Player player, EntityType<?> npc) {
        return line(player, npc, Set.of());
    }

    /** The line {@code npc} says to {@code player} now, given the service facts its window knows; empty with no dialogue data. */
    public static Optional<Component> line(Player player, EntityType<?> npc, Set<DialogueDefinition.When> known) {
        return definition(player, npc).map(dialogue -> Component.translatable(key(player, dialogue, known)));
    }

    /** The dialogue data of {@code npc}, if it has any. */
    static Optional<DialogueDefinition> definition(Player player, EntityType<?> npc) {
        return Definitions.all(player.level(), ModDatapackRegistries.DIALOGUE).stream()
                .map(Definitions.Entry::value)
                .filter(dialogue -> dialogue.npc() == npc)
                .findFirst();
    }

    /** The translation key of the first variant that applies, or the greeting. */
    public static String key(Player player, DialogueDefinition dialogue) {
        return key(player, dialogue, Set.of());
    }

    /** The translation key of the first variant that applies, given the service facts its window knows, or the greeting. */
    public static String key(Player player, DialogueDefinition dialogue, Set<DialogueDefinition.When> known) {
        return dialogue.variants().stream()
                .filter(variant -> applies(player, dialogue.npc(), variant, known))
                .map(DialogueDefinition.Variant::text)
                .findFirst()
                .orElse(dialogue.greeting());
    }

    static boolean applies(Player player, EntityType<?> npc, DialogueDefinition.Variant variant, Set<DialogueDefinition.When> known) {
        return switch (variant.when()) {
            case BOARD_STANDING -> CommissionBoards.state(player.level()) == BoardState.STANDING;
            case QUEST_READY -> QuestService.get(player).active().keySet().stream()
                    .anyMatch(id -> Definitions.get(player.level(), ModDatapackRegistries.QUEST, id)
                            .filter(quest -> quest.isGivenBy(npc)).isPresent() && QuestService.progressDone(player, id));
            case QUEST_ACTIVE -> variant.quest().filter(QuestService.get(player)::isActive).isPresent();
            case QUEST_COMPLETED -> variant.quest().filter(QuestService.get(player)::isCompleted).isPresent();
            case STORAGE_UNAFFORDABLE, COACH_NO_DESTINATION, COACH_UNAFFORDABLE -> known.contains(variant.when());
            case JOB_INVITATION -> JobInvitations.offered(player, npc).isPresent();
        };
    }
}
