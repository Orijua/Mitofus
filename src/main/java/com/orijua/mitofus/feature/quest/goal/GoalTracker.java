package com.orijua.mitofus.feature.quest.goal;

import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.feature.equipment.ItemRating;
import com.orijua.mitofus.feature.mob.MobKilledEvent;
import com.orijua.mitofus.feature.progression.LevelUpEvent;
import com.orijua.mitofus.feature.progression.TitleService;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.feature.smithing.ItemForgedEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;

import java.util.List;
import java.util.Optional;

/** Listens to the domain events of "something countable happened": updates counters, then checks titles and hidden quests. */
public final class GoalTracker {
    /** How often, in ticks, quests without a giver are checked for a player who now qualifies. */
    private static final int OWN_QUESTS_EVERY = 100;

    private GoalTracker() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(GoalTracker::onKill);
        gameBus.addListener(GoalTracker::onForged);
        gameBus.addListener(GoalTracker::onLevelUp);
        gameBus.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent event) -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                QuestService.startOwnQuests(player);
            }
        });
        // Qualifying can also come from a class or level change made anywhere: look every few seconds.
        gameBus.addListener((net.neoforged.neoforge.event.tick.PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer player && player.tickCount % OWN_QUESTS_EVERY == 0) {
                QuestService.startOwnQuests(player);
            }
        });
        JobActivity.register(gameBus);
    }

    public static PlayerCounters counters(ServerPlayer player) {
        return player.getData(ModAttachments.PLAYER_COUNTERS);
    }

    private static void onKill(MobKilledEvent event) {
        Optional<EntityType<?>> victim = Optional.of(event.victim().getType());
        PlayerCounters counters = counters(event.player())
                .increment(KillGoal.counterKey(Optional.empty()))
                .increment(KillGoal.counterKey(victim));
        if (com.orijua.mitofus.feature.progression.ProgressionEvents.kindOf(event.victim())
                == com.orijua.mitofus.feature.progression.ProgressionEvents.KillKind.FULL) {
            counters = counters.increment(KillGoal.HOSTILE_KEY);
        }
        if (event.player().level().isNight()) {
            counters = counters
                    .increment(KillGoal.counterKey(Optional.empty(), true))
                    .increment(KillGoal.counterKey(victim, true));
        }
        counters = countArrowKill(event.player(), event.victim(), event.source(), counters);
        update(event.player(), counters);
    }

    /**
     * A kill by an arrow the player shot counts for every quest goal with {@code arrow_from} at or below the distance between
     * them at the kill (the archer's long shot). {@code source} is the killing blow from the event: the victim's last damage
     * source still holds the previous hit during the death.
     */
    private static PlayerCounters countArrowKill(ServerPlayer player, net.minecraft.world.entity.LivingEntity victim,
            @javax.annotation.Nullable net.minecraft.world.damagesource.DamageSource source, PlayerCounters counters) {
        if (source == null || !(source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow) || source.getEntity() != player) {
            return counters;
        }
        double distance = player.distanceTo(victim);
        boolean hostile = com.orijua.mitofus.feature.progression.ProgressionEvents.kindOf(victim)
                == com.orijua.mitofus.feature.progression.ProgressionEvents.KillKind.FULL;
        java.util.Set<String> keys = new java.util.HashSet<>();
        for (com.orijua.mitofus.core.registry.Definitions.Entry<com.orijua.mitofus.feature.quest.QuestDefinition> entry
                : com.orijua.mitofus.core.registry.Definitions.all(player.level(), com.orijua.mitofus.core.registry.ModDatapackRegistries.QUEST)) {
            if (entry.value().goal() instanceof KillGoal kill && kill.arrowFrom().isPresent() && distance >= kill.arrowFrom().get()
                    && (!kill.hostile() || hostile)) {
                keys.add(KillGoal.arrowKey(kill.arrowFrom().get(), kill.hostile()));
            }
        }
        for (String key : keys) {
            counters = counters.increment(key);
        }
        return counters;
    }

    /** A forge of rating R also counts for every "at least X" goal with X ≤ R, for any item and for this item. */
    private static void onForged(ItemForgedEvent event) {
        PlayerCounters counters = counters(event.player());
        for (Optional<Item> item : List.of(Optional.<Item>empty(), Optional.of(event.forged().getItem()))) {
            counters = counters.increment(ForgeGoal.counterKey(item, Optional.empty()));
            for (ItemRating tier : ItemRating.values()) {
                if (tier.ordinal() <= event.rating().ordinal()) {
                    counters = counters.increment(ForgeGoal.counterKey(item, Optional.of(tier)));
                }
            }
        }
        update(event.player(), counters);
    }

    private static void onLevelUp(LevelUpEvent event) {
        checkGoals(event.player());
    }

    /** A story milestone happened to {@code player} (see {@link MilestoneGoal}): counted, then titles and hidden quests checked. */
    public static void milestone(ServerPlayer player, ResourceLocation milestone) {
        update(player, counters(player).increment(MilestoneGoal.counterKey(milestone)));
    }

    /** How many times {@code player} has reached a milestone. */
    public static int milestones(ServerPlayer player, ResourceLocation milestone) {
        return counters(player).get(MilestoneGoal.counterKey(milestone));
    }

    private static void update(ServerPlayer player, PlayerCounters counters) {
        player.setData(ModAttachments.PLAYER_COUNTERS, counters);
        checkGoals(player);
    }

    /** Everything that unlocks on lifetime goals: titles and hidden quests. */
    private static void checkGoals(ServerPlayer player) {
        TitleService.checkUnlocks(player);
        QuestService.checkDiscoveries(player);
    }
}
