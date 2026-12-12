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
import java.util.OptionalLong;

/**
 * Accepted quests, each with the value its goal stored (the goal's progress at the moment of accepting, so only later
 * kills/forges count, or for a deliver goal what has been handed over so far),
 * the ids of quests already completed (and how many times, for repeatable ones), the hidden quests the player has
 * discovered, which of those discoveries they have already seen in the Quests tab (the rest are marked "New!"),
 * the accepted quests they follow on the HUD (at most {@link #MAX_TRACKED}), and when each quest failed or abandoned can
 * be taken again (game time). {@code currentGoal} lists the active runs of quests with a {@code legacy_goal} that were accepted with the quest's
 * current goal; an active run of such a quest that is not listed was accepted before the goal changed and keeps the legacy one.
 */
public record PlayerQuests(Map<ResourceLocation, Integer> active, List<ResourceLocation> completed,
                           List<ResourceLocation> discovered, List<ResourceLocation> seen,
                           Map<ResourceLocation, Integer> timesCompleted, List<ResourceLocation> tracked,
                           Map<ResourceLocation, Long> retryAt, List<ResourceLocation> currentGoal) {
    public static final PlayerQuests EMPTY = new PlayerQuests(Map.of(), List.of(), List.of(), List.of(), Map.of(), List.of(),
            Map.of(), List.of());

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
            Codec.unboundedMap(ResourceLocation.CODEC, Codec.LONG).optionalFieldOf("retry_at", Map.of())
                    .forGetter(PlayerQuests::retryAt),
            // Optional: runs saved before a quest changed its goal are not listed, so they keep its legacy goal.
            ResourceLocation.CODEC.listOf().optionalFieldOf("current_goal", List.of()).forGetter(PlayerQuests::currentGoal)
    ).apply(instance, PlayerQuests::new));

    public static final StreamCodec<ByteBuf, PlayerQuests> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

    public boolean isActive(ResourceLocation quest) {
        return active.containsKey(quest);
    }

    public boolean isCompleted(ResourceLocation quest) {
        return completed.contains(quest);
    }

    /** When a quest failed or abandoned can be taken again (game time); empty if it is not waiting. */
    public OptionalLong retryAt(ResourceLocation quest) {
        Long at = retryAt.get(quest);
        return at == null ? OptionalLong.empty() : OptionalLong.of(at);
    }

    /** Failed or abandoned, and still waiting at {@code now} before it can be taken again. */
    public boolean isWaiting(ResourceLocation quest, long now) {
        Long at = retryAt.get(quest);
        return at != null && now < at;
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

    /** Also follows it on the HUD while there is room. */
    public PlayerQuests accept(ResourceLocation quest, int baseline) {
        Map<ResourceLocation, Integer> newActive = new HashMap<>(active);
        newActive.put(quest, baseline);
        List<ResourceLocation> newTracked = tracked.size() < MAX_TRACKED && !isTracked(quest) ? with(tracked, quest) : tracked;
        Map<ResourceLocation, Long> newRetry = new HashMap<>(retryAt);
        newRetry.remove(quest);
        return new PlayerQuests(Map.copyOf(newActive), completed, discovered, seen, timesCompleted, newTracked, Map.copyOf(newRetry), currentGoal);
    }

    /** Marks an active run as accepted with its quest's current goal (see {@link QuestDefinition#goalFor}); unchanged if not active. */
    public PlayerQuests onCurrentGoal(ResourceLocation quest) {
        if (!isActive(quest) || currentGoal.contains(quest)) {
            return this;
        }
        return new PlayerQuests(active, completed, discovered, seen, timesCompleted, tracked, retryAt, with(currentGoal, quest));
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
        return new PlayerQuests(Map.copyOf(newActive), completed, discovered, seen, timesCompleted, tracked, retryAt, currentGoal);
    }

    /** Dropped without rewards; it can be taken again from {@code retryAt} (game time). */
    public PlayerQuests abandon(ResourceLocation quest, long retryAt) {
        return close(quest).waitUntil(quest, retryAt);
    }

    public PlayerQuests complete(ResourceLocation quest) {
        PlayerQuests closed = close(quest);
        List<ResourceLocation> newCompleted = isCompleted(quest) ? completed : with(completed, quest);
        Map<ResourceLocation, Integer> newTimes = new HashMap<>(timesCompleted);
        newTimes.put(quest, timesCompleted(quest) + 1);
        return new PlayerQuests(closed.active, newCompleted, discovered, seen, Map.copyOf(newTimes), closed.tracked,
                closed.retryAt, closed.currentGoal);
    }

    /** Failed (lost Velasco's contest, died while Nuno hunted the player): no longer active, it can be taken again from {@code retryAt}. */
    public PlayerQuests fail(ResourceLocation quest, long retryAt) {
        return close(quest).waitUntil(quest, retryAt);
    }

    /**
     * Follows an accepted quest on the HUD, or stops following it. Unchanged (the same instance) if the quest isn't
     * active, or if it isn't followed yet and {@link #MAX_TRACKED} already are.
     */
    public PlayerQuests toggleTracked(ResourceLocation quest) {
        if (isTracked(quest)) {
            return new PlayerQuests(active, completed, discovered, seen, timesCompleted, without(tracked, quest), retryAt, currentGoal);
        }
        if (!isActive(quest) || tracked.size() >= MAX_TRACKED) {
            return this;
        }
        return new PlayerQuests(active, completed, discovered, seen, timesCompleted, with(tracked, quest), retryAt, currentGoal);
    }

    public PlayerQuests discover(ResourceLocation quest) {
        if (isDiscovered(quest)) {
            return this;
        }
        return new PlayerQuests(active, completed, with(discovered, quest), seen, timesCompleted, tracked, retryAt, currentGoal);
    }

    /** Every discovery so far counts as seen; returns the same instance if there was nothing new. */
    public PlayerQuests seeAllDiscovered() {
        return hasNew() ? new PlayerQuests(active, completed, discovered, discovered, timesCompleted, tracked, retryAt, currentGoal) : this;
    }

    /** No longer active or followed. */
    private PlayerQuests close(ResourceLocation quest) {
        Map<ResourceLocation, Integer> newActive = new HashMap<>(active);
        newActive.remove(quest);
        return new PlayerQuests(Map.copyOf(newActive), completed, discovered, seen, timesCompleted, without(tracked, quest),
                retryAt, without(currentGoal, quest));
    }

    private PlayerQuests waitUntil(ResourceLocation quest, long at) {
        Map<ResourceLocation, Long> newRetry = new HashMap<>(retryAt);
        newRetry.put(quest, at);
        return new PlayerQuests(active, completed, discovered, seen, timesCompleted, tracked, Map.copyOf(newRetry), currentGoal);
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
