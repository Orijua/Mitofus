package com.orijua.mitofus.feature.quest;

import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * What the Quests tab lists (#426): only quests the player has taken. The active ones, grouped by who gives them; the quests
 * without a giver that the player set aside (dropped), which can be taken up again; and the completed history. Quests not
 * taken yet, and undiscovered ones, are never listed: they are found in the world (the board, the NPCs, discoveries).
 */
public final class QuestJournal {
    private QuestJournal() {
    }

    /** A quest and the group it is listed under (its giver's translation key). */
    public record Entry(ResourceLocation id, String group) {
    }

    /** One group of the list and its quests, in the order given. */
    public record Group(String key, List<ResourceLocation> quests) {
    }

    /** The tab's lists. */
    public record View(List<Group> active, List<ResourceLocation> setAside, List<Group> completed) {
    }

    /** The lists for {@code state}, groups and quests kept in the order of {@code quests}. */
    public static View build(List<Entry> quests, PlayerQuests state) {
        List<ResourceLocation> setAside = quests.stream().map(Entry::id)
                .filter(id -> state.isSetAside(id) && !state.isActive(id)).toList();
        return new View(groups(quests, entry -> state.isActive(entry.id())), setAside,
                groups(quests, entry -> !state.isActive(entry.id()) && state.timesCompleted(entry.id()) > 0));
    }

    private static List<Group> groups(List<Entry> quests, Predicate<Entry> listed) {
        Map<String, List<ResourceLocation>> byGroup = new LinkedHashMap<>();
        for (Entry entry : quests) {
            if (listed.test(entry)) {
                byGroup.computeIfAbsent(entry.group(), key -> new ArrayList<>()).add(entry.id());
            }
        }
        List<Group> groups = new ArrayList<>();
        byGroup.forEach((key, ids) -> groups.add(new Group(key, List.copyOf(ids))));
        return List.copyOf(groups);
    }
}
