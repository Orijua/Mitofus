package com.orijua.mitofus.feature.quest;

import com.orijua.mitofus.core.config.QuestRetryBalance;
import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.economy.Wallet;
import com.orijua.mitofus.feature.notification.NotificationEvents;
import com.orijua.mitofus.feature.notification.SystemNotification.Kind;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.common.NeoForge;

import java.util.List;
import java.util.Optional;

/**
 * What failing or abandoning a quest costs: no quest has a deadline, costs levels or fails for good. It can be taken
 * again after a short wait, and a small fee in copper comes out of the purse, as much as it holds
 * ({@link QuestRetryBalance}, or the quest's own {@code retry_penalty}). Grade quests and final class (legendary) quests
 * cost nothing.
 */
public final class QuestFailures {
    private QuestFailures() {
    }

    /** The quest clock: game time, the same in every dimension and on the client; sleeping doesn't move it. */
    public static long now(Player player) {
        return player.level().getGameTime();
    }

    /**
     * The wait and the fee for quest {@code quest}: none for a grade quest or a final class's (legendary) quest, which
     * have no failure penalty by design.
     */
    public static QuestRetryBalance penaltyOf(Optional<QuestDefinition> quest) {
        if (quest.isPresent() && (quest.get().gradeQuest().isPresent() || !quest.get().requiredClasses().isEmpty())) {
            return new QuestRetryBalance(0, 0);
        }
        QuestRetryBalance defaults = QuestRetryBalance.current();
        return quest.flatMap(QuestDefinition::retryPenalty).map(own -> own.over(defaults)).orElse(defaults);
    }

    /**
     * Charges the fee and tells the player when they can try again. Returns the game time from which they can.
     * Velasco's contest uses it for its rematch too.
     */
    public static long charge(ServerPlayer player, QuestRetryBalance penalty) {
        long paid = Wallet.takeFee(player, penalty.copper());
        if (penalty.waitMinutes() > 0) {
            player.displayClientMessage(Component.translatable("message.mitofus.quest_retry_wait", penalty.waitMinutes()), false);
        }
        if (paid > 0) {
            player.displayClientMessage(Component.translatable("message.mitofus.quest_retry_fee", paid), false);
        }
        return now(player) + penalty.waitTicks();
    }

    /** Whole minutes (rounded up) until {@code at}; never negative. */
    public static long minutesUntil(long at, long now) {
        return Math.max(0, (at - now + 1199) / 1200);
    }

    /**
     * The quest fails (the player lost Velasco's contest, or died while Nuno hunted them): it closes, what was lent for it
     * goes back, and it can be taken again after the wait.
     */
    public static void fail(ServerPlayer player, ResourceLocation id) {
        Optional<QuestDefinition> quest = Definitions.get(player.level(), ModDatapackRegistries.QUEST, id);
        quest.ifPresent(found -> {
            NotificationEvents.send(player, Kind.QUEST_FAILED, List.of(found.name()));
            player.displayClientMessage(Component.translatable("message.mitofus.quest_failed", found.name()), false);
        });
        long retryAt = charge(player, penaltyOf(quest));
        player.setData(ModAttachments.PLAYER_QUESTS, QuestService.get(player).fail(id, retryAt));
        QuestService.reclaimLoans(player, id);
        player.level().playSound(null, player.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.8f, 0.6f);
        NeoForge.EVENT_BUS.post(new QuestFailedEvent(player, id));
    }
}
