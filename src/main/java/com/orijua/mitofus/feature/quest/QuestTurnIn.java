package com.orijua.mitofus.feature.quest;

import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.board.BoardState;
import com.orijua.mitofus.feature.progression.PlayerClassDefinition;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.quest.goal.DeliverGoal;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * What an active quest needs next, for the Quests tab and the HUD panel. It only describes: {@link QuestService} decides every
 * claim and delivery, and nothing here promises that one will succeed.
 */
public final class QuestTurnIn {
    public enum Status {
        IN_PROGRESS,
        /** The items still missing are carried, but not handed over yet: the goal is not done. */
        CARRYING,
        /** Goal done, but the player lacks the branches or the level the claim asks for. */
        REQUIREMENTS,
        /** Goal done, claimed from the Quests tab. */
        CLAIM,
        /** Goal done, turned in to its giver or at the commission board. */
        RETURN,
        /** Goal done, but the requirement or the place is not known. */
        CHECK
    }

    public enum Requirement {
        MET, MISSING, UNKNOWN
    }

    public enum Route {
        QUESTS_TAB, PLACE, UNKNOWN
    }

    private QuestTurnIn() {
    }

    /** {@code missing} and {@code carried} only count for an unfinished delivery; pass 0 and 0 for any other goal. */
    public static Status status(boolean done, int missing, int carried, Requirement requirement, Route route) {
        if (!done) {
            return missing > 0 && carried >= missing ? Status.CARRYING : Status.IN_PROGRESS;
        }
        if (requirement == Requirement.MISSING) {
            return Status.REQUIREMENTS;
        }
        if (requirement == Requirement.UNKNOWN || route == Route.UNKNOWN) {
            return Status.CHECK;
        }
        return route == Route.PLACE ? Status.RETURN : Status.CLAIM;
    }

    /** Where the quest is turned in. {@code board} is empty while the client has not been told the board's state. */
    public static Route route(QuestDefinition quest, Optional<BoardState> board) {
        if (quest.board() && board.isEmpty()) {
            return Route.UNKNOWN;
        }
        return quest.hasPlace(board.orElse(BoardState.NONE)) ? Route.PLACE : Route.QUESTS_TAB;
    }

    /**
     * The branches and the level of {@link QuestDefinition#fitsFinalClass} the player lacks, none when the claim's check is met;
     * empty when one of them cannot be named (its class is not loaded).
     */
    public static Optional<List<Component>> missingRequirements(Player player, QuestDefinition quest) {
        Set<ResourceLocation> held = Set.copyOf(player.getData(ModAttachments.PLAYER_CLASSES).classIds());
        List<Component> missing = new ArrayList<>();
        for (ResourceLocation id : quest.requiredClasses()) {
            if (held.contains(id)) {
                continue;
            }
            Optional<Component> name = Definitions.get(player.level(), ModDatapackRegistries.PLAYER_CLASS, id).map(PlayerClassDefinition::name);
            if (name.isEmpty()) {
                return Optional.empty();
            }
            missing.add(name.get());
        }
        if (ProgressionService.get(player).level() < quest.requiredLevel()) {
            missing.add(Component.translatable("screen.mitofus.quest_status_level", quest.requiredLevel()));
        }
        return Optional.of(missing);
    }

    public static Requirement requirement(Optional<List<Component>> missing) {
        return missing.map(list -> list.isEmpty() ? Requirement.MET : Requirement.MISSING).orElse(Requirement.UNKNOWN);
    }

    /** What the player carries out of what an unfinished delivery still misses, e.g. 16/64; never more than is missing. */
    public static Component deliveryText(int missing, int carried) {
        return Component.translatable(carried >= missing ? "screen.mitofus.quest_status_carrying" : "screen.mitofus.quest_status_to_deliver",
                Math.min(carried, missing), missing);
    }

    /** The items in {@code inventory} a delivery would take, whatever the amount; what is inside a bag is not carried. */
    public static int carried(Container inventory, DeliverGoal goal) {
        int carried = 0;
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (goal.accepts(inventory.getItem(slot))) {
                carried += inventory.getItem(slot).getCount();
            }
        }
        return carried;
    }
}
