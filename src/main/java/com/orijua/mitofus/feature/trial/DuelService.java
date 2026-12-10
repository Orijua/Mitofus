package com.orijua.mitofus.feature.trial;

import com.orijua.mitofus.Mitofus;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.core.registry.ModEntities;
import com.orijua.mitofus.feature.progression.ProgressionService;
import com.orijua.mitofus.feature.quest.QuestAcceptedEvent;
import com.orijua.mitofus.feature.quest.QuestDefinition;
import com.orijua.mitofus.feature.quest.QuestService;
import com.orijua.mitofus.feature.quest.goal.GoalTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.MobSpawnType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Optional;

/**
 * The duel trial of a quest ({@link DuelTrial}). Accepting the quest calls a {@link DuelChampion} a few blocks behind the player.
 * Each hit it lands counts; one more than the trial allows ends the duel: the champion leaves and the quest is dropped at no
 * cost, so the player can take it again at once. Defeating it is the milestone {@link #DUEL_WON}, the quest's goal. The
 * player's death, or leaving the champion for half a minute, also ends the duel the same way.
 */
public final class DuelService {
    public static final ResourceLocation DUEL_WON = Mitofus.id("duel_won");
    /** Blocks behind the player where the champion appears. */
    static final int CALL_DISTANCE = 4;

    private DuelService() {
    }

    public static void register(IEventBus gameBus) {
        gameBus.addListener(DuelService::onAccepted);
        gameBus.addListener(DuelService::onDamage);
        gameBus.addListener(DuelService::onDeath);
        gameBus.addListener(DuelService::onLogin);
    }

    /** The quest's duel, when it has one. */
    public static Optional<DuelTrial> trial(ServerLevel level, ResourceLocation quest) {
        return Definitions.get(level, ModDatapackRegistries.QUEST, quest).flatMap(QuestDefinition::duel);
    }

    /** The duel of {@code champion} still runs for {@code player}: its quest is active for them. */
    static boolean isRunning(ServerPlayer player, DuelChampion champion) {
        return champion.isDuelOf(player) && champion.quest().map(QuestService.get(player)::isActive).orElse(false);
    }

    private static void onAccepted(QuestAcceptedEvent event) {
        ServerPlayer player = event.player();
        trial(player.serverLevel(), event.quest()).ifPresent(trial -> call(player, event.quest(), trial));
    }

    /** Calls the champion of {@code quest} for {@code player}; @return it, or null if it could not be placed. */
    @Nullable
    public static DuelChampion call(ServerPlayer player, ResourceLocation quest, DuelTrial trial) {
        ServerLevel level = player.serverLevel();
        champions(level, player).forEach(old -> old.discard()); // never two at once
        BlockPos at = player.blockPosition().relative(player.getDirection().getOpposite(), CALL_DISTANCE);
        DuelChampion champion = ModEntities.DUEL_CHAMPION.get().spawn(level, at, MobSpawnType.EVENT);
        if (champion == null) {
            return null;
        }
        champion.callFor(player, quest, ProgressionService.get(player).level() + trial.levelsAbovePlayer(), trial.healthMultiplier());
        player.sendSystemMessage(Component.translatable("message.mitofus.duel_started", trial.maxHitsTaken()));
        level.playSound(null, at, SoundEvents.RAID_HORN.value(), SoundSource.HOSTILE, 0.6f, 1.2f);
        return champion;
    }

    /** The champions called for {@code player} that are loaded in {@code level}. */
    public static List<DuelChampion> champions(ServerLevel level, ServerPlayer player) {
        List<DuelChampion> result = new java.util.ArrayList<>();
        level.getEntities(ModEntities.DUEL_CHAMPION.get(), champion -> champion.isDuelOf(player)).forEach(result::add);
        return result;
    }

    private static void onDamage(LivingDamageEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(event.getSource().getEntity() instanceof DuelChampion champion)
                || !champion.isDuelOf(player) || event.getNewDamage() <= 0) {
            return;
        }
        Optional<DuelTrial> trial = champion.quest().flatMap(quest -> trial(player.serverLevel(), quest));
        if (trial.isEmpty()) {
            return;
        }
        int hits = champion.landHit();
        if (trial.get().allows(hits)) {
            player.displayClientMessage(Component.translatable("message.mitofus.duel_hits", hits, trial.get().maxHitsTaken()), true);
        } else {
            lose(player, champion, "message.mitofus.duel_lost");
        }
    }

    private static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof DuelChampion champion && event.getSource().getEntity() instanceof ServerPlayer player
                && isRunning(player, champion)) {
            GoalTracker.milestone(player, DUEL_WON);
            player.sendSystemMessage(Component.translatable("message.mitofus.duel_won"));
            player.level().playSound(null, player.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0f, 1.2f);
        } else if (event.getEntity() instanceof ServerPlayer player) {
            champions(player.serverLevel(), player).stream().filter(champion -> isRunning(player, champion)).findFirst()
                    .ifPresent(champion -> lose(player, champion, "message.mitofus.duel_lost"));
        }
    }

    /** Back in the game with a duel quest active and no champion: the duel was lost while away. */
    private static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }
        for (ResourceLocation quest : List.copyOf(QuestService.get(player).active().keySet())) {
            if (trial(player.serverLevel(), quest).isPresent() && !QuestService.progressDone(player, quest)
                    && champions(player.serverLevel(), player).isEmpty()) {
                QuestService.abandon(player, quest);
                player.sendSystemMessage(Component.translatable("message.mitofus.duel_left"));
            }
        }
    }

    /** The champion leaves on its own (its duelist is gone); the duel is lost if they are still in it. */
    static void leave(DuelChampion champion, @Nullable ServerPlayer player) {
        if (player != null && isRunning(player, champion)) {
            lose(player, champion, "message.mitofus.duel_left");
        } else {
            champion.discard();
        }
    }

    /** Ends the duel lost: the champion leaves and the quest is dropped at no cost, to be taken again at the giver. */
    static void lose(ServerPlayer player, DuelChampion champion, String messageKey) {
        champion.discard();
        champion.quest().ifPresent(quest -> {
            if (QuestService.get(player).isActive(quest)) {
                QuestService.abandon(player, quest);
            }
        });
        player.sendSystemMessage(Component.translatable(messageKey));
    }
}
