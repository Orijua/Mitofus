package com.orijua.mitofus.feature.form;

import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.feature.quest.PlayerQuests;
import com.orijua.mitofus.feature.quest.QuestDefinition;
import net.minecraft.resources.ResourceLocation;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure: which {@code final_class} forms a player has access to. The mapping from a final class to its form lives in the unlock
 * quest's data ({@code required_classes}, {@code required_level}, {@code form_reward}). Access needs that quest completed and the
 * player holding the same branches (any slot order) at the required character level, so a completed unlock comes back with its
 * final class and never opens the form for another one. The Forms tab and the server use the same result.
 */
public final class FinalClassAccess {
    private FinalClassAccess() {
    }

    public static Set<ResourceLocation> forms(List<Definitions.Entry<QuestDefinition>> quests, PlayerQuests progress,
                                              Set<ResourceLocation> heldClasses, int characterLevel) {
        Set<ResourceLocation> result = new HashSet<>();
        for (Definitions.Entry<QuestDefinition> entry : quests) {
            QuestDefinition quest = entry.value();
            if (quest.isFormUnlock() && progress.isCompleted(entry.id()) && quest.fitsFinalClass(heldClasses, characterLevel)) {
                result.add(quest.formReward().get());
            }
        }
        return Set.copyOf(result);
    }

    /**
     * The {@code final_class} forms the player's held branches can earn, done or not: the forms of every unlock quest whose
     * branches the player holds (any slot order, any level). The Forms tab shows these, locked until the quest is done.
     */
    public static Set<ResourceLocation> eligible(List<Definitions.Entry<QuestDefinition>> quests, Set<ResourceLocation> heldClasses) {
        Set<ResourceLocation> result = new HashSet<>();
        for (Definitions.Entry<QuestDefinition> entry : quests) {
            QuestDefinition quest = entry.value();
            if (quest.isFormUnlock() && quest.fitsClasses(heldClasses)) {
                result.add(quest.formReward().get());
            }
        }
        return Set.copyOf(result);
    }
}
