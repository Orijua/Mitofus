package com.orijua.mitofus.feature.quest;

import com.orijua.mitofus.core.registry.Definitions;
import com.orijua.mitofus.core.registry.ModAttachments;
import com.orijua.mitofus.core.registry.ModDatapackRegistries;
import com.orijua.mitofus.feature.notification.NotificationEvents;
import com.orijua.mitofus.feature.notification.SystemNotification.Kind;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.common.NeoForge;

import java.util.List;
import java.util.Optional;

/**
 * Failing a quest: no quest has a deadline, costs levels or fails for good. A failed quest can be taken again at once, and
 * a chain quest keeps its progress for then, as when it is abandoned (see {@link QuestService#keepsProgress}).
 */
public final class QuestFailures {
    private QuestFailures() {
    }

    /**
     * The quest fails (the player lost Velasco's contest, or died while Nuno hunted them): it closes, what was lent for it
     * goes back, and it can be taken again at once (one without a giver is set aside, to be taken up from the Quests tab).
     */
    public static void fail(ServerPlayer player, ResourceLocation id) {
        Optional<QuestDefinition> quest = Definitions.get(player.level(), ModDatapackRegistries.QUEST, id);
        quest.ifPresent(found -> {
            NotificationEvents.send(player, Kind.QUEST_FAILED, List.of(found.name()));
            player.displayClientMessage(Component.translatable("message.mitofus.quest_failed", found.name()), false);
        });
        PlayerQuests failed = QuestService.get(player).fail(id, QuestService.keptOnDrop(player, id));
        player.setData(ModAttachments.PLAYER_QUESTS, quest.filter(QuestService::startsOnItsOwn).isPresent() ? failed.setAside(id) : failed);
        QuestService.reclaimLoans(player, id);
        player.level().playSound(null, player.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.8f, 0.6f);
        NeoForge.EVENT_BUS.post(new QuestFailedEvent(player, id));
    }
}
