package com.orijua.mitofus.feature.quest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;

/**
 * Accepted quests, each with the value its goal stored (the goal's progress at the moment of accepting, so only later
 * kills/forges count, or for a deliver goal what has been handed over so far),
 * the ids of quests already completed (and how many times, for repeatable ones), the hidden quests the player has
 * discovered, which of those discoveries they have already seen in the Quests tab (the rest are marked "New!"),
 * the accepted quests they follow on the HUD (at most {@link #MAX_TRACKED}), and the progress kept by chain quests that were
 * failed or abandoned, in their goal's own form (see {@link com.orijua.mitofus.feature.quest.goal.Goal#keptValue}), used when
 * they are taken again. {@code currentGoal} lists the active runs of quests with a {@code legacy_goal} that were accepted with the quest's
 * current goal; an active run of such a quest that is not listed was accepted before the goal changed and keeps the legacy one.
 * {@code setAside} lists the quests without a giver that the player dropped (abandoned or failed): they do not start again on
 * their own, and the Quests tab lets the player take them up again.
 */
public record PlayerQuests(Map<ResourceLocation, Integer> active, List<ResourceLocation> completed,
                           List<ResourceLocation> discovered, List<ResourceLocation> seen,
                           Map<ResourceLocation, Integer> timesCompleted, List<ResourceLocation> tracked,
                           Map<ResourceLocation, Integer> kept, List<ResourceLocation> currentGoal,
                           List<ResourceLocation> setAside) {
    public static final PlayerQuests EMPTY = new PlayerQuests(Map.of(), List.of(), List.of(), List.of(), Map.of(), List.of(),
            Map.of(), List.of(), List.of());

    /** How many quests the HUD panel follows at once. */
    public static final int MAX_TRACKED = 3;

    public static final Codec<PlayerQuests> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(ResourceLocation.CODEC, Codec.INT).optionalFieldOf("active", Map.of()).forGetter(PlayerQuests::active),
            ResourceLocation.CODEC.listOf().optionalFieldOf("completed", List.of()).forGetter(PlayerQuests::completed),
            // Optional so worlds saved before hidden quests (and their "New!" mark) existed still load.
            ResourceLocation.CODEC.listOf().optionalFieldOf("discovered", List.of()).forGetter(PlayerQuests::discovered),
            ResourceLocation.CODEC.listOf().optionalFieldOf("seen", List.of()).forGetter(PlayerQuests::seen),
            // Optional too: worlds saved before the quest tree counted completions or followed quests on the HUD.
            Codec.unboundedMap(ResourceLocation.CODEC, Codec.INT).optionalFieldOf("times_completed", Map.of())
                    .forGetter(PlayerQuests::timesCompleted),
            ResourceLocation.CODEC.listOf().optionalFieldOf("tracked", List.of()).forGetter(PlayerQuests::tracked),
            // Saves from when quests had deadlines and failed for good keep "deadlines", "warned" and "failed", which are
            // no longer read: those quests can be taken again at once.
            Codec.unboundedMap(ResourceLocation.CODEC, Codec.INT).optionalFieldOf("kept_progress", Map.of())
                    .forGetter(PlayerQuests::kept),
            // Optional: runs saved before a quest changed its goal are not listed, so they keep its legacy goal.
            ResourceLocation.CODEC.listOf().optionalFieldOf("current_goal", List.of()).forGetter(PlayerQuests::currentGoal),
            // Optional: saves from before quests without a giver started on their own have none set aside.
            ResourceLocation.CODEC.listOf().optionalFieldOf("set_aside", List.of()).forGetter(PlayerQuests::setAside)
    ).apply(instance, PlayerQuests::new));

    public static final StreamCodec<ByteBuf, PlayerQuests> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public boolean isActive(ResourceLocation quest) {
        return active.containsKey(quest);
    }

    public boolean isCompleted(ResourceLocation quest) {
        return completed.contains(quest);
    }

    /** The progress a chain quest kept when it was failed or abandoned; empty if it kept none. */
    public OptionalInt keptProgress(ResourceLocation quest) {
        Integer value = kept.get(quest);
        return value == null ? OptionalInt.empty() : OptionalInt.of(value);
    }

    /** At least 1 once completed, even for saves from before completions were counted. */
    public int timesCompleted(ResourceLocation quest) {
        return Math.max(timesCompleted.getOrDefault(quest, 0), isCompleted(quest) ? 1 : 0);
    }

    public boolean isTracked(ResourceLocation quest) {
        return tracked.contains(quest);
    }

    public boolean isDiscovered(ResourceLocation quest) {
        return discovered.contains(quest);
    }

    /** Discovered but not yet looked at in the Quests tab. */
    public boolean isNew(ResourceLocation quest) {
        return isDiscovered(quest) && !seen.contains(quest);
    }

    public boolean hasNew() {
        return discovered.stream().anyMatch(quest -> !seen.contains(quest));
    }

    /** Also follows it on the HUD while there is room. Any progress kept for it is used up (the baseline already counts it). */
    public PlayerQuests accept(ResourceLocation quest, int baseline) {
        return accept(quest, baseline, true);
    }

    /**
     * As {@link #accept(ResourceLocation, int)}; with {@code track} false the HUD's followed quests stay as they are (a quest
     * that starts on its own). A quest set aside is taken up again.
     */
    public PlayerQuests accept(ResourceLocation quest, int baseline, boolean track) {
        Map<ResourceLocation, Integer> newActive = new HashMap<>(active);
        newActive.put(quest, baseline);
        List<ResourceLocation> newTracked = track && tracked.size() < MAX_TRACKED && !isTracked(quest) ? with(tracked, quest) : tracked;
        return new PlayerQuests(Map.copyOf(newActive), completed, discovered, seen, timesCompleted, newTracked, without(kept, quest),
                currentGoal, without(setAside, quest));
    }

    public boolean isSetAside(ResourceLocation quest) {
        return setAside.contains(quest);
    }

    /** A quest without a giver that was dropped: it does not start again on its own. */
    public PlayerQuests setAside(ResourceLocation quest) {
        if (isSetAside(quest)) {
            return this;
        }
        return new PlayerQuests(active, completed, discovered, seen, timesCompleted, tracked, kept, currentGoal, with(setAside, quest));
    }

    /** Marks an active run as accepted with its quest's current goal (see {@link QuestDefinition#goalFor}); unchanged if not active. */
    public PlayerQuests onCurrentGoal(ResourceLocation quest) {
        if (!isActive(quest) || currentGoal.contains(quest)) {
            return this;
        }
        return new PlayerQuests(active, completed, discovered, seen, timesCompleted, tracked, kept, with(currentGoal, quest), setAside);
    }

    public boolean isOnCurrentGoal(ResourceLocation quest) {
        return currentGoal.contains(quest);
    }

    /** Adds {@code amount} to what an active deliver quest has received; unchanged if the quest isn't active. */
    public PlayerQuests deliver(ResourceLocation quest, int amount) {
        if (!isActive(quest) || amount <= 0) {
            return this;
        }
        Map<ResourceLocation, Integer> newActive = new HashMap<>(active);
        newActive.merge(quest, amount, Integer::sum);
        return new PlayerQuests(Map.copyOf(newActive), completed, discovered, seen, timesCompleted, tracked, kept, currentGoal, setAside);
    }

    /**
     * Dropped without rewards; it can be taken again at once. {@code keptProgress} is what a chain quest keeps for then (see
     * {@link com.orijua.mitofus.feature.quest.goal.Goal#keptValue}); 0 keeps nothing.
     */
    public PlayerQuests abandon(ResourceLocation quest, int keptProgress) {
        return close(quest).keep(quest, keptProgress);
    }

    public PlayerQuests complete(ResourceLocation quest) {
        PlayerQuests closed = close(quest);
        List<ResourceLocation> newCompleted = isCompleted(quest) ? completed : with(completed, quest);
        Map<ResourceLocation, Integer> newTimes = new HashMap<>(timesCompleted);
        newTimes.put(quest, timesCompleted(quest) + 1);
        return new PlayerQuests(closed.active, newCompleted, discovered, seen, Map.copyOf(newTimes), closed.tracked,
                without(kept, quest), closed.currentGoal, setAside);
    }

    /** Failed (lost Velasco's contest, died while Nuno hunted the player): as {@link #abandon}, it can be taken again at once. */
    public PlayerQuests fail(ResourceLocation quest, int keptProgress) {
        return abandon(quest, keptProgress);
    }

    /**
     * Follows an accepted quest on the HUD, or stops following it. Unchanged (the same instance) if the quest isn't
     * active, or if it isn't followed yet and {@link #MAX_TRACKED} already are.
     */
    public PlayerQuests toggleTracked(ResourceLocation quest) {
        if (isTracked(quest)) {
            return new PlayerQuests(active, completed, discovered, seen, timesCompleted, without(tracked, quest), kept, currentGoal,
                    setAside);
        }
        if (!isActive(quest) || tracked.size() >= MAX_TRACKED) {
            return this;
        }
        return new PlayerQuests(active, completed, discovered, seen, timesCompleted, with(tracked, quest), kept, currentGoal,
                setAside);
    }

    public PlayerQuests discover(ResourceLocation quest) {
        if (isDiscovered(quest)) {
            return this;
        }
        return new PlayerQuests(active, completed, with(discovered, quest), seen, timesCompleted, tracked, kept, currentGoal,
                setAside);
    }

    /** Every discovery so far counts as seen; returns the same instance if there was nothing new. */
    public PlayerQuests seeAllDiscovered() {
        return hasNew() ? new PlayerQuests(active, completed, discovered, discovered, timesCompleted, tracked, kept, currentGoal,
                setAside) : this;
    }

    /** No longer active or followed. */
    private PlayerQuests close(ResourceLocation quest) {
        Map<ResourceLocation, Integer> newActive = new HashMap<>(active);
        newActive.remove(quest);
        return new PlayerQuests(Map.copyOf(newActive), completed, discovered, seen, timesCompleted, without(tracked, quest),
                kept, without(currentGoal, quest), setAside);
    }

    private PlayerQuests keep(ResourceLocation quest, int keptProgress) {
        Map<ResourceLocation, Integer> newKept = new HashMap<>(kept);
        if (keptProgress == 0) {
            newKept.remove(quest);
        } else {
            newKept.put(quest, keptProgress);
        }
        return new PlayerQuests(active, completed, discovered, seen, timesCompleted, tracked, Map.copyOf(newKept), currentGoal,
                setAside);
    }

    private static Map<ResourceLocation, Integer> without(Map<ResourceLocation, Integer> map, ResourceLocation quest) {
        if (!map.containsKey(quest)) {
            return map;
        }
        Map<ResourceLocation, Integer> copy = new HashMap<>(map);
        copy.remove(quest);
        return Map.copyOf(copy);
    }

    private static List<ResourceLocation> with(List<ResourceLocation> list, ResourceLocation quest) {
        List<ResourceLocation> copy = new ArrayList<>(list);
        copy.add(quest);
        return List.copyOf(copy);
    }

    private static List<ResourceLocation> without(List<ResourceLocation> list, ResourceLocation quest) {
        return list.contains(quest) ? list.stream().filter(id -> !id.equals(quest)).toList() : list;
    }
}
